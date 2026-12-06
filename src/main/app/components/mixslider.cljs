(ns app.components.mixslider
  (:require [helix.core :refer [defnc $ <>]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.cardchart :refer [MixSquare]]
            [app.actions :as action-spec]
            [app.utils.strategy :as strategy]))

(def ^:private thumb-style
  (css :absolute :w-full :h-0 {:top "50%" :appearance "none" :pointer-events "none"}
       ["&::-webkit-slider-thumb" :box-content :border-0
        {:appearance "none" :background-color "lightgrey" :width "14px" :height "20px"
         :border-radius "3px" :cursor "pointer" :pointer-events "auto"}]
       ["&::-moz-range-thumb" :box-content :border-0
        {:background-color "lightgrey" :width "14px" :height "20px"
         :border-radius "3px" :cursor "pointer" :pointer-events "auto"}]
       [:narrow
        ["&::-webkit-slider-thumb" {:border "5px solid transparent" :border-radius "8px" :background-clip "padding-box"}]
        ["&::-moz-range-thumb" {:border "5px solid transparent" :border-radius "8px" :background-clip "padding-box"}]]))

(defnc ActionInputs [{:keys [mix set-mix]}]
  (d/div {:class-name (css :flex :w-full :text-xs
                           [:narrow :grid :gap-1
                            {:grid-template-columns "repeat(auto-fit, minmax(min(100%, 2.5rem), 1fr))"}])}
         (for [a strategy/actions]
           (d/label {:key (name a)
                     :class-name (str (css :flex-1 :p-1 :rounded-md :text-white :text-center
                                           [:narrow :min-w-0 :px-0 :font-semibold {:font-size "0.8rem"}])
                                      " " (action-spec/bg-class a))}
                    (d/span {:class-name (css :block)} (action-spec/label a))
                    (d/input {:type "text" :input-mode "numeric"
                              :class-name (css :w-full :text-center :bg-transparent
                                               [:narrow :min-w-0 :text-base])
                              :value (get mix a 0)
                              :on-change (fn [e] (set-mix (assoc mix a (js/parseInt e.target.value))))})))))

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
    (d/div {:class-name (css :relative :w-full :shadow-lg
                             [:narrow :grid :items-center :h-8 :shadow-none])}
           (d/svg {:class-name (css :w-full :rounded-sm :overflow-hidden {:height "14px"} [:narrow :shadow-lg]) :viewBox "0 0 100 12" :preserveAspectRatio "none" :aria-hidden true}
                  (map (fn [i x {:keys [pct color]}]
                         (d/rect {:key i :x x :width pct :height 12 :fill color}))
                       (range)
                       (reductions + 0 pcts)
                       (action-spec/mix->segments mix)))
           (for [[i b] (map-indexed vector bounds)]
             (d/input {:type "range" :min 0 :max 100 :key i :class-name thumb-style
                       :aria-label (str (action-spec/label (nth strategy/actions i)) " mix boundary")
                       :value b
                       :on-change (fn [e] (update-boundary i (js/parseInt e.target.value)))})))))

(defnc PaintControls [{:keys [mix set-mix height set-height update]}]
  (d/div {:class-name (css :flex :w-full :rounded-xl :p-2 :shadow-xl :bg-gray
                           [:narrow :grid :gap-x-3 :gap-y-2 :min-w-0 :items-center
                            :p-3 :rounded-lg :shadow-none
                            {:grid-template-columns "minmax(0, 1fr) auto minmax(0, 1fr)"}]
                           [:wide-stacked
                            {:grid-template-columns "auto auto auto minmax(0, 1fr)"}])}
         (d/div {:class-name (css :flex :flex-col :w-full [:narrow {:display "contents"}])}
                (d/div {:class-name (str (css :shadow-lg
                                              [:narrow :justify-self-center :shadow-none
                                               {:grid-column "1 / -1" :grid-row "1" :width "min(32vw, 7rem)"}]
                                              [:wide-stacked :w-20
                                               {:grid-column "1" :grid-row "1 / span 2"}])
                                         (when set-height
                                           (str " " (css ["@media (width < 36rem)" :justify-self-end {:grid-column "1"}]))))}
                       ($ MixSquare {:hand :AA :act update}))
                (d/div {:class-name (css {:height "14px" :margin-top "5%"}
                                         [:narrow :h-auto :mt-0 :w-full
                                          {:grid-column "1 / -1" :grid-row "2"}]
                                         [:wide-stacked {:grid-column "4" :grid-row "1"}])}
                       ($ MixSlider {:mix mix :set-mix set-mix}))
                (d/div {:class-name (css :shadow-lg {:margin-top "5%"}
                                         [:narrow :shadow-none :mt-0 :w-full
                                          {:grid-column "1 / -1" :grid-row "3"}]
                                         [:wide-stacked {:grid-column "4" :grid-row "2"}])}
                       ($ ActionInputs {:mix mix :set-mix set-mix})))
         (when set-height
           (<>
            (d/div {:class-name (css {:margin-left "5%"}
                                     [:narrow :ml-0 {:grid-column "2" :grid-row "1"}]
                                     [:wide-stacked {:grid-row "1 / span 2"}])}
                   (d/input {:type "range" :aria-label "Range height" :min 0 :max 100 :value height
                             :class-name (css :box-content :bg-transparent
                                              {:writing-mode "vertical-lr" :direction "rtl" :appearance "none"
                                               :vertical-align "bottom" :width "14px"}
                                              ["&::-webkit-slider-runnable-track" :w-full :h-full :bg-charcoal :shadow-lg :rounded-sm]
                                              ["&::-moz-range-track" :w-full :h-full :bg-charcoal :shadow-lg :rounded-sm]
                                              ["&::-webkit-slider-thumb" :border-0
                                               {:appearance "none" :background-color "lightgrey" :width "20px" :height "14px"
                                                :margin-left "-3px" :border-radius "3px" :cursor "pointer"}]
                                              ["&::-moz-range-thumb" :border-0
                                               {:background-color "lightgrey" :width "20px" :height "14px"
                                                :border-radius "3px" :cursor "pointer"}]
                                              [:narrow {:padding "0 5px" :height "min(32vw, 7rem)"}]
                                              [:wide-stacked :h-20])
                             :on-change #(set-height (js/parseInt (.. % -target -value)))}))
            (d/div {:class-name (css :min-w-min {:margin-left "5%" :width "20%" :margin-top "20%"}
                                     [:narrow :m-0 :w-14
                                      {:grid-column "3" :grid-row "1"}]
                                     [:wide-stacked {:grid-row "1 / span 2"}])}
                   (d/label {:class-name (css :flex :flex-col :p-1 :rounded-md :text-white :text-center :text-xs
                                              :shadow-lg :bg-charcoal
                                              [:narrow :shadow-none :font-semibold {:font-size "0.8rem"}])}
                            "Range"
                            (d/input {:type "text" :input-mode "numeric" :value height
                                      :class-name (css :w-full :text-center :bg-charcoal
                                                       [:narrow :text-base])
                                      :on-change #(set-height (js/parseInt (.. % -target -value)))})))))))
