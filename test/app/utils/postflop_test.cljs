(ns app.utils.postflop-test
  (:require [cljs.test :refer-macros [deftest is testing]]
            [app.utils.postflop :as postflop]
            [app.utils.strategy :as strategy]))

(defn- spot [query]
  (postflop/from-params (js/URLSearchParams. query)))

(defn- replay [query]
  (postflop/table-state (spot query)))

(def river-spot
  "tablesize=6&depth=200&board=AsTh3s8c2c&preflop_actions=R2.5-F-F-F-F-C&flop_actions=X-R4.1-C&turn_actions=X-R24-C&river_actions=X")

(def heads-up
  "tablesize=2&preflop_actions=R3-C&board=AsTh3s8c2c&flop_actions=X-B2-C&turn_actions=X-X&river_actions=B5-F")

(deftest navigate-a-hand
  (let [hand (postflop/timeline (spot heads-up))
        position #(postflop/table-state hand %)
        flop ["As" "Th" "3s"]
        turn (conj flop "8c")
        river (conj turn "2c")]
    (is (= [0 3 7 10] (mapv :at (:streets (position 5)))))
    (is (= (position 12) (replay heads-up)))
    (doseq [[at cards collected total actor]
            [[0 [] 0 1.5 :SB] [1 [] 0 4 :BB] [2 [] 0 6 nil]
             [3 flop 6 6 :BB] [4 flop 6 6 :SB] [5 flop 6 8 :BB] [6 flop 6 10 nil]
             [7 turn 10 10 :BB] [8 turn 10 10 :SB] [9 turn 10 10 nil]
             [10 river 10 10 :BB] [11 river 10 15 :SB] [12 river 10 15 nil]]]
      (is (= [at 12 cards collected total actor]
             ((juxt :at :last-step :cards :collected-pot :pot :active-seat) (position at)))))
    (is (= {:SB 145 :BB 147} (:stacks (position 5))))
    (is (= {:SB 2 :BB 2} (:bets (position 6))))
    (is (= {:SB 0 :BB 0} (:bets (position 7))))
    (is (= #{:SB} (:folds (position 12))))
    (is (= #{} (:folds (position 11))))
    (is (= (:streets (position 12)) (:streets (position 0))))))

(deftest replay-links
  (doseq [at [0 3 5 12]]
    (let [hand (spot (str heads-up "&at=" at))
          params (postflop/to-params hand "")]
      (is (= (str at) (.get params "at")))
      (is (= "AsTh3s8c2c" (.get params "board")))
      (is (= "B5-F" (.get params "river_actions")))
      (is (= at (:at (postflop/table-state (postflop/from-params params)))))))
  (is (nil? (.get (postflop/to-params (spot heads-up) "") "at")))
  (doseq [[value expected] [["-3" 0] ["100" 12] ["2.1" 12] ["bad" 12] ["" 12]]]
    (is (= expected (:at (replay (str heads-up "&at=" value)))))))

(deftest export-a-decision
  (let [settings "&depth=90&ante=0.2&bba=1&title=Call+%26+raise&strategy=0,2500,7500,0:AA"
        full (spot (str heads-up settings "&at=5"))
        decision (postflop/through-position full (postflop/table-state full))
        params (postflop/to-params decision (strategy/encode-strategy (:strategy decision)))
        entered (spot (str "tablesize=2&preflop_actions=R3-C&board=AsTh3s&flop_actions=X-B2" settings))]
    (is (= (dissoc entered :at) decision))
    (is (= entered (postflop/from-params params)))
    (is (not-any? #(.has params %) ["at" "turn_actions" "river_actions"]))
    (is (= [:BB 5] ((juxt :last-actor :last-step) (postflop/table-state decision))))))

(deftest export-every-position
  (doseq [query [heads-up river-spot
                 (str heads-up "&SB=18.25&BB=50&ante=0.125")
                 "tablesize=3&BTN=24&SB=16&BB=4&preflop_actions=R4-C-C&board=AsTh3s8c2c&flop_actions=X-AI-C"
                 "tablesize=2&depth=3&preflop_actions=RAI-C&board=AsTh3s8c2c"
                 "tablesize=2&preflop_actions=R3-C&board=AsTh3s8c&turn_actions=B2-C"
                 "tablesize=3&actions=F+R2.5+C&ante=0.1"
                 "tablesize=2&pot=7.5&actions=X-B2"]]
    (let [full (spot query)
          hand (postflop/timeline full)]
      (is (nil? (:error hand)))
      (doseq [[at state] (map-indexed vector (:states hand))]
        (let [decision (postflop/through-position full (postflop/table-state hand at))
              restored (postflop/from-params (postflop/to-params decision ""))
              table (postflop/table-state restored)]
          (is (= state (select-keys table (keys state))))
          (is (= [nil at (:active-seat state)] ((juxt :error :last-step :last-actor) table))))))))

(deftest edit-starting-stacks-during-replay
  (let [original (spot (str heads-up "&at=5"))
        edit (fn [depth]
               (let [params (postflop/to-params (assoc-in original [:stack-overrides :SB] depth) nil)]
                 (postflop/from-params params)))
        updated (edit 25.5)
        short (edit 4)]
    (is (= original (assoc updated :stack-overrides {})))
    (is (= {:SB 20.5 :BB 147} (:stacks (postflop/table-state updated))))
    (is (= {:SB 25 :BB 149} (:stacks (postflop/table-state (assoc updated :at 0)))))
    (is (= [4 4 :SB] ((juxt :at :last-step :active-seat) (postflop/table-state short))))
    (is (re-find #"exceeds the stack" (:error (postflop/table-state short))))
    (is (= (:actions original) (:actions short)))
    (is (= (:board original) (:board short)))))

(deftest export-boundaries
  (doseq [[query expected]
          [["tablesize=2&pot=7.5&board=AsTh3s8c&flop_actions=X-B2-C&at=0"
            "tablesize=2&pot=7.5"]
           ["tablesize=2&pot=0&board=AsTh3s8c&flop_actions=X-B2-C&at=1"
            "tablesize=2&pot=0&board=AsTh3s"]
           ["tablesize=2&pot=7.5&board=AsTh3s8c&flop_actions=X-R2-C&at=3"
            "tablesize=2&pot=7.5&board=AsTh3s&flop_actions=X-R2"]
           ["board=AsTh3s8c2c&at=0" ""]
           ["board=AsTh3s8c2c&at=2" "board=AsTh3s8c"]
           ["tablesize=2&preflop_actions=R3-C&board=AsTh3s8c&flop_actions=X-B2-X&at=99"
            "tablesize=2&preflop_actions=R3-C&board=AsTh3s&flop_actions=X-B2"]
           ["tablesize=2&pot=10&flop_actions=X-B2&at=1" "tablesize=2&pot=10&flop_actions=X"]]]
    (let [full (spot query)
          decision (postflop/through-position full (postflop/table-state full))]
      (is (= (dissoc (spot expected) :at) decision)))))

(deftest editing-table-settings
  (let [settings (juxt :table-size :stack-size)
        cleared (assoc (spot heads-up) :table-size "" :stack-size "")
        params (postflop/to-params cleared "")]
    (is (= ["" ""] (settings (postflop/from-params params))))
    (is (= ["9" "150"] (settings (spot ""))))))

(deftest replay-boundaries
  (testing "All-in runouts still have three separate deals"
    (let [hand (postflop/timeline (spot "tablesize=2&depth=3&preflop_actions=AI-C&board=AsTh3s8c2c"))]
      (is (= [0 0 0 3 4 5] (mapv (comp count :cards) (:states hand))))
      (is (= [0 0 0 6 6 6] (mapv :collected-pot (:states hand))))))
  (testing "An explicit pot has an opening position before the flop"
    (let [hand (postflop/timeline (spot "tablesize=2&pot=7.5&board=AsTh3s&flop_actions=X-R2"))]
      (is (= [0 3 3 3] (mapv (comp count :cards) (:states hand))))
      (is (= [7.5 7.5 7.5 9.5] (mapv :pot (:states hand))))
      (is (= [nil :BB :SB :BB] (mapv :active-seat (:states hand))))))
  (testing "No blinds are invented for a board without betting history"
    (let [states (:states (postflop/timeline (spot "board=AsTh3s8c2c")))]
      (is (= [0 3 4 5] (mapv (comp count :cards) states)))
      (is (nil? (:active-seat (first states))))
      (is (every? zero? (map :pot states)))))
  (testing "Only the valid prefix is navigable"
    (let [table (replay "tablesize=2&preflop_actions=R3-C&board=AsTh3s8c&flop_actions=X-B2-X&at=9")]
      (is (= [5 5 :BB] ((juxt :at :last-step :active-seat) table)))
      (is (string? (:error table)))
      (is (= [:preflop :flop] (mapv :street (:streets table))))))
  (is (= [0 0] ((juxt :at :last-step) (replay "tablesize=6&at=4")))))

(deftest board-input
  (doseq [[text cards] [["" []] ["asTh3S" ["As" "Th" "3s"]]
                        ["AS 10h, 3s 8C" ["As" "Th" "3s" "8c"]]
                        ["AsTh3s/8c/2c" ["As" "Th" "3s" "8c" "2c"]]]]
    (is (= {:cards cards} (postflop/parse-board text))))
  (doseq [text ["As" "AsTh" "AsThAS" "as 10h tH" "AsTh3s8c2c7c" "AsTh3s!" "1sTh3s" "AcKxJh"]]
    (is (string? (:error (postflop/parse-input "" text ""))))))

(deftest hole-card-input
  (let [draft {:BTN {:cards "as 10H"} :SB {:cards "qsJd" :face-down? true} :BB {:cards ""}}]
    (is (= {:actions "R3-C" :board "9s7s2c"
            :hole-cards {:BTN {:cards "AsTh" :face-down? false} :SB {:cards "QsJd" :face-down? true}}}
           (postflop/parse-input "R3-C" "9s7s2c" "" draft)))
    (doseq [cards ["Ac" "AcKh8s" "AcKh!" "AcKx" "AcAC" "JdKh" "9sKh"]]
      (is (string? (:error (postflop/parse-input "" "9s7s2c" "" (assoc-in draft [:BTN :cards] cards))))))
    (is (string? (:error (postflop/parse-input "R3-C-9s7s2c-X-X-Qs" "" "" draft)))))
  (doseq [query ["SB_cards=As" "SB_cards=QsJd&BB_cards=JdTh&BB_hidden=1" "SB_cards=QsJd&board=Qs7s2c"]]
    (is (string? (:error (replay query))))))

(deftest replay-hole-cards
  (is (= {:SB [nil nil] :BB [nil nil]} (:hole-cards (replay "tablesize=2"))))
  (doseq [query ["tablesize=2&preflop_actions=R3-C" "tablesize=2&pot=7.5&board=AsTh3s&flop_actions=X-R2"]]
    (let [hand (postflop/timeline (spot (str query "&SB_cards=AhKd&BB_cards=QsJd&BB_hidden=1")))]
      (is (nil? (:error hand)))
      (doseq [at (range (count (:states hand)))]
        (is (= {:SB ["Ah" "Kd"] :BB [nil nil]} (:hole-cards (postflop/table-state hand at)))))))
  (let [hand (postflop/timeline (spot (str river-spot "&SB_cards=AhKd")))]
    (is (= ["Ah" "Kd"] (get-in (postflop/table-state hand 4) [:hole-cards :SB])))
    (doseq [at (range 5 (count (:states hand)))]
      (is (not (contains? (:hole-cards (postflop/table-state hand at)) :SB))))))

(deftest fold-and-rewind-hole-cards
  (doseq [[assignment pair] [["" [nil nil]]
                             ["&SB_cards=AhKd" ["Ah" "Kd"]]
                             ["&SB_cards=AhKd&SB_hidden=1" [nil nil]]]]
    (let [full (spot (str heads-up "&BB_cards=QsJd" assignment))
          hand (postflop/timeline full)
          folded (postflop/table-state hand 12)
          shared (postflop/to-params (postflop/through-position full folded) nil)
          rewound (postflop/table-state hand 11)]
      (is (= {:BB ["Qs" "Jd"]} (:hole-cards folded)))
      (is (not-any? #(.has shared %) ["SB_cards" "SB_hidden"]))
      (is (= "QsJd" (.get shared "BB_cards")))
      (is (= {:SB pair :BB ["Qs" "Jd"]} (:hole-cards rewound))))))

(deftest share-hole-cards
  (let [full (spot "tablesize=3&BTN_cards=as10H&SB_cards=QsJd&SB_hidden=1&BB_cards=2c3d")
        resized (postflop/from-params (postflop/to-params (assoc full :table-size "2") nil))
        table (postflop/table-state resized)
        decision (postflop/through-position resized table)
        params (postflop/to-params decision nil)]
    (is (= {:BTN {:cards "AsTh" :face-down? false} :SB {:cards "QsJd" :face-down? true}
            :BB {:cards "2c3d" :face-down? false}}
           (:hole-cards full) (:hole-cards resized)))
    (is (= {:SB [nil nil] :BB ["2c" "3d"]} (:hole-cards table)))
    (is (= (select-keys (:hole-cards full) [:BB]) (:hole-cards decision)))
    (is (not-any? #(.has params %) ["BTN_cards" "SB_cards" "SB_hidden"]))
    (is (= table (postflop/table-state (postflop/from-params params))))))

(deftest edit-hole-cards
  (let [original (spot "tablesize=3&BTN_cards=AcKc&SB_cards=QsJd&SB_hidden=1&BB_cards=2c3d")
        draft (postflop/hand-input original)
        cleared (assoc-in draft [:hole-cards :SB :cards] "")
        replaced (assoc-in cleared [:hole-cards :SB :cards] "ah 10s")
        parsed (postflop/parse-hand original replaced)
        full (merge original parsed)
        table (postflop/table-state full)
        shared (postflop/to-params (postflop/through-position full table) nil)]
    (is (= (dissoc (:hole-cards original) :SB) (:hole-cards (postflop/parse-hand original cleared))))
    (is (= {:cards "AhTs" :face-down? true} (get-in parsed [:hole-cards :SB])))
    (is (= [nil nil] (get-in table [:hole-cards :SB])))
    (is (not-any? #(.has shared %) ["SB_cards" "SB_hidden"]))
    (is (= "AcKc" (.get shared "BTN_cards")))
    (is (string? (:error (postflop/parse-hand original (assoc replaced :board "Ah4d5s")))))
    (is (string? (:error (postflop/parse-hand original (assoc-in draft [:hole-cards :BB :cards] "Qs2h")))))))

(deftest submit-after-resizing
  (let [full (spot "tablesize=3&BTN_cards=AsKh&BTN_hidden=1&SB_cards=Ts9d&BB_cards=2c3d")
        draft (-> (postflop/hand-input full)
                  (assoc-in [:hole-cards :BTN :cards] "invalid")
                  (assoc-in [:hole-cards :SB :cards] "")
                  (assoc-in [:hole-cards :BB :cards] "7h6d"))
        resized (assoc full :table-size "2")
        parsed (postflop/parse-hand resized draft)
        restored (merge full parsed)]
    (is (= {:BTN {:cards "AsKh" :face-down? true} :BB {:cards "7h6d" :face-down? false}}
           (:hole-cards parsed)))
    (is (= {:BTN [nil nil] :SB [nil nil] :BB ["7h" "6d"]}
           (:hole-cards (postflop/table-state restored))))
    (is (string? (:error (postflop/parse-hand full draft))))))

(deftest action-input
  (let [hand {:actions "R3-C / X-B2-C / X-X / B4" :board "AsTh3s8c2c"}]
    (is (= hand (postflop/parse-input "r3-c/ x b2 c / x-x / b4" "as th 3s 8c 2c" "")))
    (is (= hand (postflop/parse-input "R3-C / X-B2-C-8c-X-X-2c-B4" "AsTh3s" "")))
    (is (= hand (postflop/parse-input "R3-C / X-B2-C / X-X-2c-B4" "AsTh3s8c" "")))
    (is (= hand (postflop/parse-input "R3-C-AsTh3s-X-B2-C-8c-X-X-2c-B4" "" ""))))
  (is (= {:board "AsTh3s" :actions "X-B2"} (postflop/parse-input "AsTh3s-X-B2" "" "7")))
  (doseq [text ["R3-C-AsTh3s-X-X-As" "R3-C-2c-X" "R3-C/ X / X / X / X"
                "https://app.gtowizard.com/solutions?board=AsTh3s&flop_actions=X" "flop_actions=X"]]
    (is (string? (:error (postflop/parse-input text "" ""))))))

(deftest replay-through-river
  (let [hand (spot river-spot)
        table (postflop/table-state hand)
        {:keys [streets]} table]
    (is (= ["6" "200" "R2.5-F-F-F-F-C / X-R4.1-C / X-R24-C / X"]
           ((juxt :table-size :stack-size :actions) hand)))
    (is (nil? (:error table)))
    (is (= [61.7 :LJ #{:HJ :CO :BTN :SB}] ((juxt :pot :active-seat :folds) table)))
    (is (= [169.4 169.4] ((juxt :LJ :BB) (:stacks table))))
    (is (= [:preflop :flop :turn :river] (mapv :street streets)))
    (is (= [[] ["As" "Th" "3s"] ["8c"] ["2c"]] (mapv :cards streets)))
    (is (= [6 3 3 1] (mapv (comp count :history) streets)))
    (is (= [:check :bet :call] (mapv :action (:history (second streets)))))))

(deftest continue-typing-on-the-new-street
  (let [flop (postflop/parse-input "R3-C-AsTh3s" "" "")
        turn (postflop/parse-input (str (postflop/action-text flop) "X-B2-C-8c") (:board flop) "")
        river (postflop/parse-input (str (postflop/action-text turn) "X-X-2c") (:board turn) "")]
    (is (= "R3-C / " (postflop/action-text flop)))
    (is (= "R3-C / X-B2-C / " (postflop/action-text turn)))
    (is (= "R3-C / X-B2-C / X-X / " (postflop/action-text river)))
    (is (= "AsTh3s8c2c" (:board river))))
  (is (= "/ " (postflop/action-text (spot "board=AsTh3s"))))
  (is (= "" (postflop/action-text (spot "board=AsTh3s&pot=10"))))
  (is (= "X-X / " (postflop/action-text (spot "board=AsTh3s8c&pot=10&flop_actions=X-X")))))

(deftest share-postflop
  (doseq [query [river-spot "tablesize=3&actions=R3-F-C&board=Kh9s2c&ante=1&bba=1&title=A+%26+B"
                 "pot=0&tablesize=2&board=AcQh3d&flop_actions=X-B2"
                 "board=7s3c2dTh&turn_actions=B3&strategy=0,10000,0,0:AA"]]
    (let [hand (spot query)
          params (postflop/to-params hand (strategy/encode-strategy (:strategy hand)))
          restored (postflop/from-params params)]
      (is (nil? (.get params "actions")))
      (is (= (dissoc hand :strategy) (dissoc restored :strategy)))
      (is (= (when (not= strategy/all-fold (:strategy hand))
               (strategy/encode-strategy (:strategy hand)))
             (.get params "strategy")))
      (is (= (:strategy hand) (:strategy restored)))
      (is (= (postflop/table-state hand) (postflop/table-state restored))))))

(deftest board-without-history
  (let [table (replay "board=9c7s6s2cTd&tablesize=2")]
    (is (= ["9c" "7s" "6s" "2c" "Td"] (:cards table)))
    (is (= [0 :BB nil] ((juxt :pot :active-seat :error) table)))
    (is (every? empty? (map :history (:streets table)))))
  (let [table (replay "pot=12&tablesize=2&board=AsKh7s&flop_actions=X-R2-R6")]
    (is (= [20 :SB nil] ((juxt :pot :active-seat :error) table)))
    (is (= [:flop] (mapv :street (:streets table))))
    (is (= [:check :bet :raise] (mapv :action (:history table))))))

(deftest stop-at-first-invalid-action
  (testing "An incomplete or ended hand cannot advance"
    (doseq [actions ["R3" "R3-F" "R3-X"]]
      (let [table (replay (str "tablesize=2&board=Kh8c2d&preflop_actions=" actions))]
        (is (string? (:error table)))
        (is (= [] (:cards table)))
        (is (= [:preflop] (mapv :street (:streets table)))))))
  (testing "Valid flop actions and cards survive a bad action"
    (let [table (replay "tablesize=2&preflop_actions=R3-C&board=Kh8c2d3d&flop_actions=X-B2-X")]
      (is (string? (:error table)))
      (is (= [:preflop :flop] (mapv :street (:streets table))))
      (is (= ["Kh" "8c" "2d"] (:cards table)))
      (is (= [8 :BB] ((juxt :pot :active-seat) table)))))
  (testing "An action past the available board needs its missing card"
    (let [table (replay "tablesize=2&board=AsTh3s&turn_actions=X")]
      (is (re-find #"turn" (:error table)))
      (is (= ["As" "Th" "3s"] (:cards table)))))
  (testing "Entering a starting pot for a four-street hand retains all actions for correction"
    (let [hand (assoc (spot "tablesize=2&board=AsTh3s8c2c&actions=R3-C/X-X/X-X/X") :collected-pot "5")
          restored (postflop/from-params (postflop/to-params hand ""))]
      (is (= (:actions hand) (:actions restored)))
      (is (string? (:error (postflop/table-state restored)))))))
