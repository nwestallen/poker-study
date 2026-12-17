(ns app.utils.scenario
  (:require [clojure.string :as str]
            [app.utils.strategy :refer [all-fold decode-strategy]]
            [app.utils.tablelogic :refer [opening-states seatnames]]))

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
    (when (some? encoded) (.set params "strategy" encoded))
    (when (seq actions) (.set params "actions" actions))
    (when (some? table-size) (.set params "tablesize" table-size))
    (when (some? stack-size) (.set params "depth" stack-size))
    (doseq [[k v] [["pot" collected-pot] ["ante" ante] ["bba" (when big-blind-ante? "1")] ["title" title]]
            :when (seq v)]
      (.set params k v))
    params))

(defn- amount [text default]
  (if (str/blank? text) default (or (parse-double text) js/NaN)))

(defn stack-depth [text]
  (amount text 150))

(defn starting-pot [text]
  (amount text nil))

(defn table-states [{:keys [table-size stack-size actions collected-pot ante big-blind-ante?]}]
  (opening-states (get seatnames (keyword table-size)) (stack-depth stack-size) actions
                  (starting-pot collected-pot) {:ante (amount ante 0) :big-blind-ante? big-blind-ante?}))

(defn table-state [spot]
  (peek (table-states spot)))
