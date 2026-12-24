(ns app.components.freqchart
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.actions :as action-spec]
            [app.styles.theme :as theme]
            [app.utils.strategy :as strategy]
            ["react-dom/client" :as rdom]))

(defn p-form [n]
  (str (.toFixed n 1) "%"))

(defnc FreqBar [{:keys [left right]}]
  (d/svg {:viewBox (str "0 0 100 " (+ 2 (* 16 (count strategy/actions)))) :width "100%"}
         (d/defs
           (for [[i _] (map-indexed vector strategy/actions)]
             (let [y (+ 8 (* i 16))]
               (d/clipPath {:key y :id (str "rounded" y)} (d/rect {:x "0" :y y :width "100" :height "6" :rx "4" :ry "4" :clipPathUnits "objectBoundingBox"})))))
         (for [[i a] (map-indexed vector strategy/actions)]
           (let [y (+ 8 (* i 16))
                 l (get left a 0)
                 r (get right a 0)]
             (d/g {:key (name a) :fill "white"}
              (d/rect {:width 100 :height "6" :x "0" :y y :rx "4" :ry "4" :fill (theme/color :charcoal)})
              (d/g {:clipPath (str "url(#rounded" y ")") :fill (action-spec/color a)}
                   (d/rect {:width (/ r 2) :height "6" :x "50%" :y y})
                   (d/rect {:width (/ l 2) :height "6" :x (- 50 (/ l 2)) :y y}))
              (d/rect {:width 1 :height "6" :x "49.5%" :y y})
              (d/text {:x 10 :y (- y 4) :textAnchor "middle"
                       :class-name (css [:narrow {:transform "translateX(-10%)" :text-anchor "start"}]) :dominantBaseline "middle" :fontSize 6} (p-form l))
              (d/text {:x "50" :y (- y 4) :textAnchor "middle" :dominantBaseline "middle" :fontSize "6" :class-name (css :select-none)} (action-spec/label a))
              (d/text {:x 90 :y (- y 4) :textAnchor "middle"
                       :class-name (css [:narrow {:transform "translateX(10%)" :text-anchor "end"}]) :dominantBaseline "middle" :fontSize 6} (p-form r)))))))
