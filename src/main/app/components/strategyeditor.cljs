(ns app.components.strategyeditor
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.cardchart :refer [CardSquare]]
            [app.components.mixslider :refer [ActionInputs MixSlider PercentInput]]
            [app.components.rangeform :refer [RangeForm]]
            [app.components.strategy :refer [Strategy]]
            [app.components.studylayout :refer [strategy-layout]]
            [app.styles.forms :as form]
            [app.utils.strategy :refer [all-fold brush-mix convert-ranges simplify-strat]]))

(def ^:private height-style
  (css :box-content :bg-transparent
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
       [:wide-stacked :h-20]))

(defnc HeightSlider [{:keys [height on-change]}]
  (<>
   (d/div {:class-name (css {:margin-left "5%"}
                            [:narrow :ml-0 {:grid-column "2" :grid-row "1"}]
                            [:wide-stacked {:grid-row "1 / span 2"}])}
     (d/input {:type "range" :aria-label "Range height" :min 0 :max 100 :value height
               :class-name height-style :on-change #(on-change (.. % -target -valueAsNumber))}))
   (d/div {:class-name (css :min-w-min {:margin-left "5%" :width "20%" :margin-top "20%"}
                            [:narrow :m-0 :w-14 {:grid-column "3" :grid-row "1"}]
                            [:wide-stacked {:grid-row "1 / span 2"}])}
     (d/label {:class-name (css :flex :flex-col :p-1 :rounded-md :text-white :text-center :text-xs
                                :shadow-lg :bg-charcoal
                                [:narrow :shadow-none :font-semibold {:font-size "0.8rem"}])}
       "Range"
       ($ PercentInput {:value height :on-change on-change})))))

(defnc EditorBrush [{:keys [value on-change]}]
  (let [{:keys [mix height]} value
        change-mix! #(on-change (assoc value :mix %))]
    (d/div {:class-name (css :flex :w-full :rounded-xl :p-2 :shadow-xl :bg-gray
                             [:narrow :grid :gap-x-3 :gap-y-2 :min-w-0 :items-center
                              :p-3 :rounded-lg :shadow-none
                              {:grid-template-columns "minmax(0, 1fr) auto minmax(0, 1fr)"}]
                             [:wide-stacked {:grid-template-columns "auto auto auto minmax(0, 1fr)"}])}
      (d/div {:class-name (css :flex :flex-col :w-full [:narrow {:display "contents"}])}
        (d/div {:class-name (css :shadow-lg :text-shadow-md
                                 [:narrow :justify-self-end :shadow-none
                                  {:grid-column "1" :grid-row "1" :width "min(32vw, 7rem)"}]
                                 [:wide-stacked :w-20 {:grid-row "1 / span 2"}])}
          ($ CardSquare {:label "AA" :mix (brush-mix value)}))
        (d/div {:class-name (css {:height "14px" :margin-top "5%"}
                                 [:narrow :h-auto :mt-0 :w-full {:grid-column "1 / -1" :grid-row "2"}]
                                 [:wide-stacked {:grid-column "4" :grid-row "1"}])}
          ($ MixSlider {:mix mix :on-change change-mix!}))
        (d/div {:class-name (css :shadow-lg {:margin-top "5%"}
                                 [:narrow :shadow-none :mt-0 :w-full {:grid-column "1 / -1" :grid-row "3"}]
                                 [:wide-stacked {:grid-column "4" :grid-row "2"}])}
          ($ ActionInputs {:mix mix :on-change change-mix!})))
      ($ HeightSlider {:height height :on-change #(on-change (assoc value :height %))}))))

(defnc StrategyEditor [{:keys [strategy on-change]}]
  (let [[brush set-brush!] (hooks/use-state {:mix {:allin 25 :raise 25 :call 25 :fold 25} :height 100})
        paint! (fn [hands]
                 (let [mix (brush-mix brush)]
                   (on-change (merge strategy (zipmap hands (repeat mix))))))]
    (d/section {:aria-label "Strategy editor" :class-name strategy-layout}
      ($ Strategy {:strategy strategy :on-paint paint!})
      (d/div {:class-name (css :flex :flex-col :min-w-0 :gap-3)}
        ($ EditorBrush {:value brush :on-change set-brush!})
        ($ RangeForm {:on-submit #(on-change (convert-ranges %))})
        (d/div {:class-name (css :flex :gap-2)}
          (d/button {:type "button" :class-name form/button :on-click #(on-change (simplify-strat strategy))} "Simplify")
          (d/button {:type "button" :class-name form/button :on-click #(on-change all-fold)} "Clear"))))))
