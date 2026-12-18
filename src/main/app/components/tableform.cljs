(ns app.components.tableform
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.forms :as form]))

(defnc TableForm [{:keys [size on-change]}]
  (d/form {:class-name form/panel :on-submit #(.preventDefault %)}
    (d/label {:class-name form/field}
      (d/span {:class-name (css :font-bold)} "Table Size")
      (d/input {:type "number" :min 2 :max 10 :class form/number-input
                :value size :on-change #(on-change (.. % -target -value))}))))
