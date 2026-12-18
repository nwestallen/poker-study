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

(deftest hand-from-url
  (let [settings "tablesize=2&board=as10H3s8c&SB_cards=Ahkd&SB_hidden=1"
        hand (spot (str settings "&preflop_actions=r3+c&turn_actions=x-b2"))
        legacy (spot (str settings "&actions=R3-C//X-B2"))
        params (postflop/to-params legacy (strategy/encode-strategy (:strategy legacy)))]
    (is (= {:actions {:preflop ["R3" "C"] :turn ["X" "B2"]}
            :board ["As" "Th" "3s" "8c"]
            :hole-cards {:SB {:cards ["Ah" "Kd"] :face-down? true}}}
           (select-keys hand [:actions :board :hole-cards])))
    (is (not-any? #(.has params %) ["actions" "strategy"]))
    (is (= hand (postflop/from-params params)))))

(deftest malformed-link-is-editable
  (let [hand (spot "tablesize=2&board=AsTh3x&SB_cards=KhQx")
        draft (postflop/hand-input hand)]
    (is (string? (:error (postflop/table-state hand))))
    (is (= "AsTh3x" (get-in draft [:board :flop])))
    (is (= "KhQx" (get-in draft [:hole-cards :SB :cards])))
    (is (= hand (postflop/from-params (postflop/to-params hand nil))))))

(deftest navigate-a-hand
  (let [hand (postflop/timeline (spot heads-up))
        position #(postflop/table-state hand %)
        facing-bet (position 5)
        turn (position 7)]
    (is (= [0 3 7 10] (mapv :at (:streets facing-bet))))
    (is (= [["As" "Th" "3s"] 6 8 :BB]
           ((juxt :cards :collected-pot :pot :active-seat) facing-bet)))
    (is (= [["As" "Th" "3s" "8c"] 10 {:SB 0 :BB 0}]
           ((juxt :cards :collected-pot :bets) turn)))
    (is (= (:streets (position 12)) (:streets (position 0))))))

(deftest replay-links
  (let [full (assoc (spot heads-up) :at 5)
        restored (postflop/from-params (postflop/to-params full nil))]
    (is (= full restored))
    (is (= [5 12] ((juxt :at :last-step) (postflop/table-state restored)))))
  (doseq [[value expected] [["-3" 0] ["100" 12] ["2.1" 12]]]
    (is (= expected (:at (replay (str heads-up "&at=" value)))) value)))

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

(deftest edit-starting-stacks-during-replay
  (let [hand (spot (str heads-up "&at=5"))
        edit #(postflop/table-state (assoc-in hand [:stack-overrides :SB] %))
        updated (edit 25.5)
        short (edit 4)]
    (is (= [25.5 20.5] (mapv :SB [(:starting-stacks updated) (:stacks updated)])))
    (is (= [4 4 :SB] ((juxt :at :last-step :active-seat) short)))
    (is (re-find #"exceeds the stack" (:error short)))))

(deftest export-boundaries
  (doseq [[query expected]
          [[(str heads-up "&at=1") "tablesize=2&preflop_actions=R3"]
           ["tablesize=2&pot=7.5&board=AsTh3s8c&flop_actions=X-B2-C&at=0"
            "tablesize=2&pot=7.5"]
           ["tablesize=2&pot=0&board=AsTh3s8c&flop_actions=X-B2-C&at=1"
            "tablesize=2&pot=0&board=AsTh3s"]
           ["tablesize=2&pot=7.5&board=AsTh3s8c&flop_actions=X-R2-C&at=3"
            "tablesize=2&pot=7.5&board=AsTh3s&flop_actions=X-R2"]
           ["tablesize=2&depth=3&preflop_actions=AI-C&board=AsTh3s8c2c&at=4"
            "tablesize=2&depth=3&preflop_actions=AI-C&board=AsTh3s8c"]
           ["board=AsTh3s8c2c&turn_actions=B3-C&at=3" "board=AsTh3s8c&turn_actions=B3"]
           ["tablesize=2&preflop_actions=R3-C&board=AsTh3s8c&flop_actions=X-B2-X&at=99"
            "tablesize=2&preflop_actions=R3-C&board=AsTh3s&flop_actions=X-B2"]
           ["tablesize=2&pot=10&flop_actions=X-B2&at=1" "tablesize=2&pot=10&flop_actions=X"]]]
    (let [full (spot query)
          decision (postflop/through-position full (postflop/table-state full))]
      (is (= (dissoc (spot expected) :at) decision) query))))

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
  (is (= [0 0] ((juxt :at :last-step) (replay "tablesize=6&at=4")))))

(deftest board-input
  (is (= {:cards ["As" "Th" "3s" "8c" "2c"]} (postflop/parse-board "AS 10h, 3s/8C/2c")))
  (doseq [text ["AsTh" "AsThAS" "AsTh3s8c2c7c" "AsTh3s!" "AcKxJh"]]
    (is (:error (postflop/parse-board text)) text)))

(deftest hole-card-input
  (let [original (spot "tablesize=3")
        draft (assoc (postflop/hand-input original) :hole-cards
                     {:BTN {:cards "as 10H"} :SB {:cards "qsJd" :face-down? true} :BB {:cards ""}})
        flop (assoc-in draft [:board :flop] "9s7s2c")]
    (is (= {:actions {:preflop ["R3" "C"]} :board ["9s" "7s" "2c"]
            :hole-cards {:BTN {:cards ["As" "Th"] :face-down? false} :SB {:cards ["Qs" "Jd"] :face-down? true}}}
           (postflop/parse-hand original (assoc-in flop [:actions :preflop] "R3-C"))))
    (doseq [cards ["Ac" "AcKh8s" "AcKx" "AcAC" "JdKh" "9sKh"]]
      (is (:error (postflop/parse-hand original (assoc-in flop [:hole-cards :BTN :cards] cards))) cards))
    (let [inline (assoc-in draft [:actions :preflop] "R3-C-9s7s2c-X-X-Qs")]
      (is (:error (postflop/parse-hand original inline)))))
  (is (:error (replay "SB_cards=QsJd&BB_cards=JdTh&BB_hidden=1"))))

(deftest fold-and-rewind-hole-cards
  (let [full (spot (str river-spot "&SB_cards=AhKd&BB_cards=QsJd"))
        hand (postflop/timeline full)
        river (postflop/table-state hand nil)
        shared (postflop/to-params (postflop/through-position full river) nil)]
    (is (not (contains? (:hole-cards river) :SB)))
    (is (not (.has shared "SB_cards")))
    (is (= "QsJd" (.get shared "BB_cards")))
    (is (= ["Ah" "Kd"] (get-in (postflop/table-state hand 4) [:hole-cards :SB])))))

(deftest share-hole-cards
  (let [full (spot "tablesize=3&BTN_cards=as10H&SB_cards=QsJd&SB_hidden=1&BB_cards=2c3d")
        resized (postflop/from-params (postflop/to-params (assoc full :table-size "2") nil))
        table (postflop/table-state resized)
        decision (postflop/through-position resized table)
        params (postflop/to-params decision nil)]
    (is (= {:BTN {:cards ["As" "Th"] :face-down? false} :SB {:cards ["Qs" "Jd"] :face-down? true}
            :BB {:cards ["2c" "3d"] :face-down? false}}
           (:hole-cards full) (:hole-cards resized)))
    (is (= {:SB [nil nil] :BB ["2c" "3d"]} (:hole-cards table)))
    (is (= (select-keys (:hole-cards full) [:BB]) (:hole-cards decision)))
    (is (not-any? #(.has params %) ["BTN_cards" "SB_cards" "SB_hidden"]))
    (is (= table (postflop/table-state (postflop/from-params params))))))

(deftest submit-after-resizing
  (let [full (spot "tablesize=3&BTN_cards=AsKh&BTN_hidden=1&SB_cards=Ts9d&BB_cards=2c3d")
        draft (-> (postflop/hand-input full)
                  (assoc-in [:hole-cards :BTN :cards] "invalid")
                  (assoc-in [:hole-cards :SB :cards] "")
                  (assoc-in [:hole-cards :BB :cards] "7h6d"))
        resized (assoc full :table-size "2")
        parsed (postflop/parse-hand resized draft)
        edited (postflop/parse-hand full (assoc-in draft [:hole-cards :BTN :cards] "ah 10s"))]
    (is (= {:BTN {:cards ["As" "Kh"] :face-down? true} :BB {:cards ["7h" "6d"] :face-down? false}}
           (:hole-cards parsed)))
    (is (= {:cards ["Ah" "Ts"] :face-down? true} (get-in edited [:hole-cards :BTN])))
    (is (:error (postflop/parse-hand full draft)))))

(deftest action-input
  (let [original (spot "tablesize=2")
        draft (postflop/hand-input original)
        hand {:actions {:preflop ["R3" "C"] :flop ["X" "B2" "C"] :turn ["X" "X"] :river ["B4"]}
              :board ["As" "Th" "3s" "8c" "2c"] :hole-cards {}}]
    (doseq [[text flop turn river] [["r3-c/ x b2 c / x-x / b4" "as th 3s" "8c" "2c"]
                                    ["R3-C / X-B2-C-8c-X-X-2c-B4" "AsTh3s" "" ""]
                                    ["R3-C / X-B2-C / X-X-2c-B4" "AsTh3s" "8c" ""]
                                    ["R3-C-AsTh3s-X-B2-C-8c-X-X-2c-B4" "" "" ""]]]
      (let [entry (-> draft
                      (assoc-in [:actions :preflop] text)
                      (assoc :board {:flop flop :turn turn :river river}))]
        (is (= hand (postflop/parse-hand original entry)) text)))
    (doseq [text ["R3-C-AsTh3s-X-X-As" "R3-C-2c-X" "R3-C/ X / X / X / X" "flop_actions=X"]]
      (is (:error (postflop/parse-hand original (assoc-in draft [:actions :preflop] text))) text))
    (let [inline (assoc-in draft [:actions :preflop] "R3-C-AsTh3s-X-X")]
      (is (:error (postflop/parse-hand original (assoc-in inline [:board :flop] "QsJh9s"))))
      (is (:error (postflop/parse-hand original (assoc-in inline [:actions :flop] "B2"))))))
  (let [original (spot "pot=7")
        draft (assoc-in (postflop/hand-input original) [:actions :flop] "AsTh3s-X-B2")]
    (is (= {:board ["As" "Th" "3s"] :actions {:flop ["X" "B2"]} :hole-cards {}}
           (postflop/parse-hand original draft)))))

(deftest replay-through-river
  (let [{:keys [streets] :as table} (replay river-spot)]
    (is (= [61.7 :LJ #{:HJ :CO :BTN :SB}] ((juxt :pot :active-seat :folds) table)))
    (is (= [169.4 169.4] ((juxt :LJ :BB) (:stacks table))))
    (is (= [:preflop :flop :turn :river] (mapv :street streets)))
    (is (= [[] ["As" "Th" "3s"] ["8c"] ["2c"]] (mapv :cards streets)))
    (is (= [6 3 3 1] (mapv (comp count :history) streets)))
    (is (= [:check :bet :call] (mapv :action (:history (second streets)))))))

(deftest edit-streets
  (let [full (spot (str heads-up "&at=0"))
        draft (postflop/hand-input full)]
    (is (= {:preflop "R3-C" :flop "X-B2-C" :turn "X-X" :river "B5-F"} (:actions draft)))
    (is (= {:flop "AsTh3s" :turn "8c" :river "2c"} (:board draft)))
    (is (= (select-keys full [:actions :board :hole-cards]) (postflop/parse-hand full draft))))
  (let [original (spot "board=AsTh3s8c2c&river_actions=B5")
        draft (postflop/hand-input original)
        edited (-> draft
                   (assoc-in [:actions :turn] "x b3 c")
                   (assoc-in [:actions :river] "")
                   (assoc-in [:board :flop] "aS 10h, 4D")
                   (assoc-in [:board :river] ""))]
    (is (= {:preflop "" :flop "" :turn "" :river "B5"} (:actions draft)))
    (is (= (spot "board=AsTh4d8c&turn_actions=X-B3-C")
           (merge original (postflop/parse-hand original edited))))))

(deftest edit-streets-with-starting-pot
  (let [original (spot "pot=0&board=AsTh3s&flop_actions=X-X")
        draft (postflop/hand-input original)
        edited (-> draft (assoc-in [:board :turn] "8C") (assoc-in [:actions :turn] "b3"))]
    (is (= {:flop "X-X" :turn "" :river ""} (:actions draft)))
    (is (= {:flop "AsTh3s" :turn "" :river ""} (:board draft)))
    (is (= (spot "pot=0&board=AsTh3s8c&flop_actions=X-X&turn_actions=B3")
           (merge original (postflop/parse-hand original edited))))))

(deftest invalid-street-cards
  (let [original (spot "tablesize=2&SB_cards=AhKd&SB_hidden=1")
        draft (postflop/hand-input original)]
    (doseq [[flop turn river] [["AsTh" "8c" ""] ["AsTh3s4d" "8c" ""]
                               ["AsTh3s" "8c2c" ""] ["AsTh3s" "8c" "2c4d"]
                               ["" "8c" ""] ["AsTh3s" "" "2c"]
                               ["AsTh3s" "8c" "10H"] ["AsTh3s" "8c" "Kd"]]]
      (let [board {:flop flop :turn turn :river river}]
        (is (string? (:error (postflop/parse-hand original (assoc draft :board board)))) (pr-str board))))))

(deftest postflop-opening-raise
  (let [table (replay "pot=12&tablesize=2&board=AsKh7s&flop_actions=X-R2-R6")]
    (is (= [20 :SB nil] ((juxt :pot :active-seat :error) table)))
    (is (= [:flop] (mapv :street (:streets table))))
    (is (= [:check :bet :raise] (mapv :action (:history table))))))

(deftest stop-at-first-invalid-action
  (testing "An incomplete or ended hand cannot advance"
    (doseq [actions ["R3" "R3-F" "R3-X"]]
      (let [table (replay (str "tablesize=2&board=Kh8c2d&preflop_actions=" actions))]
        (is (:error table) actions)
        (is (= [] (:cards table)) actions))))
  (testing "Valid flop actions and cards survive a bad action"
    (let [table (replay "tablesize=2&preflop_actions=R3-C&board=Kh8c2d3d&flop_actions=X-B2-X&at=9")]
      (is (:error table))
      (is (= [:preflop :flop] (mapv :street (:streets table))))
      (is (= ["Kh" "8c" "2d"] (:cards table)))
      (is (= [5 5 8 :BB] ((juxt :at :last-step :pot :active-seat) table)))))
  (testing "An action past the available board needs its missing card"
    (let [table (replay "tablesize=2&board=AsTh3s&turn_actions=X")]
      (is (re-find #"turn" (:error table)))
      (is (= ["As" "Th" "3s"] (:cards table)))))
  (testing "Entering a starting pot for a four-street hand retains all actions for correction"
    (let [hand (assoc (spot "tablesize=2&board=AsTh3s8c2c&actions=R3-C/X-X/X-X/X") :collected-pot 5)
          restored (postflop/from-params (postflop/to-params hand ""))]
      (is (= (:actions hand) (:actions restored)))
      (is (string? (:error (postflop/table-state restored)))))))
