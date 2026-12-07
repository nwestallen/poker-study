(ns app.scenario-test
  (:require [cljs.test :refer-macros [deftest is]]
            [app.scenario :as scenario]
            [app.utils.strategy :as strategy]))

(deftest share-a-continuing-range
  (let [params (js/URLSearchParams. "strategy=2500,0,0:AA&preflop_actions=X&pot=12.5&title=Turn+%26+river")
        spot (scenario/from-params params)
        shared (scenario/from-params (scenario/to-params spot (strategy/encode-strategy (:strategy spot))))]
    (is (= {:raise 25 :call 0 :fold 0} (get-in spot [:strategy :AA])))
    (is (= 25 (get-in shared [:strategy :AA :raise])))
    (is (= {} (get-in shared [:strategy :AKs])))
    (is (= (dissoc spot :strategy) (dissoc shared :strategy)))
    (is (= ["X" "Turn & river" 12.5]
           [(:actions shared) (:title shared) (scenario/starting-pot (:collected-pot shared))]))))

(deftest starting-positions
  (is (= strategy/all-fold (:strategy (scenario/from-params (js/URLSearchParams.)))))
  (is (= strategy/blank-strat (:strategy (scenario/from-params (js/URLSearchParams. "strategy=")))))
  (is (nil? (scenario/starting-pot "")))
  (is (= 0 (scenario/starting-pot "0"))))
