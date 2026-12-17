(ns app.components.cardchart
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.theme :as theme]
            [app.utils.strategy :refer [mix-height]]
            [app.styles.actions :as actions]
            ["react-dom/client" :as rdom]))

(def ranks '("A" "K" "Q" "J" "T" "9" "8" "7" "6" "5" "4" "3" "2"))

(defn segment-rects [segments]
  (let [h (apply + (map :pct segments))]
    (when (pos? h)
      (map (fn [i x {:keys [pct color]}]
             (d/rect {:key i :width (* 100 (/ pct h)) :height h :x (* 100 (/ x h)) :y (- 100 h) :fill color}))
           (range)
           (reductions + 0 (map :pct segments))
           segments))))

(defn squarestyle [{:keys [height hand hide]}]
  (cond
    (nil? hand) (css {:opacity 0})
    (or (zero? height) hide) (css {:opacity 0.5})
    :else (css {:opacity 0} [:hover {:opacity 0.1} :cursor-pointer])))

(defnc Cardsquare [{:keys [hand rank act hide]}]
  (let [height (mix-height act)]
    (d/svg {:viewBox "0 0 100 100" :width "100%" :height "100%"
            :data-hand (when (and hand (not hide)) (name hand))
            :class-name (css :shadow-md :text-shadow-sm)}
           (d/rect {:width "100%" :height "100%" :x "0" :y "0" :rx "10" :ry "10" :fill (theme/color :charcoal)})
           (d/defs (d/clipPath {:id "rounded-corners"} (d/rect {:x "0" :y "0" :width "100" :height "100" :rx "10" :ry "10"})))
           (d/g {:clipPath "url(#rounded-corners)"}
                (segment-rects (actions/mix->segments act)))
           (d/text {:x "50" :y "50" :textAnchor "middle" :dominantBaseline "middle" :fontSize "36" :fontWeight "500" :fill "white" :class-name (css :select-none [:narrow {:font-size "42px"}])} (if hand (name hand) rank))
           (d/rect {:width "100%" :height "100%" :x "0" :y "0" :class-name (squarestyle {:height height :hand hand :hide hide})})
         )))

(defnc MixSquare [{:keys [hand act]}]
  (d/svg {:viewBox "0 0 100 100" :width "100%" :height "100%"}
         (d/rect {:width "100%" :height "100%" :x "0" :y "0" :rx "10" :ry "10" :fill (theme/color :charcoal)})
         (d/defs (d/clipPath {:id "rounded-corners"} (d/rect {:x "0" :y "0" :width "100" :height "100" :rx "10" :ry "10"})))
         (d/g {:clipPath "url(#rounded-corners)"}
              (segment-rects (actions/mix->segments act)))
         (d/text {:x "50" :y "50" :textAnchor "middle" :dominantBaseline "middle" :fontSize "36" :fontWeight "500" :fill "white" :class-name (css :select-none :text-shadow-md)} (some-> hand name))
         ))

(defn- hand-at [chart x y]
  (when-let [cell (some-> (js/document.elementFromPoint x y) (.closest "[data-hand]"))]
    (when (.contains chart cell)
      (keyword (.getAttribute cell "data-hand")))))

(defn- paint-to! [stroke event on-paint]
  (let [{:keys [x y spacing last-hand]} @stroke
        chart (.-currentTarget event)
        dx (- (.-clientX event) x)
        dy (- (.-clientY event) y)
        steps (max 1 (js/Math.ceil (/ (max (abs dx) (abs dy)) spacing)))
        hand (reduce (fn [previous i]
                       (let [t (/ i steps)
                             hand (hand-at chart (+ x (* t dx)) (+ y (* t dy)))]
                         (when (and hand (not= previous hand))
                           (on-paint hand))
                         hand))
                     last-hand (range 1 (inc steps)))]
    (swap! stroke assoc :x (.-clientX event) :y (.-clientY event) :last-hand hand)))

(defnc PureChart [{:keys [strategy on-paint hidelist]}]
  (let [stroke (hooks/use-ref nil)
        active? (fn [e] (= (.-pointerId e) (:pointer-id @stroke)))
        finish! (fn [e] (when (active? e) (reset! stroke nil)))
        start! (fn [e]
                 (when (and (nil? @stroke) (.-isPrimary e) (zero? (.-button e)))
                   (let [chart (.-currentTarget e)
                         cell (.getBoundingClientRect (.-firstElementChild chart))]
                     (.setPointerCapture chart (.-pointerId e))
                     (reset! stroke {:pointer-id (.-pointerId e) :x (.-clientX e) :y (.-clientY e)
                                     :spacing (max 1 (/ (min (.-width cell) (.-height cell)) 2))})
                     (paint-to! stroke e on-paint))))
        move! (fn [e]
                (when (active? e)
                  (if (odd? (.-buttons e))
                    (paint-to! stroke e on-paint)
                    (finish! e))))]
    (d/div {:class-name (css :grid {:grid-template-columns "repeat(14, 7%)" :gap "1px"
                                    :width "fit-content" :height "100%"}
                             [:narrow :w-full
                              {:height "auto" :grid-template-columns "repeat(14, minmax(0, 1fr))"
                               :grid-template-rows "repeat(14, minmax(0, 1fr))" :aspect-ratio "1"}])
            :style (when on-paint {:touch-action "none"})
            :on-pointer-down (when on-paint start!)
            :on-pointer-move (when on-paint move!)
            :on-pointer-up (when on-paint (fn [e]
                                            (when (active? e)
                                              (paint-to! stroke e on-paint)
                                              (finish! e))))
            :on-pointer-cancel (when on-paint finish!)
            :on-lost-pointer-capture (when on-paint #(when (= (.-target %) (.-currentTarget %))
                                                      (finish! %)))}
           ($ Cardsquare)
           (for [rank ranks] ($ Cardsquare {:key rank :rank rank}))
           (for [p (partition 13 strategy)]
             (<> ($ Cardsquare {:rank (second (name (key (first p))))})
                 (for [[hand act] p]
                   ($ Cardsquare {:key hand :act act :hand hand :hide (contains? hidelist hand)})))))))
