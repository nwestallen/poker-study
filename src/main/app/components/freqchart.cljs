(ns app.components.freqchart
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.actions :as action-spec]
            [app.utils.strategy :as strategy]
            [app.theme :as theme]
            ["react-dom/client" :as rdom]))

(defn p-form [n]
  (str (.toFixed n 1) "%"))

(defnc FreqBar [{:keys [left right]}]
  ;; One 16-unit row per action; the viewBox tracks the action count so the
  ;; svg scales to its content instead of overflowing its container.
  (d/svg {:viewBox (str "0 0 100 " (+ 2 (* 16 (count strategy/actions)))) :width "100%" :xlmns "http://www.w3.org/2000/svg"}
         (d/defs
           (for [[i _] (map-indexed vector strategy/actions)]
             (let [y (+ 8 (* i 16))]
               (d/clipPath {:key y :id (str "rounded" y)} (d/rect {:x "0" :y y :width "100" :height "6" :rx "4" :ry "4" :clipPathUnits "objectBoundingBox"})))))
         (for [[i a] (map-indexed vector strategy/actions)]
           (let [y (+ 8 (* i 16))
                 l (get left a 0)
                 r (get right a 0)
                 color (action-spec/color a)]
             (d/g {:key (name a)}
              (d/rect {:width 100 :height "6" :x "0" :y y :rx "4" :ry "4" :fill (theme/color :charcoal)})
              (d/g {:clipPath (str "url(#rounded" y ")")}
                   (d/rect {:width (/ r 2) :height "6" :x "50%" :y y :fill color})
                   (d/rect {:width (/ l 2) :height "6" :x (- 50 (/ l 2)) :y y :fill color}))
              (d/rect {:width 1 :height "6" :x "49.5%" :y y :fill "white"})
              (d/text {:x 10 :y (- y 4) :textAnchor "middle"
                       :class-name (css [:narrow {:transform "translateX(-10%)" :text-anchor "start"}]) :dominantBaseline "middle" :fill "white" :fontSize 6} (p-form l))
              (d/text {:x "50" :y (- y 4) :textAnchor "middle" :dominantBaseline "middle" :fill "white" :fontSize "6" :class-name (css :select-none)} (action-spec/label a))
              (d/text {:x 90 :y (- y 4) :textAnchor "middle"
                       :class-name (css [:narrow {:transform "translateX(10%)" :text-anchor "end"}]) :dominantBaseline "middle" :fill "white" :fontSize 6} (p-form r)))))))
