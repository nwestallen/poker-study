(ns app.utils.scenario-test
  (:require [cljs.test :refer-macros [deftest is]]
            [app.utils.scenario :as scenario]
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

(deftest edit-a-scenario
  (doseq [[encoded expected] [[nil strategy/all-fold] ["" strategy/blank-strat]]]
    (let [spot {:table-size "" :stack-size "" :title "LJ & CO" :actions "F-R3-C"}
          params (scenario/to-params spot encoded)
          restored (scenario/from-params params)]
      (is (= encoded (.get params "strategy")))
      (is (= expected (:strategy restored)))
      (is (= spot (select-keys restored (keys spot)))))))

(deftest sharing-ante-settings
  (let [legacy (scenario/from-params (js/URLSearchParams.))
        encoded (scenario/to-params legacy "")]
    (is (= ["" false] ((juxt :ante :big-blind-ante?) legacy)))
    (is (nil? (.get encoded "ante")))
    (is (nil? (.get encoded "bba"))))
  (doseq [[amount big-blind? pot bb-stack] [["0.125" false 2.25 18.875] ["1" true 2.5 18]]]
    (let [settings {:ante amount :big-blind-ante? big-blind?}
          params (scenario/to-params (assoc settings :table-size "6" :stack-size "20") "")
          shared (scenario/from-params params)
          table (scenario/table-state shared)]
      (is (= amount (.get params "ante")))
      (is (= (when big-blind? "1") (.get params "bba")))
      (is (= settings (select-keys shared [:ante :big-blind-ante?])))
      (is (= pot (:pot table)))
      (is (= bb-stack (get-in table [:stacks :BB]))))))
