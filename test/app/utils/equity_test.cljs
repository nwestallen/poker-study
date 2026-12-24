(ns app.utils.equity-test
  (:require [cljs.test :refer-macros [deftest is]]
            [app.utils.equity :as equity]))

(defn- close? [a b]
  (< (abs (- a b)) 1e-8))

(defn- seeded-random []
  (let [seed (volatile! 42)]
    (fn [] (/ (vswap! seed #(mod (* 16807 %) 2147483647)) 2147483647))))

(defn- calculate [players board]
  (let [advance! (equity/calculation players board)]
    (loop [] (or (advance!) (recur)))))

(deftest pocket-aces-against-kings
  (let [hands [["As" "Ah"] ["Kc" "Kd"]]
        {:keys [trials players]} (equity/exact hands [])
        aces (first players)]
    (is (= {:method :exact :trials trials :players players} (calculate hands [])))
    (is (= 1712304 trials))
    (is (close? (:win-pct aces) (/ (* 100 1388072) trials)))
    (is (close? (:tie-pct aces) (/ (* 100 6538) trials)))
    (is (close? (:equity-pct aces) (/ (* 100 1391341) trials)))
    (let [estimate (equity/estimate hands [] {:samples 10000 :random (seeded-random)})]
      (is (= 10000 (:trials estimate)))
      (is (< (abs (- (:equity-pct aces) (get-in estimate [:players 0 :equity-pct]))) 1.5)))))

(deftest automatic-equity
  (let [hands [["Ac" "Ad"] {:KK 100 :QJs 50} :random]
        board ["Ah" "As" "7h" "8c" "2s"]]
    (is (= (equity/exact hands board) (calculate hands board)))
    (is (= :monte-carlo (:method (calculate hands []))))
    (is (= :monte-carlo (:method (calculate [:random :random] ["Ac" "Ad" "7h"]))))))

(deftest shared-pots-and-dead-cards
  (let [{:keys [trials players]}
        (equity/exact [["3d" "7d"] ["2h" "9h"] ["2c" "9c"]]
                      ["5d" "5h" "5c"] {:dead-cards ["3s" "3c"]})]
    (is (= 820 trials))
    (doseq [[player wins ties shares] (map vector players [183 28 28] [201 581 581] [250 285 285])]
      (is (close? (:win-pct player) (/ (* 100 wins) trials)))
      (is (close? (:tie-pct player) (/ (* 100 ties) trials)))
      (is (close? (:equity-pct player) (/ (* 100 shares) trials))))))

(deftest weighted-overlapping-ranges
  (let [hands [{["As" "Ad"] {:raise 60 :call 40} ["Qs" "Qd"] {:fold 50}}
               {["As" "Ks"] 100 ["Jc" "Jd"] 50 ["7s" "7d"] 100}]
        board ["Kc" "7s" "4d" "9h" "2c"]
        {:keys [players trials]} (equity/exact hands board)]
    (is (= 3 trials))
    (is (= [60 40] (mapv :equity-pct players)))
    (let [estimate (equity/estimate hands board {:samples 10000 :random (seeded-random)})]
      (is (< 58 (get-in estimate [:players 0 :equity-pct]) 62)))))

(deftest ranges-on-a-shared-board
  (let [{:keys [trials players]} (equity/exact [:random :random] ["As" "Ks" "Qs" "Js" "Ts"])]
    (is (= (* 1081 990) trials))
    (is (= (repeat 2 {:win-pct 0 :tie-pct 100 :equity-pct 50}) players))))

(deftest river-outs-against-a-range
  (let [{:keys [trials players]} (equity/exact [[:AA] ["KK"]] ["2s" "4h" "7d" "9c"])]
    (is (= (* 36 44) trials))
    (is (close? (/ 200 44) (:equity-pct (second players))))))

(deftest sampling-from-the-remaining-deck
  (let [hands [:random ["Ah" "Ad"] :random]
        board ["As" "Ac" "2s" "7h"]
        {:keys [players]} (equity/estimate hands board {:samples 100 :random (seeded-random)})]
    (is (= [0 100 0] (mapv :win-pct players)))))

(deftest impossible-deals
  (doseq [[players board] [[[["Ah" "Ah"] :KK] []]
                           [[["Ah" "Kd"] ["Ah" "Kh"]] []]
                           [[:AA :KK] ["Ah" "Ah" "2c"]]
                           [[:AA :KK] ["Ah" "2x" "3h"]]
                           [[:AA :KK] ["Ah" "2h"]]
                           [[:AA :AA] ["As" "2s" "7c"]]]]
    (is (thrown? js/Error (equity/exact players board))))
  (is (thrown? js/Error (equity/estimate [:AA :KK] [] {:samples 0})))
  (is (thrown? js/Error (equity/estimate [:random :random] [] {:random (constantly 1)}))))
