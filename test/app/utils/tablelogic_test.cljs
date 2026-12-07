(ns app.utils.tablelogic-test
  (:require [cljs.test :refer-macros [deftest is testing]]
            [app.utils.tablelogic :as table]))

(def six (:6 table/seatnames))
(def heads-up (:2 table/seatnames))

(deftest preflop-blinds-and-calls
  (let [start (table/derive-table-state six 80 "")
        limp (table/derive-table-state six 80 "C")
        spot (table/derive-table-state six 80 "F-R3-C")]
    (is (= [:LJ :BTN 1.5] ((juxt :active-seat :button-seat :pot) start)))
    (is (= [79.5 79] ((juxt :SB :BB) (:stacks start))))
    (is (= [:HJ 2.5] ((juxt :active-seat :pot) limp)))
    (is (= 79 (get-in limp [:stacks :LJ])))
    (is (= [#{:LJ} :BTN 7.5] ((juxt :folds :active-seat :pot) spot)))
    (is (= [77 77] ((juxt :HJ :CO) (:stacks spot)))))
  (testing "The small blind completes, then the big blind still has its option"
    (let [complete (table/derive-table-state heads-up 80 "C")]
      (is (= [2 :SB :BB] ((juxt :pot :button-seat :active-seat) complete)))
      (is (= 79 (get-in complete [:stacks :SB])))
      (is (nil? (:active-seat (table/derive-table-state heads-up 80 "C-X"))))
      (is (= :SB (:active-seat (table/derive-table-state heads-up 80 "C-R3"))))))
  (testing "No option remains once everyone else folds"
    (is (nil? (:active-seat (table/derive-table-state six 80 "F-F-F-F-F"))))))

(deftest raises-and-all-ins
  (testing "A new raise reopens action to callers and skips folders"
    (let [result (table/derive-table-state six 80 "C-F-R2.2-F-F-F-R3.4-C")]
      (is (nil? (:error result)))
      (is (nil? (:active-seat result)))
      (is (= 8.3 (:pot result)))
      (is (= 76.6 (get-in result [:stacks :LJ])))))
  (testing "A short all-in raise and call can close the street"
    (doseq [jam ["AI" "RAI" "R1.5"]]
      (let [result (table/derive-table-state heads-up 1.5 (str jam "-C"))]
        (is (= 3 (:pot result)))
        (is (= {:SB 0 :BB 0} (:stacks result)))
        (is (nil? (:active-seat result)))
        (is (nil? (:error result))))))
  (testing "A blind cannot contribute more than its stack or act once all-in"
    (let [short (table/derive-table-state heads-up 0.75 "C")]
      (is (= {:SB 0 :BB 0} (:stacks short)))
      (is (= 1.5 (:pot short)))
      (is (nil? (:active-seat short)))
      (is (nil? (:error short))))
    (doseq [depth [0.25 0.5]]
      (is (nil? (:active-seat (table/derive-table-state heads-up depth "")))))
    (doseq [depth [0.75 1]]
      (is (= :SB (:active-seat (table/derive-table-state heads-up depth ""))))
      (is (nil? (:active-seat (table/derive-table-state heads-up depth "C")))))))

(deftest postflop-pot-and-order
  (testing "A collected pot is visible before chips move this street"
    (let [start (table/derive-table-state six 40 "" 7.5)]
      (is (= [7.5 :SB :BTN] ((juxt :pot :active-seat :button-seat) start)))
      (is (every? zero? (vals (:bets start))))
      (is (every? #(= 40 %) (vals (:stacks start))))))
  (testing "Heads-up acts BB, then button, and a zero collected pot is explicit"
    (is (= :BB (:active-seat (table/derive-table-state heads-up 40 "" 0))))
    (is (= :SB (:active-seat (table/derive-table-state heads-up 40 "X" 0))))
    (is (nil? (:active-seat (table/derive-table-state heads-up 40 "X-X" 0)))))
  (let [result (table/derive-table-state heads-up 40 "X-B2.5-R5-C" 7.5)]
    (is (nil? (:error result)))
    (is (nil? (:active-seat result)))
    (is (= 17.5 (:pot result)))
    (is (= {:SB 35 :BB 35} (:stacks result)))))

(deftest invalid-actions-preserve-prefix
  (doseq [[prior token] [["" "Rbad"] ["" "B3"] ["" "R1.1"] ["" "R81"]
                         ["" "X"] ["R3" "R4"] ["R3" "R3"] ["F" "R3"]]]
    (let [valid (table/derive-table-state heads-up 80 prior)
          result (table/derive-table-state heads-up 80 (if (= "" prior) token (str prior "-" token)))]
      (is (= valid (dissoc result :error)))
      (is (string? (:error result)))
      (is (.includes (:error result) (pr-str token)))))
  (doseq [actions ["R3" "B0" "B3-B5"]]
    (is (string? (:error (table/derive-table-state six 20 actions 10))))))

(deftest legacy-action-notation
  (is (= (table/derive-table-state six 80 "F--R3-C-")
         (table/derive-table-state six 80 "F-R3-C")))
  (is (= (table/derive-table-state heads-up 80 "C-C")
         (table/derive-table-state heads-up 80 "C-X")))
  (is (= (table/derive-table-state heads-up 80 "C-C" 4)
         (table/derive-table-state heads-up 80 "X-X" 4))))

(deftest bad-setup-produces-no-actor
  (doseq [[seats depth pot] [[nil 80 nil] [9 80 nil] [[:SB] 80 nil] [[:SB :SB] 80 nil]
                             [six 0 nil] [six -1 nil] [six js/NaN nil] [six js/Infinity nil]
                             [six nil nil] [six 80 ""] [six 80 -1] [six 80 js/Infinity]]]
    (let [result (table/derive-table-state seats depth "" pot)]
      (is (string? (:error result)))
      (is (nil? (:active-seat result)))
      (is (= {} (:stacks result))))))

(deftest chip-layers-keep-their-order-and-denominations
  (is (= [[:Blue 0] [:Red 1] [:Green 2] [:Black 3]] (table/stack-chips 131)))
  (is (= (map #(vector :Black %) (range 21)) (table/stack-chips 2100)))
  (is (= 256 (count (table/stack-chips 1e20)))))
