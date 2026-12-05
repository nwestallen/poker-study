(ns app.components.actionform
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.formstyle :as form]))

(defnc ActionForm [{:keys [on-submit actions set-actions!]}]
  (d/form {:class-name (str form/panel " " (css [:desktop :my-3]))
           :on-submit #(do (.preventDefault %) (on-submit actions))}
          (d/label {:class-name form/field}
                   (d/span {:class-name (css :font-bold)} "Action Sequence Input")
                   (d/input {:type "text" :class-name form/input
                             :value actions :on-change #(set-actions! (.. % -target -value))}))
          (d/input {:type "submit" :value "Submit" :class-name form/submit})))
