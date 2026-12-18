(ns app.utils.resolution-test
  (:require [cljs.test :refer-macros [deftest is testing]]
            [app.utils.postflop :as postflop]))

(defn- replay [query]
  (postflop/table-state (postflop/from-params (js/URLSearchParams. query))))

(deftest uncontested-pot
  (let [table (replay "tablesize=3&depth=20&preflop_actions=R4-F-F")]
    (is (= {:type :uncontested :pot 2.5 :awards {:BTN 2.5}} (:result table)))
    (is (= {:BTN 21.5 :SB 19.5 :BB 19} (:stacks table)))
    (is (every? zero? (vals (:bets table))))
    (is (zero? (:pot table)))))

(deftest incomplete-and-invalid-hands
  (doseq [query ["preflop_actions=R3-C"
                 "depth=3&preflop_actions=AI-C&board=Ks7s2d3s"
                 "board=Ks7s2d3sKd&river_actions=X"
                 "preflop_actions=R3-F&board=Ks7s2d"]]
    (is (nil? (:result (replay (str "tablesize=2&" query)))) query)))

(def river
  "tablesize=2&depth=20&pot=7&board=Ks7s2d3sKd&river_actions=B2-C&SB_cards=KhAd")

(deftest showdown
  (let [table (replay (str river "&BB_cards=QcTd"))]
    (is (= {:type :showdown :pot 11 :awards {:SB 11}} (:result table)))
    (is (= {:SB 29 :BB 18} (:stacks table))))
  (testing "An unknown or hidden live hand leaves the pot in the middle"
    (doseq [query [river (str river "&BB_cards=QcTd&BB_hidden=1")]]
      (let [table (replay query)]
        (is (= {:type :showdown :pot 11 :awards nil} (:result table)))
        (is (= 11 (:collected-pot table))))))
  (testing "A recorded payout can resolve a mucked hand"
    (let [table (replay (str river "&SB_won=10.5"))]
      (is (= {:type :showdown :pot 11 :awards {:SB 10.5} :rake 0.5} (:result table)))
      (is (= {:SB 28.5 :BB 18} (:stacks table)))))
  (testing "A payout larger than the pot cannot create chips"
    (is (nil? (get-in (replay (str river "&SB_won=12")) [:result :awards])))))

(deftest split-pot
  (let [table (replay "tablesize=2&pot=7&board=AsKsQsJsTs&river_actions=X-X&SB_cards=7c6c&BB_cards=AhAd")]
    (is (= {:SB 3.5 :BB 3.5} (get-in table [:result :awards])))))

(deftest all-in-from-the-blinds
  (let [table (replay "tablesize=2&SB=0.5&BB=1&board=Ks7s2d3sKd&SB_cards=KhAd&BB_cards=QcTd")]
    (is (= {:SB 1} (get-in table [:result :awards])))
    (is (= {:SB 1 :BB 0.5} (:stacks table)))))

(deftest side-pots
  (testing "Folded chips count in both pots and a short stack wins only the main pot"
    (let [table (replay (str "tablesize=4&depth=10&BTN=3&preflop_actions=R5-C-C-C&flop_actions=AI-C-F"
                             "&board=Ks7s2d3sKd&SB_cards=QhAd&BB_cards=QcTd&BTN_cards=KhTh"))]
      (is (= {:BTN 12 :SB 16} (get-in table [:result :awards])))
      (is (= {:CO 5 :BTN 12 :SB 16 :BB 0} (:stacks table)))))
  (testing "The big blind ante belongs to the main pot"
    (let [table (replay (str "tablesize=2&depth=3&ante=1&bba=1&preflop_actions=AI-C"
                             "&board=Ks7s2d3sKd&SB_cards=KhAd&BB_cards=QcTd"))]
      (is (= {:SB 5} (get-in table [:result :awards])))
      (is (= {:SB 6 :BB 0} (:stacks table))))))
