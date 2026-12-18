(ns app.utils.scenario
  (:require [clojure.string :as str]
            [app.utils.strategy :refer [all-fold decode-strategy]]
            [app.utils.tablelogic :refer [opening-states seatnames]]))

(def positions (:10 seatnames))

(defn parse-stack [text]
  (when (and text (re-matches #"\s*\+?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][+-]?\d+)?\s*" text))
    (let [n (js/Number text)]
      (when (and (js/Number.isFinite n) (pos? n)) n))))

(defn stack-depth [text]
  (or (parse-stack text) 150))

(defn from-params [params]
  {:strategy (if-let [encoded (.get params "strategy")] (decode-strategy encoded) all-fold)
   :actions (or (.get params "actions") (.get params "preflop_actions") "")
   :table-size (or (.get params "tablesize") "9")
   :stack-size (let [depth (.get params "depth")]
                 (if (= "" depth) "" (str (stack-depth depth))))
   :stack-overrides (into {} (for [seat positions
                                   :let [depth (parse-stack (.get params (name seat)))]
                                   :when depth]
                               [seat depth]))
   :collected-pot (or (.get params "pot") "")
   :ante (or (.get params "ante") "")
   :big-blind-ante? (= "1" (.get params "bba"))
   :title (or (.get params "title") "")})

(defn to-params [{:keys [actions table-size stack-size stack-overrides collected-pot ante big-blind-ante? title]} encoded]
  (let [params (js/URLSearchParams.)
        default-depth (stack-depth stack-size)]
    (when (some? encoded) (.set params "strategy" encoded))
    (when (seq actions) (.set params "actions" actions))
    (when (some? table-size) (.set params "tablesize" table-size))
    (when (some? stack-size) (.set params "depth" stack-size))
    (doseq [seat positions
            :let [depth (get stack-overrides seat)]
            :when (and depth (not= depth default-depth))]
      (.set params (name seat) depth))
    (doseq [[k v] [["pot" collected-pot] ["ante" ante] ["bba" (when big-blind-ante? "1")] ["title" title]]
            :when (seq v)]
      (.set params k v))
    params))

(defn- amount [text default]
  (if (str/blank? text) default (or (parse-double text) js/NaN)))

(defn seats [{:keys [table-size]}]
  (get seatnames (keyword table-size)))

(defn starting-stacks [{:keys [stack-size stack-overrides] :as spot}]
  (let [depth (stack-depth stack-size)]
    (into {} (for [seat (seats spot)]
               [seat (get stack-overrides seat depth)]))))

(defn starting-pot [text]
  (amount text nil))

(defn table-states [{:keys [actions collected-pot ante big-blind-ante?] :as spot}]
  (opening-states (seats spot) (starting-stacks spot) actions
                  (starting-pot collected-pot) {:ante (amount ante 0) :big-blind-ante? big-blind-ante?}))

(defn table-state [spot]
  (peek (table-states spot)))
