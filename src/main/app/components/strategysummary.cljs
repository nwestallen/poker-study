(ns app.components.strategysummary
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.actionpie :refer [ActionPie]]))

(defnc StrategySummary [{:keys [strat-text]}]
  (d/div {:class-name (css :shadow-md :text-shadow-sm :p-4 :rounded-lg :flex :flex-col :border :border-black :h-fit :w-full
                          [:narrow :gap-3 {:order 1}])}
    (map-indexed
      (fn [idx line]
        (d/div {:key idx :class-name (css :flex :items-center :mb-4 [:narrow :mb-0 :gap-2])}
          (d/div {:class-name (css :mr-1 {:width "4.5%"} [:narrow :mr-0 :w-6 {:flex-shrink 0}])} ($ ActionPie {:actions (:actions line)}))
          (d/p {:class-name (css :ml-2 {:width "95%"} [:narrow :ml-0 :w-auto])} (:text line))))
      strat-text)))
