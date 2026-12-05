(ns app.components.rangeform
  (:require [helix.core :refer [defnc]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.formstyle :as form]
            [app.actions :as action-spec]
            [app.utils.strategy :as strategy]))

(defnc RangeForm [{:keys [on-submit]}]
  (let [[state set-state] (hooks/use-state (assoc (zipmap strategy/actions (repeat "")) :suited? true))]
    (d/form {:class-name (str form/panel " " (css [:desktop :mb-2 :shadow-xl]
                                                  [:narrow {:container-type "inline-size"}]))
             :on-submit #(do (.preventDefault %) (on-submit state))}
            (d/h3 {:class-name (css :font-bold)} "Solver Range Input")
            (d/div {:class-name (css [:narrow :grid {:gap "0.625rem"}]
                                     ["@container (min-width: 26rem)" {:grid-template-columns "repeat(2, minmax(0, 1fr))"}])}
                   (for [a strategy/actions]
                     (d/label {:key (name a) :class-name (css :block [:narrow :grid :min-w-0 :gap-2])}
                              (d/span {:class-name (str (css :block :w-fit :p-1 :rounded-md :text-xs :my-1 :shadow-sm
                                                             [:narrow :m-0 :rounded :font-semibold :shadow-none
                                                              {:padding "0.15rem 0.4rem" :font-size "0.8rem"}])
                                                        " " (action-spec/bg-class a))}
                                      (str (action-spec/label a) " Range"))
                              (d/input {:type "text" :class-name (str form/input " " (css [:desktop :rounded-sm])) :value (get state a)
                                        :on-change #(set-state (assoc state a (.. % -target -value)))}))))
            (d/div {:class-name (css :flex [:narrow :flex-wrap :items-center :gap-3])}
                   (d/input {:type "submit" :value "Submit" :class-name form/submit})
                   (d/label {:class-name (css :mt-3 :ml-3 :cursor-pointer
                                              [:narrow :m-0 :flex :flex-row-reverse :items-center
                                               :gap-1.5 {:min-height "2.5rem"}])}
                            "by-suit?"
                            (d/input {:type "checkbox"
                                      :class-name (css :mx-1 [:narrow :mx-0 {:accent-color "var(--charcoal)"}])
                                      :checked (:suited? state)
                                      :on-change #(set-state (update state :suited? not))}))))))
