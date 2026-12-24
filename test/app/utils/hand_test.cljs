(ns app.utils.hand-test
  (:require [cljs.test :refer-macros [deftest is testing]]
            [app.utils.hand :as hand]))

(deftest made-hands
  (let [flop ["Kh" "8s" "4c"]]
    (doseq [[cards expected] {["As" "Ad"] :overpair
                              ["Kd" "Jh"] :top-pair
                              ["Th" "Ts"] :weak-pair
                              ["Ad" "8h"] :weak-pair
                              ["2s" "2c"] :weak-pair
                              ["8c" "8d"] :three-of-a-kind
                              ["As" "Qs"] :ace-high}]
      (is (= expected (:made-hand (hand/classify cards flop))) (pr-str cards))))
  (let [flop ["Ks" "Kd" "4c"]]
    (is (= :three-of-a-kind (:made-hand (hand/classify ["Kh" "Qc"] flop))))
    (is (= :weak-pair (:made-hand (hand/classify ["Ah" "Qc"] flop))))
    (is (= :full-house (:made-hand (hand/classify ["4h" "4d"] flop))))))

(deftest straight-draws
  (testing "An ace can complete either end of the rank order but cannot wrap around"
    (is (= #{:gutshot} (:draws (hand/classify ["As" "2h"] ["3d" "4c" "Ks"]))))
    (is (= #{:open-ended} (:draws (hand/classify ["2s" "3h"] ["4d" "5c" "Ks"]))))
    (is (= #{:gutshot} (:draws (hand/classify ["Ad" "Qd"] ["Js" "Kc" "2h"])))))
  (let [{:keys [draw-category draws]} (hand/classify ["5s" "Js"] ["7c" "8h" "9d"])]
    (is (= :open-ended draw-category))
    (is (= #{:double-gutshot} draws)))
  (testing "A higher straight on one end still leaves both ends open"
    (is (= #{:open-ended} (:draws (hand/classify ["2s" "3d"] ["4h" "5s" "7c"])))))
  (testing "A made straight and a straight draw entirely on the board are excluded"
    (is (empty? (:draws (hand/classify ["Ts" "Js"] ["7c" "8h" "9d"]))))
    (is (empty? (:draws (hand/classify ["2s" "3s"] ["6c" "7h" "8d" "9s"]))))))

(deftest flush-draws
  (let [cards ["Ah" "Ks"]
        flop ["2h" "7h" "9d"]]
    (is (= #{:backdoor-flush-draw-1} (:draws (hand/classify cards flop))))
    (is (= #{:flush-draw :nut-flush-draw} (:draws (hand/classify cards (conj flop "4h")))))
    (is (empty? (:draws (hand/classify cards (conj flop "4c")))))
    (is (= :no-draw (:draw-category (hand/classify cards (conj flop "4h" "3c")))))))

(deftest monotone-flop-draws
  (let [flop ["7h" "8h" "9h"]]
    (testing "A board-only backdoor flush does not use a hole card"
      (is (empty? (:draws (hand/classify ["As" "Kd"] flop)))))
    (testing "A made flush takes precedence over a straight draw"
      (is (= {:made-hand :flush :draw-category :no-draw :draws #{}}
             (hand/classify ["Ah" "Th"] flop))))
    (testing "One heart can still give a combo draw"
      (is (= :combo-draw (:draw-category (hand/classify ["Ah" "Td"] flop)))))))

(deftest nut-flush-draws
  (testing "Only higher cards in the same suit on the board move the nut draw down"
    (is (= :nut-flush-draw (:draw-category (hand/classify ["Kh" "8h"] ["Ah" "6h" "2c"]))))
    (is (= :flush-draw (:draw-category (hand/classify ["Kh" "8h"] ["As" "6h" "2h"]))))
    (is (= :nut-flush-draw (:draw-category (hand/classify ["Qh" "8s"] ["Ah" "Kh" "7h" "2c"])))))
  (testing "A nut flush draw with a gutshot is a combo draw"
    (let [{:keys [draw-category draws]} (hand/classify ["Ah" "5h"] ["2h" "3h" "Kc"])]
      (is (= :combo-draw draw-category))
      (is (= #{:gutshot :flush-draw :nut-flush-draw} draws)))))
