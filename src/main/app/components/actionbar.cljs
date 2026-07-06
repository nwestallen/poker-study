(ns app.components.actionbar
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [app.theme :as theme]))

(defnc ActionBar [{:keys [summary]}]
  (let [total (+ (:raise summary 0) (:call summary 0) (:fold summary 0))
        raise-width (if (> total 0) (* 100 (/ (:raise summary 0) total)) 0)
        call-width (if (> total 0) (* 100 (/ (:call summary 0) total)) 0)
        fold-width (if (> total 0) (* 100 (/ (:fold summary 0) total)) 0)]
    (d/div {:style {:width "calc(14 * 7% + 14 * 1px)"}}
           (d/svg {:width "100%" :height "20" :class-name "mt-2"}
                  (d/defs
                    (d/clipPath {:id "rounded-bar"}
                      (d/rect {:x "0" :y "0" :width "100%" :height "20" :rx "3" :ry "3"})))
                  (d/g {:clipPath "url(#rounded-bar)"}
                    (when (> raise-width 0)
                      (d/rect {:x 0 :y 0 :width (str raise-width "%") :height 20 :fill (theme/color :red)}))
                    (when (> call-width 0)
                      (d/rect {:x (str raise-width "%") :y 0 :width (str call-width "%") :height 20 :fill (theme/color :green)}))
                    (when (> fold-width 0)
                      (d/rect {:x (str (+ raise-width call-width) "%") :y 0 :width (str fold-width "%") :height 20 :fill (theme/color :blue)})))))))


