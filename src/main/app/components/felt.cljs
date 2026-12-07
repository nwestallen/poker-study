(ns app.components.felt
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]))

(def table-width 700)
(def table-height 300)
(def rail-width 10)

(defnc Felt [{:keys [fill border border-width width height class-name]}]
  (let [inset (/ border-width 2)
        diameter (- height border-width)]
    (d/svg {:width "100%" :viewBox (str "0 0 " width " " height)
            :fill "none" :aria-hidden true
            :class-name (or class-name (css {:padding "7%" :filter "drop-shadow(2px 2px 2px rgba(0,0,0,0.2))"}))}
      (d/rect {:x inset :y inset :width (- width border-width) :height diameter
               :rx (/ diameter 2) :ry (/ diameter 2) :stroke-width border-width
               :fill fill :stroke border}))))
