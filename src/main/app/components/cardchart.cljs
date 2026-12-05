(ns app.components.cardchart
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.utils.strategy :refer [mix-height]]
            [app.actions :as actions]
            [app.theme :as theme]
            ["react-dom/client" :as rdom]))

(def ranks '("A" "K" "Q" "J" "T" "9" "8" "7" "6" "5" "4" "3" "2"))

(defn segment-rects
  "Rects for an ordered seq of {:pct :color} segments: a bar of height h
  (the summed pcts) anchored to the bottom of a 100x100 viewBox, split
  proportionally left to right."
  [segments]
  (let [h (apply + (map :pct segments))]
    (when (pos? h)
      (map (fn [i x {:keys [pct color]}]
             (d/rect {:key i :width (* 100 (/ pct h)) :height h :x (* 100 (/ x h)) :y (- 100 h) :fill color}))
           (range)
           (reductions + 0 (map :pct segments))
           segments))))

(defn squarestyle [{:keys [height hand hide]}]
  (if (>= 1 (count hand)) (css {:opacity 0})
      (if (or (= height 0) hide) (css {:opacity 0.5})
          (css {:opacity 0} [:hover {:opacity 0.1} :cursor-pointer]))))

(defnc Cardsquare [{:keys [hand act on-paint paint hide]}]
  (let [height (mix-height act)
        paint-square (when (and on-paint (not hide)) #(on-paint (keyword hand)))]
    (d/svg {:viewBox "0 0 100 100" :width "100%" :height "100%"
            :on-mouse-down paint-square
            :on-mouse-enter (when (and paint paint-square)
                              #(when (= 1 (.-buttons %)) (paint-square)))
            :class-name (css :shadow-md :text-shadow-sm)}
           (d/rect {:width "100%" :height "100%" :x "0" :y "0" :rx "10" :ry "10" :fill (theme/color :charcoal)})
           (d/defs (d/clipPath {:id "rounded-corners"} (d/rect {:x "0" :y "0" :width "100" :height "100" :rx "10" :ry "10"})))
           (d/g {:clipPath "url(#rounded-corners)"}
                (segment-rects (actions/mix->segments act)))
           (d/text {:x "50" :y "50" :textAnchor "middle" :dominantBaseline "middle" :fill "white" :fontSize "36" :fontWeight "500" :class-name (css :select-none [:narrow {:font-size "42px"}])} hand)
           (d/rect {:width "100%" :height "100%" :x "0" :y "0" :class-name (squarestyle {:height height :hand hand :hide hide})})
         )))

(defnc MixSquare [{:keys [hand act]}]
  (d/svg {:viewBox "0 0 100 100" :width "100%" :height "100%" :xlmns "http://www.w3.org/2000/svg"}
         (d/rect {:width "100%" :height "100%" :x "0" :y "0" :rx "10" :ry "10" :fill (theme/color :charcoal)})
         (d/defs (d/clipPath {:id "rounded-corners"} (d/rect {:x "0" :y "0" :width "100" :height "100" :rx "10" :ry "10"})))
         (d/g {:clipPath "url(#rounded-corners)"}
              (segment-rects (actions/mix->segments act)))
         (d/text {:x "50" :y "50" :textAnchor "middle" :dominantBaseline "middle" :fill "white" :fontSize "36" :fontWeight "500" :class-name (css :select-none :text-shadow-md)} hand)
         ))

(defnc PureChart [{:keys [strategy on-paint hidelist]}]
  (let [[paint set-paint] (hooks/use-state false)]
    (d/div {:class-name (css :grid {:grid-template-columns "repeat(14, 7%)" :gap "1px"
                                    :width "fit-content" :height "100%"}
                             [:narrow :w-full
                              {:height "auto" :grid-template-columns "repeat(14, minmax(0, 1fr))"
                               :grid-template-rows "repeat(14, minmax(0, 1fr))" :aspect-ratio "1"}])
            :on-mouse-down (when on-paint #(set-paint true))
            :on-mouse-up (when on-paint #(set-paint false))}
           (for [i (conj ranks 0)] ($ Cardsquare {:key i :hand (when-not (= i 0) i)}))
           (for [p (partition 13 strategy)]
             (<> ($ Cardsquare {:hand (second (name (key (first p))))})
                 (for [[hand act] p]
                   ($ Cardsquare {:key hand :act act :hand (name hand)
                                  :on-paint on-paint :paint paint :hide (contains? hidelist hand)})))))))
