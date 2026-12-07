(ns app.components.amountform
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.formstyle :as form]))

(defnc AmountForm [{:keys [label value placeholder on-change]}]
  (d/form {:class-name form/panel :on-submit #(.preventDefault %)}
          (d/label {:class-name form/field}
                   (d/span {:class-name (css :font-bold)} label)
                   (d/input {:type "number" :min 0 :step "any" :placeholder placeholder
                             :class-name form/input
                             :value value :on-change #(on-change (.. % -target -value))}))))
