(ns app.components.tableform
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.formstyle :as form]))

(defnc TableForm [{:keys [size set-size! on-submit]}]
  (d/form {:class-name form/panel
           :on-submit (fn [event]
                        (.preventDefault event)
                        (when on-submit (on-submit size)))}
          (d/label {:class-name form/field}
                   (d/span {:class-name (css :font-bold)} "Table Size")
                   (d/input {:type "number" :min 2 :max 10
                             :class-name form/input
                             :value size :on-change #(set-size! (.. % -target -value))}))))
