(ns app.components.strategy
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.actionbar :refer [ActionBar]]
            [app.components.cardchart :refer [CardChart]]
            [app.components.strategysummary :refer [StrategySummary]]
            [app.styles.actions :as action-spec]
            [app.utils.strategy :refer [abbrv-strat actions percent-summary]]))

(defnc ActionLegend []
  (d/div {:class-name (css :flex :mb-2 :text-shadow-sm [:narrow :flex-wrap])}
    (for [action actions]
      (d/div {:key (name action) :class-name (css :flex)}
        (d/div {:class-name (str (css :w-5 :h-5 :rounded-full :mx-1 :mt-0.5 :shadow-md)
                                 " " (action-spec/bg-class action))})
        (d/p {:class-name (css :font-semibold :mr-2)} (action-spec/label action))))))

(defnc Strategy [{:keys [strategy on-paint]}]
  (let [percentages (hooks/use-memo [strategy] (percent-summary strategy))
        summary (hooks/use-memo [strategy] (abbrv-strat strategy action-spec/label))]
    (d/div {:class-name (css :flex :flex-col :min-w-0 :gap-3 {:overflow-wrap "anywhere"}
                             [:narrow {:display "contents"}])}
      (d/div {:class-name (css :flex :flex-col :w-full :p-0.5)}
        ($ ActionLegend)
        ($ CardChart {:strategy strategy :on-paint on-paint})
        (d/div {:class-name (css :my-1 :shadow-md)}
          ($ ActionBar {:summary percentages})))
      ($ StrategySummary {:strat-text summary}))))
