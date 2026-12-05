(ns app.components.pokerseat
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.theme :as theme]))

(defnc PokerSeat [{:keys [active title fold stack]}]
  (d/svg {:width "100%" :viewBox "0 0 100 100" :fill "none"
          :opacity (if fold 0.3 1) :role "img"
          :aria-label (str title ", " stack " BB" (cond fold ", folded" active ", to act"))}
    (d/circle {:cx 50 :cy 50 :r 44 :stroke-width 6
               :fill (theme/color (if active :red :blue))
               :stroke (if active (theme/color :charcoal) "white")
               :class-name (css {:filter "drop-shadow(2px 2px 2px rgba(0,0,0,0.2))"})})
    (d/text {:x 50 :y 45 :fill "white" :text-anchor "middle" :dominant-baseline "middle"
             :font-size "1.5em" :font-weight "bold"} title)
    (d/text {:x 50 :y 70 :fill "white" :text-anchor "middle" :dominant-baseline "middle"
             :font-size "1.2em"} (str stack "BB"))))
