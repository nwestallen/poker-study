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

(deftest board-input
  (doseq [[text cards] [["" []] ["asTh3S" ["As" "Th" "3s"]]
                        ["AS 10h, 3s 8C" ["As" "Th" "3s" "8c"]]
                        ["AsTh3s/8c/2c" ["As" "Th" "3s" "8c" "2c"]]]]
    (is (= {:cards cards} (postflop/parse-board text))))
  (doseq [text ["As" "AsTh" "AsThAS" "as 10h tH" "AsTh3s8c2c7c" "AsTh3s!" "1sTh3s" "AcKxJh"]]
    (is (string? (:error (postflop/parse-input "" text ""))))))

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
