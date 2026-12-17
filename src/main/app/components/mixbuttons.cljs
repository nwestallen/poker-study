(ns app.components.mixbuttons
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [clojure.string :as str]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.actionpie :refer [ActionPie]]
            [app.styles.actions :as action-spec]
            [app.utils.strategy :as strategy]))

(defn- toggle-action
  "Toggle an action in the selection, keeping one to two selected:
  the only checked box can't be unchecked, a third can't be checked."
  [selected a]
  (cond
    (some #{a} selected) (if (> (count selected) 1)
                            (filterv (complement #{a}) selected)
                            selected)
    (< (count selected) 2) (conj selected a)
    :else selected))

(def ^:private box-style
  (css :w-9 :h-9 :rounded-lg :border-0 :shadow-sm
       {:appearance "none"
        :-webkit-appearance "none"
        :cursor "pointer"}
       ["&:checked" :border
        {:border-color "rgb(255 255 255 / 50%)"
         :background-image "url(../checkmark.svg)"
         :background-position "center"
         :background-repeat "no-repeat"
         :background-size "1.5rem 1.5rem"}]
       [:narrow :w-8 :h-8 :rounded-md]
       ["&:focus-visible" {:outline "2px solid white" :outline-offset "2px"}]))

(defnc ActionChecks [{:keys [selected set-selected!]}]
  (d/div {:class-name (css :flex :items-center :justify-evenly
                           [:narrow :grid :gap-1
                            {:grid-template-columns "repeat(auto-fit, minmax(min(100%, 2.5rem), 1fr))"}])}
         (for [a strategy/actions]
           (d/label {:key (name a) :class-name (css :flex :flex-col :items-center :gap-1 :cursor-pointer
                                                    [:narrow {:min-height "2.75rem"}])}
                    (d/input {:type "checkbox" :checked (boolean (some #{a} selected))
                              :on-change #(set-selected! (fn [sel] (toggle-action sel a)))
                              :class-name (str box-style " " (action-spec/bg-class a))})
                    (d/span {:class-name (css :text-xs :font-bold :text-white)}
                            (action-spec/label a))))))

(def ^:private pie-splits
  [[100 0] [83 17] [75 25] [67 33] [50 50] [33 67] [25 75] [17 83] [0 100]])

(defn- mix-pie [set-mix! m]
  (let [label (str/join ", " (for [a strategy/actions :when (pos? (get m a))]
                               (str (get m a) "% " (action-spec/label a))))]
    (d/button {:key (pr-str m) :type "button" :aria-label label :title label
               :class-name (css :m-2 {:width "20%"}
                                [:narrow :m-0 :justify-self-center :w-full :rounded-full {:padding "0.2rem"}
                                 ["&:only-child" {:grid-column "1 / -1" :max-width "3rem"}]])
               :on-click #(set-mix! m)}
              ($ ActionPie {:actions m}))))

(defnc MixButtons [{:keys [set-mix!]}]
  (let [[selected set-selected!] (hooks/use-state [:raise :fold])
        [frst lst] (filter (set selected) strategy/actions)
        zero-mix (zipmap strategy/actions (repeat 0))
        mixes (if lst
                (map (fn [[p q]] (assoc zero-mix frst p lst q)) pie-splits)
                [(assoc zero-mix frst 100)])]
    (d/div {:class-name (css :flex :flex-wrap :my-2 :p-1 :w-full :rounded-xl :shadow-md :justify-evenly :bg-gray
                             [:narrow :block :my-0 :min-w-0 :p-3 :rounded-lg :shadow-none
                              {:container-type "inline-size"}])}
           (d/div {:class-name (css :my-2 :w-full [:narrow :my-0])}
                  ($ ActionChecks {:selected selected :set-selected! set-selected!}))
           (d/div {:class-name (css {:display "contents"}
                                    [:narrow :grid :justify-around :gap-1 :mx-auto :mt-3
                                     {:grid-template-columns "repeat(3, minmax(0, 3rem))" :max-width "17rem"}]
                                    ["@container (min-width: 27rem)"
                                     {:grid-template-columns "repeat(9, minmax(0, 3rem))" :max-width "none"}])}
                  (map (partial mix-pie set-mix!) mixes)))))
