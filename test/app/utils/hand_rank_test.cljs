(ns app.utils.hand-rank-test
  (:require [cljs.test :refer-macros [deftest is]]
            [app.utils.hand :as hand]
            [poker-hand-evaluator.core :as evaluator]))

(deftest best-five-match-reference-evaluator
  (doseq [[cards board]
          [[["Ah" "Ks"] ["As" "Kd" "2h"]]
           [["Ad" "5s"] ["Jc" "4h" "Ks" "7c"]]
           [["Ah" "2h"] ["3c" "4s" "5d" "Ac" "9h"]]
           [["Qs" "Qh"] ["As" "Ac" "Qc" "Ad" "2s"]]
           [["Ac" "Kd"] ["2c" "2h" "2d" "2s" "8s"]]
           [["9c" "7c"] ["Ac" "Tc" "8c" "6c" "4c"]]
           [["Kd" "As"] ["Td" "7d" "4d" "2d" "Ad"]]
           [["9h" "8s"] ["As" "Ks" "Qs" "Js" "Ts"]]]]
    (is (= (apply evaluator/evaluate (concat cards board))
           (hand/best-hand cards board))
        (pr-str cards board))))
