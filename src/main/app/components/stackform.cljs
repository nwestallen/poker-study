(ns app.components.stackform
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.formstyle :as form]))

(defnc StackForm [{:keys [stack set-stack!]}]
  (d/form {:class-name form/panel :on-submit #(.preventDefault %)}
          (d/label {:class-name form/field}
                   (d/span {:class-name (css :font-bold)} "Stack Size")
                   (d/input {:type "number" :min 1
                             :class-name form/input
                             :value stack :on-change #(set-stack! (.. % -target -value))}))))
