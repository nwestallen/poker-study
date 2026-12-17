(ns app.components.actionbar
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.actions :as actions]))

(defnc ActionBar [{:keys [summary]}]
  (let [segments (actions/mix->segments summary)
        total (apply + (map :pct segments))]
    (d/div {:class-name (css {:width "calc(14 * 7% + 14 * 1px)"} [:narrow :w-full])}
           (d/svg {:width "100%" :height "20" :class-name (css :mt-2)}
                  (d/defs
                    (d/clipPath {:id "rounded-bar"}
                      (d/rect {:x "0" :y "0" :width "100%" :height "20" :rx "3" :ry "3"})))
                  (d/g {:clipPath "url(#rounded-bar)"}
                       (when (pos? total)
                         (map (fn [i x {:keys [pct color]}]
                                (when (pos? pct)
                                  (d/rect {:key i :x (str (* 100 (/ x total)) "%") :y 0
                                           :width (str (* 100 (/ pct total)) "%") :height 20
                                           :fill color})))
                              (range)
                              (reductions + 0 (map :pct segments))
                              segments)))))))
