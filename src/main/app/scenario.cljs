(ns app.scenario
  (:require [clojure.string :as str]
            [app.utils.strategy :refer [all-fold decode-strategy]]))

(defn from-search [search]
  (let [params (js/URLSearchParams. search)]
    {:strategy (if-let [encoded (.get params "strategy")] (decode-strategy encoded) all-fold)
     :actions (or (.get params "actions") (.get params "preflop_actions") "")
     :table-size (or (.get params "tablesize") "9")
     :stack-size (or (.get params "depth") "150")
     :collected-pot (or (.get params "pot") "")
     :title (or (.get params "title") "")}))

(defn query-string [{:keys [actions table-size stack-size collected-pot title]} encoded]
  (let [params (js/URLSearchParams.)]
    (.set params "strategy" encoded)
    (doseq [[k v] [["actions" actions] ["tablesize" table-size] ["depth" stack-size]
                   ["pot" collected-pot] ["title" title]]
            :when (not (str/blank? v))]
      (.set params k v))
    (.toString params)))

(defn stack-depth [text]
  (if (str/blank? text) 150 (or (parse-double text) js/NaN)))

(defn starting-pot [text]
  (when-not (str/blank? text) (or (parse-double text) js/NaN)))
