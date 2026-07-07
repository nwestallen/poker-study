(ns app.components.mixslider
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.cardchart :refer [MixSquare]]
            [app.actions :as action-spec]
            [app.utils.strategy :as strategy]
            ["react-dom/client" :as rdom]))

(defnc ActionInputs [{:keys [mix set-mix]}]
  (let [width (str (/ 100 (count strategy/actions)) "%")]
    (d/div {:class-name (css :flex :flex-row :w-full :text-xs)}
           (for [a strategy/actions]
             (d/div {:key (name a)
                     :class-name (css :rounded-md :p-1)
                     :style {:width width :background (action-spec/css-var a)}}
                    (d/p {:class-name (css :text-white :text-center)} (action-spec/label a))
                    (d/input {:type "text" :class-name (css :w-full :text-white :text-center {:background "transparent"})
                              :value (get mix a 0)
                              :on-change (fn [e] (set-mix (assoc mix a (js/parseInt e.target.value))))}))))))

(defnc HeightInput [{:keys [height set-height]}]
  (d/div {:class-name (css :flex :flex-col :p-1 :rounded-md :text-white :shadow-lg :text-xs :bg-charcoal)}
         (d/p {:class-name (css :text-center)} "Range")
         (d/input {:type "text" :class-name (css :w-full :text-center :text-white :bg-charcoal) :value height :on-change (fn [e] (set-height (js/parseInt e.target.value)))})))

(defn thumb-style []
  (css {:top "50%"} {:-webkit-appearance "none"} {:appearance "none"} :w-full :absolute {:height "0px"} {:pointer-events "none"}
       ["&::-webkit-slider-thumb" {:-webkit-appearance "none"} {:background-color "lightgrey"} {:width "14px"} {:height "14px"} {:cursor "pointer"} {:pointer-events "all"}]))

(defnc MixSlider
  "One thumb per boundary between adjacent actions (n-1 thumbs). Thumb i's
  value is the cumulative pct of the first i+1 actions; moving it pushes any
  boundaries it crosses, and the mix is recovered as successive differences."
  [{:keys [mix set-mix]}]
  (let [pcts (map #(get mix % 0) strategy/actions)
        bounds (vec (butlast (rest (reductions + 0 pcts))))
        update-boundary (fn [i v]
                          (let [bs (map-indexed (fn [j b]
                                                  (cond (< j i) (min b v)
                                                        (= j i) v
                                                        :else (max b v)))
                                                bounds)
                                edges (concat [0] bs [100])
                                new-pcts (map - (rest edges) edges)]
                            (set-mix (zipmap strategy/actions new-pcts))))]
    (d/div {:class-name (css :w-full :relative :shadow-lg)}
           (d/svg {:xlmns "http://www.w3.org/2000/svg" :viewBox "0 0 100 12" :width "100%" :height "14px" :preserveAspectRatio "none"}
                  (map (fn [i x {:keys [pct color]}]
                         (d/rect {:key i :x x :width pct :height 100 :fill color}))
                       (range)
                       (reductions + 0 pcts)
                       (action-spec/mix->segments mix)))
           (for [[i b] (map-indexed vector bounds)]
             (d/input {:type "range" :min 0 :max 100 :key i
                       :class-name (thumb-style)
                       :value b
                       :on-change (fn [e] (update-boundary i (js/parseInt e.target.value)))})))))

(defnc HeightSlider [{:keys [height set-height]}]
  (d/input {:type "range" :class-name (css :shadow-lg {:writing-mode "vertical-lr"} {:direction "rtl"} {:vertical-align "bottom"} {:-webkit-appearance "none"} {:appearance "none"} :bg-charcoal {:width "14px"}
                                           ["&::-webkit-slider-thumb" {:-webkit-appearance "none"} {:background-color "lightgrey"} {:width "14px"} {:height "14px"} :cursor-pointer]) :on-change (fn [e] (set-height (js/parseInt e.target.value))) :value height}))

(defnc SliderSquare [{:keys [mix set-mix height set-height update]}]
  (d/div {:class-name (css :flex :flex-row :rounded-xl :p-2 :shadow-xl :text-shadow-sm {:width "100%"} :bg-gray)}
  (d/div {:class-name (css :flex :flex-col {:width "100%"})}
         (d/div {:class-name (css :shadow-lg)} ($ MixSquare {:hand "AA" :act update}))
         (d/div {:class-name (css {:height "14px" :margin-top "5%"})} ($ MixSlider {:mix mix :set-mix set-mix}))
         (d/div {:class-name (css {:margin-top "5%"} :shadow-lg)} ($ ActionInputs {:mix mix :set-mix set-mix}))
         )
  (d/div {:class-name (css {:margin-left "5%"})} ($ HeightSlider {:height height :set-height set-height}))
  (d/div {:class-name (css {:margin-left "5%" :width "20%" :margin-top "20%"} :min-w-min)} ($ HeightInput {:height height :set-height set-height}))
  )
  )

(defnc SimpleSlider [{:keys [mix set-mix update]}]
  (d/div {:class-name (css :flex :flex-row :rounded-xl :p-2 :shadow-xl :text-shadow-sm {:width "100%"} :bg-gray)}
  (d/div {:class-name (css :flex :flex-col {:width "100%"})}
         (d/div {:class-name (css :shadow-lg)} ($ MixSquare {:hand "AA" :act update}))
         (d/div {:class-name (css {:height "14px" :margin-top "5%"})} ($ MixSlider {:mix mix :set-mix set-mix}))
         (d/div {:class-name (css {:margin-top "5%"} :shadow-lg)} ($ ActionInputs {:mix mix :set-mix set-mix}))
         )
  )
  )
