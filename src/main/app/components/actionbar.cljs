(ns app.components.actionbar
  (:require [clojure.string :as str]
            [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.actions :as action-spec]
            [app.utils.strategy :refer [actions round-two]]))

(defnc MixBar [{:keys [mix class-name]}]
  (let [segments (for [action actions
                       :let [pct (get mix action 0)]
                       :when (pos? pct)]
                   [action pct])
        label (str/join ", " (for [[action pct] segments]
                               (str (action-spec/label action) " " (round-two pct) "%")))]
    (d/div {:class [class-name (css :flex :overflow-hidden :rounded-sm)]
            :role "img" :aria-label label :title label}
      (for [[action pct] segments]
        (d/div {:key (name action) :class-name (action-spec/bg-class action)
                :style {:flex-grow pct}})))))

(defnc ActionBar [{:keys [summary]}]
  (d/div {:class-name (css :pt-2 {:width "calc(14 * 7% + 14 * 1px)"} [:narrow :w-full])}
    ($ MixBar {:mix summary :class-name (css :h-5)})))
