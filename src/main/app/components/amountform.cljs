(ns app.components.amountform
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            ["react" :refer [useId]]
            [shadow.css :refer [css]]
            [app.components.formstyle :as form]))

(defnc AmountForm [{:keys [label value placeholder on-change disabled? children]}]
  (d/form {:class-name form/panel :on-submit #(.preventDefault %)}
          (d/label {:class-name form/field}
                   (d/span {:class-name (css :font-bold)} label)
                   (d/input {:type "number" :min 0 :step "any" :placeholder placeholder
                             :class-name form/input
                             :disabled disabled? :value value
                             :on-change #(on-change (.. % -target -value))}))
          children))

(defnc AnteForm [{:keys [value big-blind-ante? disabled? on-change on-mode-change]}]
  (let [id (useId)]
    (d/form {:class-name (css :flex :flex-col :justify-between :gap-2 :min-w-0 :w-full
                              :rounded-lg :bg-gray :text-white :p-2 [:narrow :p-3]
                              {:container-type "inline-size"})
             :on-submit #(.preventDefault %)
             :title (when disabled? "Antes are posted preflop")}
      (d/div {:class-name (css :flex :items-center :gap-2 :whitespace-nowrap
                               {:min-height "1.5rem"}
                               ["@container (max-width: 7rem)" :gap-0.5])}
        (d/label {:html-for id :class-name (css :font-bold)} "Ante")
        (d/label {:class-name (css :inline-flex :items-center :gap-1 :text-sm
                                   ["@container (max-width: 7rem)"
                                    {:gap "0.125rem" :font-size "0.625rem" :letter-spacing "-0.02em"}])}
          (d/input {:type "checkbox" :class-name (css :accent-charcoal
                                                      ["@container (max-width: 7rem)"
                                                       {:width "0.6875rem" :height "0.6875rem"}])
                    :checked big-blind-ante? :disabled disabled?
                    :on-change #(on-mode-change (.. % -target -checked))})
          "BB only"))
      (d/input {:id id :type "number" :min 0 :step "any" :placeholder "0"
                :class-name form/input :disabled disabled? :value value
                :on-change #(on-change (.. % -target -value))}))))
