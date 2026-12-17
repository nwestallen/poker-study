(ns app.utils.scenario
  (:require [clojure.string :as str]
            [app.utils.strategy :refer [all-fold decode-strategy]]
            [app.utils.tablelogic :refer [derive-table-state seatnames]]))

(defn from-params [params]
  {:strategy (if-let [encoded (.get params "strategy")] (decode-strategy encoded) all-fold)
   :actions (or (.get params "actions") (.get params "preflop_actions") "")
   :table-size (or (.get params "tablesize") "9")
   :stack-size (or (.get params "depth") "150")
   :collected-pot (or (.get params "pot") "")
   :ante (or (.get params "ante") "")
   :big-blind-ante? (= "1" (.get params "bba"))
   :title (or (.get params "title") "")})

(defn to-params [{:keys [actions table-size stack-size collected-pot ante big-blind-ante? title]} encoded]
  (let [params (js/URLSearchParams.)]
    (.set params "strategy" encoded)
    (doseq [[k v] [["actions" actions] ["tablesize" table-size] ["depth" stack-size]
                   ["pot" collected-pot] ["ante" ante] ["bba" (when big-blind-ante? "1")]
                   ["title" title]]
            :when (not (str/blank? v))]
      (.set params k v))
    params))

(defn- amount [text default]
  (if (str/blank? text) default (or (parse-double text) js/NaN)))

(defn stack-depth [text]
  (amount text 150))

(defn starting-pot [text]
  (amount text nil))

(defn table-state [{:keys [table-size stack-size actions collected-pot ante big-blind-ante?]}]
  (let [seats (get seatnames (keyword table-size))]
    (assoc (derive-table-state seats (stack-depth stack-size) actions (starting-pot collected-pot)
                               {:ante (amount ante 0) :big-blind-ante? big-blind-ante?})
           :seats seats)))
