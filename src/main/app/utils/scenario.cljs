(ns app.utils.scenario
  (:require [clojure.string :as str]
            [app.utils.strategy :refer [all-fold decode-strategy]]
            [app.utils.tablelogic :refer [seatnames]]))

(def positions (seatnames "10"))
(def ^:private default-depth 150)

(defn parse-stack [text]
  (when (and text (re-matches #"\s*\+?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][+-]?\d+)?\s*" text))
    (let [n (js/Number text)]
      (when (and (js/Number.isFinite n) (pos? n)) n))))

(defn amount [text]
  (when-not (str/blank? text) (or (parse-double text) js/NaN)))

(defn from-params [params]
  (let [depth (.get params "depth")]
    {:strategy (if-let [encoded (.get params "strategy")] (decode-strategy encoded) all-fold)
     :table-size (or (.get params "tablesize") "9")
     :stack-size (when-not (= "" depth) (or (parse-stack depth) default-depth))
     :stack-overrides (into {} (for [seat positions
                                     :let [stack (parse-stack (.get params (name seat)))]
                                     :when stack]
                                 [seat stack]))
     :small-blind (or (parse-stack (.get params "sb")) 0.5)
     :collected-pot (amount (.get params "pot"))
     :ante (amount (.get params "ante"))
     :big-blind-ante? (= "1" (.get params "bba"))
     :title (or (.get params "title") "")}))

(defn to-params [{:keys [table-size stack-size stack-overrides small-blind collected-pot ante big-blind-ante? title] :as spot} encoded]
  (let [params (js/URLSearchParams.)]
    (when (some? encoded) (.set params "strategy" encoded))
    (when (some? table-size) (.set params "tablesize" table-size))
    (when (contains? spot :stack-size) (.set params "depth" (or stack-size "")))
    (doseq [seat positions
            :let [depth (get stack-overrides seat)]
            :when (and depth (not= depth (or stack-size default-depth)))]
      (.set params (name seat) depth))
    (when (and small-blind (not= small-blind 0.5)) (.set params "sb" small-blind))
    (when (some? collected-pot) (.set params "pot" collected-pot))
    (when (some? ante) (.set params "ante" ante))
    (when big-blind-ante? (.set params "bba" "1"))
    (when (seq title) (.set params "title" title))
    params))

(defn seats [{:keys [table-size]}]
  (seatnames table-size))

(defn starting-stacks [{:keys [stack-size stack-overrides] :as spot}]
  (into {} (for [seat (seats spot)]
             [seat (get stack-overrides seat (or stack-size default-depth))])))
