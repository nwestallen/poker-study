(ns app.components.stackform
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]))

(defnc StackForm [{:keys [stack set-stack!]}]
  (d/form {:class-name (css :text-white :text-shadow-md :h-fit :w-full :rounded-lg :p-2 :bg-gray) :on-submit #(.preventDefault %)}
          (d/h3 {:class-name (css :font-bold :mb-2)} "Stack Size")
          (d/div (d/input {:type "number" :min 1 :class-name (css :text-black {:box-shadow "inset 0 0 3px black"} {:width "98%"} :text-center) :value stack :on-change (fn [e] (set-stack! e.target.value))}))
   )
  )
