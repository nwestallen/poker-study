(ns app.utils.pokerstars-test
  (:require [cljs.test :refer-macros [deftest is]]
            [clojure.string :as str]
            [app.utils.pokerstars :as pokerstars]
            [app.utils.postflop :as postflop]))

(def cash
  "PokerStars Hand #101: Hold'em No Limit ($0.10/$0.25 USD) - 2026/01/10 12:00:00 ET
Table 'Cedar' 6-max Seat #5 is the button
Seat 2: River North ($30 in chips)
Seat 4: Waiting ($25 in chips) is sitting out
Seat 5: Hero ($25 in chips)
Seat 6: Small ($12.50 in chips)
Small: posts small blind $0.10
River North: posts big blind $0.25
*** HOLE CARDS ***
Dealt to Hero [Ac Kd]
Hero: raises $0.50 to $0.75
Small: folds
River North: calls $0.50
*** FLOP *** [As Th 5c]
River North: checks
Hero: bets $1
River North: calls $1
*** TURN *** [As Th 5c] [8s]
River North: checks
Hero: checks
*** RIVER *** [As Th 5c 8s] [2c]
River North: checks
Hero: checks
*** SHOW DOWN ***
River North: shows [Ts Td] (three of a kind, Tens)
Hero: shows [Ac Kd] (a pair of Aces)
River North collected $3.42 from pot
*** SUMMARY ***
Total pot $3.60 | Rake $0.18
Board [As Th 5c 8s 2c]
Seat 2: River North (big blind) showed [Ts Td] and won ($3.42) with three of a kind, Tens")

(deftest cash-game-showdown
  (let [spot (pokerstars/parse cash)
        table (postflop/table-state spot)]
    (is (nil? (:error spot)))
    (is (= {:BTN 100 :SB 50 :BB 120} (:starting-stacks table)))
    (is (= {:preflop ["R3" "F" "C"] :flop ["X" "B4" "C"] :turn ["X" "X"] :river ["X" "X"]}
           (:actions spot)))
    (is (= ["As" "Th" "5c" "8s" "2c"] (:cards table)))
    (is (= {:BTN ["Ac" "Kd"] :BB ["Ts" "Td"]} (:hole-cards table)))
    (is (= [:showdown 14.4 {:BB 13.68} 0.72] ((juxt :type :pot :awards :rake) (:result table))))
    (is (= {:BTN 93 :SB 49.6 :BB 126.68} (:stacks table)))))

(deftest replay-before-showdown
  (let [params (postflop/to-params (pokerstars/parse cash) nil)
        spot (postflop/from-params params)
        end (postflop/table-state spot)
        before (postflop/table-state (assoc spot :at (dec (:last-step end))))
        decision (postflop/through-position spot before)
        quiz (postflop/from-params (postflop/to-params decision nil))]
    (is (not (re-find #"Hero|North|Cedar" (str params))))
    (is (= {:BB 13.68} (get-in end [:result :awards])))
    (is (= ["Ts" "Td"] (get-in end [:hole-cards :BB])))
    (is (= {:BTN ["Ac" "Kd"] :BB [nil nil]} (:hole-cards before)))
    (is (nil? (:result before)))
    (is (= [:BTN] (keys (:hole-cards quiz))))
    (is (empty? (:awards quiz)))
    (is (= [:BTN ["X"]] [(:active-seat (postflop/table-state quiz)) (get-in quiz [:actions :river])]))))

(deftest edit-imported-hand
  (let [spot (pokerstars/parse cash)
        draft (postflop/hand-input spot)
        submit #(postflop/table-state (merge spot (postflop/parse-hand spot %)))
        revealed (submit (update-in draft [:hole-cards :BB] dissoc :showdown?))
        folded (submit (assoc-in draft [:actions :river] "B5-F"))
        changed (submit (assoc-in draft [:hole-cards :BB :cards] "7c6c"))]
    (is (= 0.72 (get-in revealed [:result :rake])))
    (is (= {:type :uncontested :pot 14.4 :awards {:BB 14.4}} (:result folded)))
    (is (= [nil nil] (get-in folded [:hole-cards :BB])))
    (is (= {:BTN 14.4} (get-in changed [:result :awards])))))

(def tournament
  "PokerStars Hand #102: Tournament #10, $1+$0.10 USD Hold'em No Limit - Level IV (50/100)
Table '10 1' 9-max Seat #7 is the button
Seat 1: West (510 in chips)
Seat 7: East (1010 in chips)
West: posts the ante 10
East: posts the ante 10
East: posts small blind 50
West: posts big blind 100
*** HOLE CARDS ***
Dealt to East [Ah Ac]
")

(deftest heads-up-all-in
  (let [spot (pokerstars/parse
              (str tournament
                   "East: raises 900 to 1000 and is all-in
West: calls 400 and is all-in
Uncalled bet (500) returned to East
*** FLOP *** [Jd 9h 4c]
*** TURN *** [Jd 9h 4c] [3d]
*** RIVER *** [Jd 9h 4c 3d] [2s]
*** SHOW DOWN ***
East: shows [Ah Ac] (a pair of Aces)
West: shows [Kd Kh] (a pair of Kings)
East collected 1020 from pot
*** SUMMARY ***
Total pot 1020 | Rake 0"))
        table (postflop/table-state spot)]
    (is (= [0.1 :SB] [(:ante spot) (:button-seat table)]))
    (is (= [0 0 0 3 4 5] (mapv (comp count :cards) (:states (postflop/timeline spot)))))
    (is (= {:SB 15.2 :BB 0} (:stacks table)))))

(deftest uncalled-raise
  (let [spot (pokerstars/parse
              (str tournament
                   "East: raises 200 to 300
West: folds
Uncalled bet (200) returned to East
East collected 220 from pot
*** SUMMARY ***
Total pot 220 | Rake 0"))
        table (postflop/table-state spot)]
    (is (= [:uncontested 2.2 {:SB 2.2}] ((juxt :type :pot :awards) (:result table))))
    (is (= {:SB 2} (:returned table)))
    (is (= {:SB 11.2 :BB 4} (:stacks table)))))

(deftest mucked-hand
  (let [text (-> cash
                 (str/replace #"River North: shows .*" "River North: mucks hand")
                 (str/replace "River North collected" "Hero collected")
                 (str/replace #"Seat 2: River North \(big blind\).*" "Seat 2: River North (big blind) mucked [Ts 9d]"))
        spot (postflop/from-params (postflop/to-params (pokerstars/parse text) nil))
        table (postflop/table-state spot)
        quiz (postflop/through-position spot table)]
    (is (= {:BTN 13.68} (:awards (:result table))))
    (is (= {:cards ["Ts" "9d"] :face-down? true} (get-in spot [:hole-cards :BB])))
    (is (= [nil nil] (get-in table [:hole-cards :BB])))
    (is (nil? (get-in quiz [:hole-cards :BB])))))

(deftest invalid-history
  (doseq [text ["not a hand" (str cash "\n" cash)
                (str/replace cash "Hero: raises" "River North: raises")
                (str/replace cash "calls $0.50" "calls $0.85")
                (str/replace cash "River North collected" "Hero collected")
                (str/replace cash "*** FLOP ***" "*** FIRST FLOP ***")
                (str/replace cash "River North: checks\nHero: checks\n*** RIVER" "*** RIVER")
                (str/replace cash "As Th 5c" "Ac Th 5c")]]
    (is (string? (:error (pokerstars/parse text))))))
