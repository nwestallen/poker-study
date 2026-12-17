(ns app.components.cardchart
  (:require [helix.core :refer [defnc $ memo]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            ["react" :refer [Fragment useId]]
            [shadow.css :refer [css]]
            [app.styles.actions :as actions]
            [app.styles.theme :as theme]
            [app.utils.strategy :as strategy]))

(def ^:private ranks (reverse strategy/ranks))
(def ^:private rows (map vector ranks (partition 13 (keys strategy/blank-strat))))
(def ^:private hover-style (css [:hover :cursor-pointer {:--card-shade "0.1"}]))

(defnc CardSquare [{:keys [hand label mix dimmed? class-name paintable?]}]
  {:wrap [memo]}
  (let [clip-id (useId)
        height (strategy/mix-height mix)]
    (d/svg {:viewBox "0 0 100 100" :width "100%" :height "100%" :fontSize 36
            :class-name (if paintable? (str class-name " " hover-style) class-name)
            :data-hand (some-> hand name)}
      (d/rect {:width 100 :height 100 :rx 10 :fill (theme/color :charcoal)})
      (d/defs
        (d/clipPath {:id clip-id}
          (d/rect {:width 100 :height 100 :rx 10})))
      (when (pos? height)
        (let [segments (actions/mix->segments mix)]
          (d/g {:clipPath (str "url(#" clip-id ")")}
            (map (fn [i offset {:keys [pct color]}]
                   (d/rect {:key i :x (* 100 (/ offset height)) :y (- 100 height)
                            :width (* 100 (/ pct height)) :height height :fill color}))
                 (range) (reductions + 0 (map :pct segments)) segments))))
      (d/text {:x 50 :y 50 :textAnchor "middle" :dominantBaseline "middle"
               :fontWeight 500 :fill "white" :class-name (css :select-none)}
        (if hand (name hand) label))
      (when hand
        (d/rect {:width 100 :height 100
                 :opacity (if (or dimmed? (zero? height)) 0.5 "var(--card-shade, 0)")})))))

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
        path (for [i (range 1 (inc steps)) :let [t (/ i steps)]]
               (hand-at chart (+ x (* t dx)) (+ y (* t dy))))
        hands (->> (cons last-hand path) dedupe rest (remove nil?) vec)]
    (swap! stroke assoc :x (.-clientX event) :y (.-clientY event) :last-hand (last path))
    (when (seq hands) (on-paint hands))))

(defn- paint-events [stroke on-paint]
  (let [active? (fn [e] (= (.-pointerId e) (:pointer-id @stroke)))
        finish! (fn [e] (when (active? e) (reset! stroke nil)))]
    {:on-pointer-down
     (fn [e]
       (when (and (nil? @stroke) (.-isPrimary e) (zero? (.-button e)))
         (let [chart (.-currentTarget e)
               cell (.getBoundingClientRect (.querySelector chart "[data-hand]"))]
           (.setPointerCapture chart (.-pointerId e))
           (reset! stroke {:pointer-id (.-pointerId e) :x (.-clientX e) :y (.-clientY e)
                           :spacing (max 1 (/ (min (.-width cell) (.-height cell)) 2))})
           (paint-to! stroke e on-paint))))
     :on-pointer-move
     (fn [e]
       (when (active? e)
         (if (odd? (.-buttons e))
           (paint-to! stroke e on-paint)
           (finish! e))))
     :on-pointer-up
     (fn [e]
       (when (active? e)
         (paint-to! stroke e on-paint)
         (finish! e)))
     :on-pointer-cancel finish!
     :on-lost-pointer-capture #(when (= (.-target %) (.-currentTarget %)) (finish! %))}))

(def ^:private chart-style
  (css :grid {:grid-template-columns "repeat(14, 7%)" :gap "1px" :width "fit-content" :height "100%"}
       [:narrow :w-full
        {:height "auto" :grid-template-columns "repeat(14, minmax(0, 1fr))"
         :grid-template-rows "repeat(14, minmax(0, 1fr))" :aspect-ratio "1"}]))

(def ^:private paint-style (css {:touch-action "none"}))

(def ^:private cell-style
  (css :shadow-md :text-shadow-sm [:narrow {:font-size "42px"}]))

(defnc CardChart [{:keys [strategy on-paint highlighted]}]
  (let [stroke (hooks/use-ref nil)
        highlights (not-empty (set highlighted))]
    (d/div {:class-name (str chart-style (when on-paint (str " " paint-style)))
            & (when on-paint (paint-events stroke on-paint))}
      ($ CardSquare {:class-name cell-style})
      (for [rank ranks]
        ($ CardSquare {:key rank :class-name cell-style :label rank}))
      (for [[rank hands] rows]
        ($ Fragment {:key rank}
          ($ CardSquare {:class-name cell-style :label rank})
          (for [hand hands]
            ($ CardSquare {:key hand :class-name cell-style :hand hand :mix (get strategy hand)
                           :paintable? (boolean on-paint)
                           :dimmed? (and highlights (not (contains? highlights hand)))})))))))
