(ns app.components.strategytest
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.accreport :refer [AccReport]]
            [app.components.cardchart :refer [CardSquare]]
            [app.components.mixbuttons :refer [MixButtons]]
            [app.components.mixslider :refer [ActionInputs MixSlider]]
            [app.components.strategy :refer [Strategy]]
            [app.components.studylayout :refer [strategy-layout]]
            [app.styles.forms :as form]
            [app.utils.strategy :refer [keep-heights paint-quiz-hand]]))

(defnc TestBrush [{:keys [mix on-change]}]
  (<>
   (d/div {:class-name (css :flex :flex-col :w-full :rounded-xl :p-2 :shadow-xl :bg-gray
                            [:narrow :grid :gap-y-2 :min-w-0 :items-center :p-3 :rounded-lg :shadow-none]
                            [:wide-stacked {:grid-template-columns "auto minmax(0, 1fr)" :column-gap "2.25rem"}])}
     (d/div {:class-name (css :shadow-lg :text-shadow-md
                              [:narrow :justify-self-center :shadow-none {:width "min(32vw, 7rem)"}]
                              [:wide-stacked :w-20 {:grid-row "1 / span 2"}])}
       ($ CardSquare {:label "AA" :mix mix}))
     (d/div {:class-name (css {:height "14px" :margin-top "5%"}
                              [:narrow :h-auto :mt-0 :w-full])}
       ($ MixSlider {:mix mix :on-change on-change}))
     (d/div {:class-name (css :shadow-lg {:margin-top "5%"}
                              [:narrow :shadow-none :mt-0 :w-full])}
       ($ ActionInputs {:mix mix :on-change on-change})))
   ($ MixButtons {:set-mix! on-change})))

(defnc StrategyTest [{:keys [answer]}]
  (let [[guess set-guess!] (hooks/use-state #(keep-heights answer))
        [show-results? set-show-results!] (hooks/use-state false)
        [mix set-mix!] (hooks/use-state {:allin 25 :raise 25 :call 25 :fold 25})
        paint! (fn [hands]
                 (set-guess! (fn [current]
                               (reduce #(paint-quiz-hand %1 answer %2 mix) current hands))))]
    (d/section {:aria-label "Strategy test" :class-name strategy-layout}
      ($ Strategy {:strategy guess :on-paint paint!})
      (d/div {:class-name (css :flex :flex-col :min-w-0 [:narrow :gap-3])}
        ($ TestBrush {:mix mix :on-change set-mix!})
        (d/div {:class-name (css :flex :gap-2)}
          (d/button {:type "button" :class-name form/button :on-click #(set-show-results! true)} "Submit")
          (d/button {:type "button" :class-name form/button :on-click #(set-guess! (keep-heights answer))} "Clear")))
      (when show-results?
        ($ AccReport {:guess guess :answer answer :on-close #(set-show-results! false)
                      :set-strategy! set-guess!})))))
