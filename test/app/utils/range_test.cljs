(ns app.utils.range-test
  (:require [cljs.test :refer-macros [deftest is testing]]
            [app.utils.strategy :as strategy]))

(deftest imported-combos-round-after-summing
  (let [imported (strategy/convert-ranges {:suited? true :raise "AcAd 1, AsAh 1"})]
    (is (= 33.33 (get-in imported [:AA :raise])))))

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
