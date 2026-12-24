(ns app.utils.scenario-test
  (:require [cljs.test :refer-macros [deftest is]]
            [app.utils.postflop :as postflop]
            [app.utils.scenario :as scenario]
            [app.utils.strategy :as strategy]))

(deftest share-a-continuing-range
  (let [params (js/URLSearchParams. "strategy=2500,0,0:AA&actions=X&pot=12.5&title=Turn+%26+river")
        spot (postflop/from-params params)
        shared (postflop/from-params (postflop/to-params spot (strategy/encode-strategy (:strategy spot))))]
    (is (= {:raise 25 :call 0 :fold 0} (get-in spot [:strategy :AA])))
    (is (= 25 (get-in shared [:strategy :AA :raise])))
    (is (= {} (get-in shared [:strategy :AKs])))
    (is (= [{:flop ["X"]} "Turn & river" 12.5]
           [(:actions shared) (:title shared) (:collected-pot shared)]))))

(deftest defaults-and-cleared-fields
  (let [defaults (scenario/from-params (js/URLSearchParams.))
        cleared (assoc defaults :table-size "" :stack-size nil :strategy strategy/blank-strat)
        params (scenario/to-params cleared "")]
    (is (= ["9" 150 nil] ((juxt :table-size :stack-size :collected-pot) defaults)))
    (is (= strategy/all-fold (:strategy defaults)))
    (is (= cleared (scenario/from-params params)))
    (is (not-any? #(.has params %) ["ante" "bba"]))))

(deftest share-individual-stacks
  (let [spot (postflop/from-params (js/URLSearchParams. "tablesize=6&depth=80"))
        edited (assoc spot :stack-overrides {:BTN 14.5 :SB 80 :BB 51.25})
        params (scenario/to-params edited nil)
        shared (postflop/from-params params)]
    (is (not (.has params "SB")))
    (is (= {:BTN 14.5 :BB 51.25} (:stack-overrides shared)))
    (is (= {:LJ 80 :HJ 80 :CO 80 :BTN 14.5 :SB 79.5 :BB 50.25}
           (:stacks (postflop/table-state shared))))
    (is (= spot (postflop/from-params (scenario/to-params (assoc shared :stack-overrides {:BTN 80 :BB 80}) nil))))))

(deftest resize-with-individual-stacks
  (let [resize (fn [spot size]
                 (scenario/from-params (scenario/to-params (assoc spot :table-size size) nil)))
        full (scenario/from-params (js/URLSearchParams. "tablesize=10&UTG3=75&LJ=42&BB=27"))
        six (-> full (resize "") (resize "6"))]
    (is (= {:LJ 42 :HJ 150 :CO 150 :BTN 150 :SB 150 :BB 27} (scenario/starting-stacks six)))
    (is (= full (resize six "10")))))

(deftest reject-invalid-stacks
  (doseq [value ["1e999" "10BB" "1.2.3"]]
    (is (nil? (scenario/parse-stack value)) value))
  (let [spot (scenario/from-params (js/URLSearchParams. "tablesize=3&depth=0&SB=-2&BB=bad&BTN=.5"))]
    (is (= {:BTN 0.5 :SB 150 :BB 150} (scenario/starting-stacks spot)))
    (is (= {:BTN 0.5} (:stack-overrides spot)))))

(deftest sharing-ante-settings
  (doseq [[amount big-blind? pot bb-stack] [[0.125 false 2.25 18.875] [1 true 2.5 18]]]
    (let [settings {:table-size "6" :stack-size 20 :ante amount :big-blind-ante? big-blind?}
          shared (postflop/from-params (scenario/to-params settings nil))
          table (postflop/table-state shared)]
      (is (= settings (select-keys shared (keys settings))))
      (is (= [pot bb-stack] [(:pot table) (get-in table [:stacks :BB])])))))
