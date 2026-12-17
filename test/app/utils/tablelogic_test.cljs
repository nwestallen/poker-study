(ns app.utils.tablelogic-test
  (:require [cljs.test :refer-macros [deftest is testing]]
            [app.utils.tablelogic :as table]))

(def six (:6 table/seatnames))
(def heads-up (:2 table/seatnames))

(deftest action-history
  (testing "Only valid actions appear, in turn order, including seats acting again"
    (let [state (table/derive-table-state (:3 table/seatnames) 80 "C-F-R3-C-X-F")]
      (is (string? (:error state)))
      (is (= [{:seat :BTN :action :call :bet 1}
              {:seat :SB :action :fold :bet 0.5}
              {:seat :BB :action :raise :bet 3}
              {:seat :BTN :action :call :bet 3}]
             (:history state)))))
  (testing "A call without a wager to match is a check"
    (is (= [{:seat :BB :action :check :bet 0}
            {:seat :SB :action :bet :bet 2.5}
            {:seat :BB :action :raise :bet 5}]
           (:history (table/derive-table-state heads-up 40 "C-B2.5-R5" 7.5)))))
  (testing "The shove retains its original size before any unmatched chips are returned"
    (doseq [actions ["AI-C" "RAI-C"]]
      (is (= [{:seat :SB :action :all-in :bet 3}
              {:seat :BB :action :call :bet 2}]
             (:history (table/derive-table-state heads-up 3 actions nil {:ante 1 :big-blind-ante? true})))))))

(deftest preflop-blinds-and-calls
  (let [start (table/derive-table-state six 80 "")
        limp (table/derive-table-state six 80 "C")
        spot (table/derive-table-state six 80 "F-R3-C")]
    (is (= [] (:history start)))
    (is (= [0 0 0] (mapv :collected-pot [start limp spot])))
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

(deftest individual-starting-stacks
  (let [seats (:3 table/seatnames)
        depths {:BTN 45 :SB 20.5 :BB 4.25}
        [start raised called preflop] (table/opening-states seats depths "R4-C-C" nil {:ante 0.25})
        flop (table/next-street preflop "X-AI-C")]
    (is (= {:BTN 44.75 :SB 19.75 :BB 3} (:stacks start)))
    (is (= [:BTN :SB :BB nil] (mapv :active-seat [start raised called preflop])))
    (is (= {:BTN 40.75 :SB 16.25 :BB 0} (:stacks preflop)))
    (is (= [12.75 45.25] (mapv :pot [preflop flop])))
    (is (= [{:seat :SB :action :check :bet 0}
            {:seat :BTN :action :all-in :bet 40.75}
            {:seat :SB :action :call :bet 16.25}]
           (:history flop)))
    (is (= {:BTN 24.5 :SB 0 :BB 0} (:stacks flop)))
    (is (nil? (:active-seat flop)))
    (is (nil? (:error flop))))
  (testing "The big blind ante and raise limit use the big blind's own stack"
    (let [play #(table/derive-table-state heads-up {:SB 30 :BB 4.5} % nil {:ante 1 :big-blind-ante? true})
          called (play "C-AI-C")]
      (is (string? (:error (play "C-R4"))))
      (is (= {:SB 26.5 :BB 0} (:stacks called)))
      (is (= 8 (:pot called))))))

(deftest short-big-blind
  (let [play #(table/derive-table-state (:3 table/seatnames) {:BTN 10 :SB 20 :BB 0.75} %)]
    (testing "Two live stacks must still call a full blind or raise to at least two"
      (is (= {:BTN 1 :SB 1 :BB 0.75} (:bets (play "C-C"))))
      (is (string? (:error (play "R1.75"))))
      (is (nil? (:error (play "R2")))))
    (testing "One live stack only needs to match the short blind"
      (is (= {:BTN 0 :SB 0.75 :BB 0.75} (:bets (play "F-C"))))
      (is (= {:BTN 0.75 :SB 0.5 :BB 0.75} (:bets (play "C-F")))))))

(deftest ante-payments
  (testing "Zero in either mode preserves the blind-only hand"
    (doseq [big-blind? [false true]]
      (is (= (table/derive-table-state six 80 "F-R3-C")
             (table/derive-table-state six 80 "F-R3-C" nil {:ante 0 :big-blind-ante? big-blind?})))))
  (testing "Individual antes stay in the pot after a fold and leave calls at one big blind"
    (let [state (table/derive-table-state six 80 "F-C" nil {:ante 0.25})]
      (is (nil? (:error state)))
      (is (= 1.5 (:collected-pot state)))
      (is (= [4 :CO #{:LJ}] ((juxt :pot :active-seat :folds) state)))
      (is (= {:LJ 0 :HJ 1 :CO 0 :BTN 0 :SB 0.5 :BB 1} (:bets state)))
      (is (= {:LJ 79.75 :HJ 78.75 :CO 79.75 :BTN 79.75 :SB 79.25 :BB 78.75}
             (:stacks state)))))
  (testing "The big blind posts the stated ante once and keeps its option after a call"
    (let [state (table/derive-table-state heads-up 80 "C" nil {:ante 1 :big-blind-ante? true})]
      (is (= [3 :BB] ((juxt :pot :active-seat) state)))
      (is (= {:SB 1 :BB 1} (:bets state)))
      (is (= {:SB 79 :BB 78} (:stacks state)))))
  (testing "A later street already includes antes in its collected pot and starting stacks"
    (doseq [pot [0 7.5]
            big-blind? [true false]
            amount [1 js/NaN]]
      (is (= (table/derive-table-state heads-up 40 "B2-C" pot)
             (table/derive-table-state heads-up 40 "B2-C" pot {:ante amount :big-blind-ante? big-blind?}))))))

(deftest short-stacked-ante-payments
  (testing "An individual ante cannot take more than the starting stack"
    (let [state (table/derive-table-state six 0.25 "" nil {:ante 1})]
      (is (= [1.5 nil] ((juxt :pot :active-seat) state)))
      (is (every? zero? (vals (:bets state))))
      (is (every? zero? (vals (:stacks state))))))
  (testing "Individual antes are collected before short blinds"
    (let [state (table/derive-table-state heads-up 0.75 "" nil {:ante 0.5})]
      (is (= {:SB 0.25 :BB 0.25} (:bets state)))
      (is (= {:SB 0 :BB 0} (:stacks state)))
      (is (= [1.5 nil] ((juxt :pot :active-seat) state)))))
  (testing "A short big blind posts the live blind first and the small blind can still complete"
    (let [ante {:ante 1 :big-blind-ante? true}
          start (table/derive-table-state heads-up 1.25 "" nil ante)
          called (table/derive-table-state heads-up 1.25 "C" nil ante)]
      (is (= [0.25 0.25] (mapv :collected-pot [start called])))
      (is (= [1.75 :SB] ((juxt :pot :active-seat) start)))
      (is (= {:SB 0.5 :BB 1} (:bets start)))
      (is (= [2.25 nil] ((juxt :pot :active-seat) called)))
      (is (= {:SB 0.25 :BB 0} (:stacks called)))
      (is (nil? (:error called)))))
  (testing "The big blind can call all-in for less when the other players risk their full stacks"
    (let [state (table/derive-table-state (:3 table/seatnames) 5 "AI-C-C" nil
                                          {:ante 1 :big-blind-ante? true})]
      (is (nil? (:error state)))
      (is (= [15 nil] ((juxt :pot :active-seat) state)))
      (is (= {:BTN 5 :SB 5 :BB 4} (:bets state)))
      (is (= {:BTN 0 :SB 0 :BB 0} (:stacks state)))))
  (testing "The big blind's all-in risks only its stack after paying the ante"
    (let [ante {:ante 1 :big-blind-ante? true}
          state (table/derive-table-state heads-up 5 "C-AI-C" nil ante)
          oversize (table/derive-table-state heads-up 5 "C-R5" nil ante)]
      (is (nil? (:error state)))
      (is (= [9 nil] ((juxt :pot :active-seat) state)))
      (is (= {:SB 1 :BB 0} (:stacks state)))
      (is (string? (:error oversize)))
      (is (= (table/derive-table-state heads-up 5 "C" nil ante) (dissoc oversize :error)))))
  (testing "A heads-up short call returns the unmatched part of the shove"
    (let [state (table/derive-table-state heads-up 3 "AI-C" nil {:ante 1 :big-blind-ante? true})]
      (is (nil? (:error state)))
      (is (= [5 nil] ((juxt :pot :active-seat) state)))
      (is (= {:SB 2 :BB 2} (:bets state)))
      (is (= {:SB 1 :BB 0} (:stacks state))))))

(deftest big-blind-all-in-raising-rights
  (let [play (fn [ante actions]
               (table/derive-table-state (:3 table/seatnames) 3 actions nil
                                         {:ante ante :big-blind-ante? true}))]
    (testing "A short all-in leaves previous bettors a call or fold"
      (doseq [actions ["R2-C-AI-R3" "R2-C-AI-AI" "R2-C-AI-C-AI"]]
        (is (string? (:error (play 0.5 actions)))))
      (let [called (play 0.5 "R2-C-AI-C-C")]
        (is (nil? (:error called)))
        (is (= [8 nil] ((juxt :pot :active-seat) called)))))
    (testing "A full all-in raise reopens betting to earlier callers"
      (let [raised (play 1 "C-C-AI-R3-C")]
        (is (nil? (:error raised)))
        (is (= [9 nil] ((juxt :pot :active-seat) raised)))))))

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
    (is (= [7.5 17.5] ((juxt :collected-pot :pot) result)))
    (is (= {:SB 35 :BB 35} (:stacks result)))))

(deftest replay-across-streets
  (let [seats (:3 table/seatnames)
        preflop (assoc (table/derive-table-state seats 100 "R3-F-C" nil {:ante 1 :big-blind-ante? true})
                       :seats seats)
        flop (table/next-street preflop "X-B2-C")
        turn (table/next-street flop "B1-C")
        river (table/next-street turn "X-B4")]
    (is (= [7.5 11.5 13.5 17.5] (mapv :pot [preflop flop turn river])))
    (is (= [1 7.5 11.5 13.5] (mapv :collected-pot [preflop flop turn river])))
    (is (= [{:seat :BB :action :check :bet 0}
            {:seat :BTN :action :bet :bet 2}
            {:seat :BB :action :call :bet 2}]
           (:history flop)))
    (is (= [seats :BTN :BB #{:SB}] ((juxt :seats :button-seat :active-seat :folds) river)))
    (is (= {:SB 99.5 :BB 93 :BTN 90} (:stacks river)))
    (is (= {:SB 0 :BB 0 :BTN 4} (:bets river)))
    (is (nil? (:error river)))))

(deftest advancing-after-all-ins
  (testing "A short all-in skips the next round of betting while two opponents can still act"
    (let [seats (:3 table/seatnames)
          preflop (assoc (table/derive-table-state seats 4 "R3-C-C" nil {:ante 1 :big-blind-ante? true})
                         :seats seats)
          flop (table/next-street preflop "X-B1-C")]
      (is (= [:SB :BTN :SB] (mapv :seat (:history flop))))
      (is (= 12 (:pot flop)))
      (is (every? zero? (vals (:stacks flop))))))
  (testing "An all-in runout preserves unmatched chips and needs no checks"
    (let [preflop (assoc (table/derive-table-state heads-up 3 "AI-C" nil {:ante 1 :big-blind-ante? true})
                         :seats heads-up)
          flop (table/next-street preflop "")
          river (-> flop (table/next-street "") (table/next-street ""))]
      (is (= [5 nil [] nil] ((juxt :pot :active-seat :history :error) river)))
      (is (= [1 5 5] (mapv :collected-pot [preflop flop river])))
      (is (= {:BB 0 :SB 1} (:stacks river)))
      (is (= {:BB 0 :SB 0} (:bets river)))
      (is (string? (:error (table/next-street flop "X")))))))

(deftest invalid-street-transitions
  (let [play #(assoc (table/derive-table-state heads-up 80 %) :seats heads-up)]
    (doseq [state [(play "R3") (play "R3-F")]]
      (let [result (table/next-street state "X")]
        (is (string? (:error result)))
        (is (= state (dissoc result :error)))))
    (let [preflop (play "R3-C")
          valid (table/next-street preflop "B2")
          invalid (table/next-street preflop "B2-X")]
      (is (= :SB (:active-seat valid)))
      (is (string? (:error invalid)))
      (is (= valid (dissoc invalid :error)))
      (is (= invalid (table/next-street invalid "C"))))))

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
                             [heads-up {:SB 10} nil] [heads-up {:SB 0 :BB 10} nil]
                             [heads-up {:SB 10 :BB js/Infinity} nil]
                             [six nil nil] [six 80 ""] [six 80 -1] [six 80 js/Infinity]]]
    (let [result (table/derive-table-state seats depth "" pot)]
      (is (string? (:error result)))
      (is (zero? (:collected-pot result)))
      (is (nil? (:active-seat result)))
      (is (= [] (:history result)))
      (is (= {} (:stacks result)))))
  (doseq [amount [-1 js/NaN js/Infinity]]
    (let [result (table/derive-table-state six 80 "" nil {:ante amount})]
      (is (string? (:error result)))
      (is (nil? (:active-seat result))))))

(deftest chip-layers-keep-their-order-and-denominations
  (is (= [[:Blue 0] [:Red 1] [:Green 2] [:Black 3]] (table/stack-chips 131)))
  (is (= (map #(vector :Black %) (range 21)) (table/stack-chips 2100)))
  (is (= 256 (count (table/stack-chips 1e20)))))
