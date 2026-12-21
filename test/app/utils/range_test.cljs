(ns app.utils.range-test
  (:require [cljs.test :refer-macros [deftest is testing]]
            [app.utils.range :as ranges]
            [app.utils.strategy :as strategy]))

(deftest standalone-range
  (is (= {:AA 100 :KK 100 :AKs 100} (ranges/from-hands ["KK+" "AKs" "AA"])))
  (is (= 5 (count (ranges/combos [:AKs ["Kh" "Ah"] ["Ah" "Kd"] ["Kd" "Ah"]]))))
  (let [all (keys strategy/all-fold)
        pairs (map (comp set :cards) (ranges/combos all))]
    (is (= 1326 (count pairs) (count (set pairs))))
    (is (= 1176 (count (ranges/combos all ["Ah" "Kd" "7c"])))))
  (let [rows (ranges/combos [:AA :AKs :AKo] ["As" "Kh"])]
    (is (= {:AA 3 :AKs 2 :AKo 7} (frequencies (map :hand rows))))
    (is (= #{["Ac" "Kc"] ["Ad" "Kd"]} (set (map :cards (filter #(= :AKs (:hand %)) rows)))))))

(deftest cutoff-open-on-ace-high-flop
  (let [opening (strategy/strat-ranges (get-in strategy/six-strat [:RFI :CO :OPEN]))
        raises (ranges/from-action opening :raise)
        rows (ranges/analyze raises ["Ah" "Kd" "7c"])
        {:keys [combos made-hands draws]} (ranges/summary rows)]
    (is (= 303 (count rows)))
    (is (= 289.5 combos))
    (is (= {:three-of-a-kind 9 :two-pair 13 :top-pair 70.5 :weak-pair 117 :no-made-hand 80}
           (update-vals made-hands :combos)))
    (is (= {:gutshot 48 :backdoor-flush-draw-2 71 :no-draw 170.5}
           (update-vals draws :combos)))
    (is (= 3 (get-in (ranges/breakdown :hand rows) [:22 :combos])))))

(deftest two-tone-flop-range-summary
  (let [hands ["44+" "A2s+" "K6s+" "Q8s+" "J8s+" "T8s+" "98s" "87s"
               "76s" "65s" "54s" "A9o+" "KTo+" "QTo+" "JTo"]
        rows (ranges/analyze hands ["9h" "8h" "2c"])
        {:keys [combos made-hands draws]} (ranges/summary rows)]
    (is (= 308 combos))
    (is (= {:three-of-a-kind 6 :two-pair 3 :overpair 30 :top-pair 24 :weak-pair 45
            :ace-high 84 :king-high 56 :no-made-hand 60}
           (update-vals made-hands :combos)))
    (is (= {:combo-draw 5 :nut-flush-draw 10 :flush-draw 6 :open-ended 18 :gutshot 33
            :backdoor-flush-draw-2 27 :backdoor-flush-draw-1 72 :no-draw 137}
           (update-vals draws :combos)))
    (is (= {:flush-draw 21 :nut-flush-draw 10 :open-ended 20 :gutshot 36
            :backdoor-flush-draw-2 32 :backdoor-flush-draw-1 90}
           (update-vals (ranges/breakdown :draws rows) :combos)))))

(deftest pocket-pairs-on-a-paired-flop
  (let [rows (ranges/analyze [:KK :88 :QQ :A8s] ["Kh" "8c" "8s"])]
    (is (= {:KK :full-house :88 :quads :QQ :two-pair :A8s :three-of-a-kind}
           (into {} (map (juxt :hand :made-hand)) rows)))
    (is (= {:full-house 3 :quads 1 :two-pair 6 :three-of-a-kind 2}
           (update-vals (:made-hands (ranges/summary rows)) :combos)))))

(deftest draw-categories-partition-the-range
  (let [hands [["Jh" "Th"] ["Ah" "5h"] ["Kh" "5h"] ["Jc" "Tc"]
               ["Qs" "Td"] ["Kc" "5c"] ["Kh" "5s"] ["Ks" "5s"]]
        categories [:combo-draw :nut-flush-draw :flush-draw :open-ended
                    :gutshot :backdoor-flush-draw-2 :backdoor-flush-draw-1 :no-draw]
        rows (ranges/analyze hands ["9h" "8h" "2c"])]
    (is (= (zipmap hands categories) (into {} (map (juxt :cards :draw-category)) rows)))
    (is (= (zipmap categories (repeat {:combos 1 :pct 12.5})) (:draws (ranges/summary rows))))))

(deftest overlapping-draw-tags
  (let [rows (ranges/analyze {:JTs 50} ["9h" "8h" "2c"])
        {:keys [combos made-hands draws] :as summary} (ranges/summary rows)]
    (is (= 2 combos))
    (is (not (contains? summary :mix)))
    (is (= {:no-made-hand {:combos 2 :pct 100}} made-hands))
    (is (= {:combo-draw {:combos 0.5 :pct 25}
            :open-ended {:combos 1.5 :pct 75}}
           draws))
    (is (= {:open-ended {:combos 2 :pct 100}
            :flush-draw {:combos 0.5 :pct 25}
            :backdoor-flush-draw-2 {:combos 0.5 :pct 25}}
           (ranges/breakdown :draws rows)))))

(deftest suit-specific-draw-mixes
  (let [strat (strategy/parse-strategy {:suited? true :raise "JhTh 0.3"
                                        :call "ThJh 0.2, JsTs 1" :fold "9h9c 1"})
        rows (ranges/analyze strat ["9h" "8h" "2c"])
        {:keys [combos mix draws]} (ranges/summary rows)]
    (is (= {["Jh" "Th"] 0.5 ["Js" "Ts"] 1} (into {} (map (juxt :cards :weight)) rows)))
    (is (= 1.5 combos))
    (is (= {:raise 20 :call 80} mix))
    (is (= {:call 100} (get-in draws [:open-ended :mix])))
    (is (= {:raise 60 :call 40} (get-in draws [:combo-draw :mix])))
    (is (= 33.33 (strategy/round-two (get-in draws [:combo-draw :pct]))))
    (is (= {:combos 1.5 :pct 100 :mix mix} (:open-ended (ranges/breakdown :draws rows))))
    (is (= {["Jh" "Th"] 20 ["Js" "Ts"] 100} (ranges/from-action strat :call)))))

(deftest board-adjusted-strategy-includes-folds-and-skips-unassigned-hands
  (let [strat {:AA {:raise 50 :call 50} :AKs {:fold 100} :KK {}}
        rows (ranges/analyze strat ["Ah" "Kd" "7c"])
        {:keys [mix made-hands]} (ranges/summary rows)]
    (is (= {:raise 30 :call 30 :fold 40} mix))
    (is (= {:three-of-a-kind {:combos 3 :pct 60 :mix {:raise 50 :call 50}}
            :two-pair {:combos 2 :pct 40 :mix {:fold 100}}}
           made-hands))
    (is (= {:AA 50} (ranges/from-action strat :raise)))))

(deftest filtering-analyzed-rows-by-action
  (let [strategy {:JTs {:raise 25 :call 25} :A9s {:raise 100} :AKs {:call 100}}
        rows (ranges/analyze strategy ["9h" "8h" "2c"])
        {:keys [combos made-hands draws]} (ranges/summary (ranges/action-rows rows :raise))]
    (is (= 4 combos))
    (is (= {:top-pair {:combos 3 :pct 75 :mix {:raise 100}}
            :no-made-hand {:combos 1 :pct 25 :mix {:raise 100}}}
           made-hands))
    (is (= {:combos 0.25 :pct 6.25 :mix {:raise 100}} (:combo-draw draws)))
    (is (empty? (ranges/action-rows rows :fold)))))

(deftest blocked-and-invalid-cards
  (is (= {:combos 0 :made-hands {} :draws {}}
         (ranges/summary (ranges/analyze [:AA] ["Ac" "Ad" "As"]))))
  (is (thrown? js/Error (ranges/analyze [:AA] ["Ac" "Kd" "Ac"]))))

(deftest imports-preserve-combinations-until-grid-conversion
  (let [input {:suited? true :raise "AcAd 1, AsAh 1" :call "KhAh 0.2, AhKh 0.3"}
        exact (strategy/parse-strategy input)
        grid (strategy/convert-ranges input)]
    (is (= {["Ah" "Kh"] 50} (strategy/parse-range (:call input) true)))
    (is (= {:allin 0 :raise 2 :call 0.5 :fold 0} (strategy/action-summary exact)))
    (is (= 33.33 (get-in grid [:AA :raise])))
    (is (= 12.5 (get-in grid [:AKs :call])))
    (is (empty? (ranges/analyze (ranges/from-action exact :call) ["Ah" "8d" "2c"])))))

(deftest abstract-solver-ranges
  (let [input {:raise "QQ, AKs:0.25" :call "AKs:0.25"}
        grid (strategy/convert-ranges input)]
    (is (= {:QQ 100 :AKs 25} (strategy/parse-range (:raise input) false)))
    (is (= (assoc strategy/blank-strat :QQ {:raise 100} :AKs {:raise 25 :call 25}) grid))
    (is (= (keys strategy/blank-strat) (keys grid)))))

(deftest brush-height
  (let [mix {:raise 17 :fold 83}]
    (is (= mix (strategy/brush-mix {:mix mix :height 100})))
    (is (= {:raise 0 :fold 0} (strategy/brush-mix {:mix mix :height 0})))
    (is (= {:raise 5.61 :fold 27.39} (strategy/brush-mix {:mix mix :height 33})))))

(deftest adjust-mix
  (let [mix {:allin 25 :raise 25 :call 25 :fold 25}]
    (is (= [25 50 75] (strategy/mix-boundaries mix)))
    (is (= [0 75 75] (strategy/mix-boundaries {:raise 75 :fold 25})))
    (is (= {:allin 25 :raise 35 :call 15 :fold 25} (strategy/move-boundary mix 1 60)))
    (is (= {:allin 80 :raise 0 :call 0 :fold 20} (strategy/move-boundary mix 0 80)))
    (is (= {:allin 0 :raise 0 :call 0 :fold 100} (strategy/move-boundary mix 2 0)))
    (is (= {:allin 100 :raise 0 :call 0 :fold 0} (strategy/move-boundary mix 0 100)))
    (is (= {:allin 20 :raise 80 :call 0 :fold 0}
           (strategy/move-boundary (assoc mix :raise 100) 0 20)))))

(deftest reset-partial-guess
  (let [answer (assoc strategy/blank-strat :AA {:raise 10 :call 23.33} :QQ {:call 0})
        guess (strategy/keep-heights answer)]
    (is (= {:fold 33.33} (:AA guess)))
    (is (= {} (:QQ guess)))
    (is (= {} (:AKs guess)))))

(deftest paint-partial-guess
  (let [answer (assoc strategy/blank-strat :AA {:raise 0.01} :KK {:call 50})
        clear (strategy/keep-heights answer)
        brush {:allin 25 :raise 25 :call 25 :fold 25}
        paint-aa #(strategy/paint-quiz-hand % answer :AA brush)
        painted (paint-aa clear)]
    (testing "painting repeatedly uses the reference reach, even below a brush's rounding precision"
      (is (= {:allin 0.0025 :raise 0.0025 :call 0.0025 :fold 0.0025} (:AA painted)))
      (is (= painted (paint-aa (assoc painted :AA {:raise 100})))))
    (testing "successive hand edits preserve earlier edits and the relative brush proportions"
      (let [next-guess (strategy/paint-quiz-hand painted answer :KK {:raise 3 :fold 1})]
        (is (= {:raise 37.5 :fold 12.5} (:KK next-guess)))
        (is (= (:AA painted) (:AA next-guess)))))
    (testing "an omitted hand and brushes with no usable mix leave a guess unchanged"
      (is (= painted (strategy/paint-quiz-hand painted answer :AKs brush)))
      (doseq [invalid [{:call 0} {:raise 100 :fold -1} {:raise js/NaN}]]
        (is (= painted (strategy/paint-quiz-hand painted answer :AA invalid)) (pr-str invalid))))))

(deftest score-only-the-range-that-reached-the-spot
  (let [answer (strategy/decode-strategy "0,10000,0,0:AA")
        cleared (strategy/keep-heights answer)]
    (is (= "0.0" (strategy/strat-accuracy cleared answer)))
    (is (= "100.0" (strategy/strat-accuracy
                     (strategy/paint-quiz-hand cleared answer :AA {:raise 100}) answer)))
    (is (nil? (strategy/strat-accuracy strategy/blank-strat strategy/blank-strat)))
    (is (every? zero? (vals (strategy/percent-summary strategy/blank-strat))))))
