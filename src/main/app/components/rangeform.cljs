(ns app.components.rangeform
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.actions :as action-spec]
            [app.utils.strategy :as strategy]
            ["react-dom/client" :as rdom]))

(defnc RangeForm [{:keys [on-submit]}]
  (let [[state set-state] (hooks/use-state (assoc (zipmap strategy/actions (repeat "")) :suited? true))]
  (d/form {:class-name (css :text-white :text-shadow-sm :h-fit :w-full :rounded-lg :mb-2 :p-2 :bg-gray :shadow-xl) :on-submit #(do (.preventDefault %) (.log js/console (prn-str state)) (on-submit state))}
          (d/h3 {:class-name (css :font-bold :text-shadow-md)} "Solver Range Input")
          (for [a strategy/actions]
            (d/div {:key (name a)}
                   (d/p {:class-name (css :w-fit :p-1 :rounded-md :text-xs :my-1 :shadow-sm)
                         :style {:background (action-spec/css-var a)}}
                        (str (action-spec/label a) " Range"))
                   (d/input {:type "text" :class-name (css :text-black {:box-shadow "inset 0 0 3px black"} :rounded-sm {:width "98%"}) :value (get state a) :on-change (fn [e] (set-state (assoc state a e.target.value)))})))
    (d/div {:class-name (css :flex :flex-row)}
          (d/input {:type "submit" :value "Submit" :class-name (css :rounded-md :font-bold :bg-charcoal :text-white :text-sm :py-1 :px-2 :mt-2 [:hover :bg-slate :cursor-pointer])})
    (d/div {:class-name (css :mt-3 :ml-3)} "by-suit?" (d/input {:type "checkbox" :class-name (css :mx-1) :checked (:suited? state) :on-change #(set-state (assoc state :suited? (not (:suited? state))))})))
    ))
  )
