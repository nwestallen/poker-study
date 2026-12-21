(ns app.components.rangebreakdown
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [helix.hooks :as hooks]
            [shadow.css :refer [css]]
            [app.components.actionbar :refer [MixBar]]
            [app.components.cards :refer [card-text]]
            [app.styles.actions :as action-spec]
            [app.styles.forms :as form]
            [app.utils.range :as ranges]
            [app.utils.strategy :refer [actions round-two]]))

(def ^:private made-hands
  [[:straight-flush "Straight flush"]
   [:quads "Quads"]
   [:full-house "Full house"]
   [:flush "Flush"]
   [:straight "Straight"]
   [:set "Set"]
   [:trips "Trips"]
   [:two-pair "Two pair"]
   [:overpair "Overpair"]
   [:top-pair "Top pair"]
   [:second-pair "Second pair"]
   [:third-pair "Third pair"]
   [:fourth-pair "Fourth pair"]
   [:fifth-pair "Fifth pair"]
   [:underpair "Underpair"]
   [:board-pair "Board pair"]
   [:ace-high "Ace high"]
   [:king-high "King high"]
   [:no-made-hand "No made hand"]])

(def ^:private draws
  [[:combo-draw "Combo draw"]
   [:nut-flush-draw "Nut flush draw"]
   [:flush-draw "Flush draw"]
   [:open-ended "OESD"]
   [:gutshot "Gutshot"]
   [:backdoor-flush-draw-2 "BDFD 2 cards"]
   [:backdoor-flush-draw-1 "BDFD 1 card"]
   [:no-draw "No draw"]])

(defn- format-combos [n]
  (if (< n 0.01) "<0.01" (round-two n)))

(defnc ActionFilters [{:keys [mix selected on-change]}]
  (d/div {:role "group" :aria-label "Filter by action" :class-name (css :grid :grid-cols-4 :gap-1)}
    (for [action actions
          :let [selected? (= selected action)]]
      (d/button {:key (name action) :type "button" :aria-pressed selected?
                 :disabled (not (pos? (get mix action 0)))
                 :title (when selected? "Show all actions")
                 :on-click #(on-change (when-not selected? action))
                 :class [(css :flex :items-center :justify-center :gap-1 :h-8 :border :rounded-md :font-semibold
                              [:narrow :h-10] [:enabled-hover :cursor-pointer :border-charcoal]
                              [:disabled :opacity-50] [:focus-visible :outline :outline-2 :outline-charcoal])
                         (if selected? (css :bg-charcoal :border-charcoal :text-white) (css :border-gray-300))]}
        (d/span {:class [(css :w-3 :h-3 :rounded-full) (action-spec/bg-class action)]})
        (action-spec/label action)))))

(defnc CategoryRow [{:keys [label stats]}]
  (let [{:keys [combos pct mix]} stats]
    (d/tr {:class-name (css :relative [:hover :bg-gray-100])}
      (d/th {:scope "row" :class-name (css :text-left :font-normal :align-top :pt-1)} label)
      (d/td {:class-name (css :align-top :pt-1)} (format-combos combos))
      (d/td {:class-name (css :pt-1 :pl-3 ["@container (max-width: 22rem)" :pb-3])}
        (d/div {:class-name (css :flex :justify-end :items-center :gap-2)}
          (d/div {:class-name (css :grow :h-3 :rounded-sm :overflow-hidden :bg-gray-200
                                   ["@container (max-width: 22rem)" :absolute :left-0 :right-0 :bottom-0 :h-2])}
            (d/div {:class-name (css :h-full) :style {:width (str pct "%")}}
              ($ MixBar {:mix mix :class-name (css :h-full)})))
          (d/span {:class-name (css :w-14 :font-medium)}
            (if (< pct 0.1) "<0.1%" (str (.toFixed pct 1) "%"))))))))

(defnc CategoryTable [{:keys [title categories groups total]}]
  (let [[order set-order!] (hooks/use-state :none)
        [arrow next-order] (case order
                             :none ["↕" :descending]
                             :descending ["↓" :ascending]
                             :ascending ["↑" :none])
        rows (filter #(contains? groups (first %)) categories)
        ordered (if (= order :none)
                  rows
                  (sort-by (comp :combos groups first) (if (= order :descending) > <) rows))]
    (d/table {:aria-label title :class-name (css :w-full :text-right {:table-layout "fixed"})}
      (d/thead
        (d/tr {:class-name (css :border-b :border-gray-300)}
          (d/th {:scope "col" :class-name (css :text-left :pb-1 {:width "8em"}
                                              ["@container (max-width: 22rem)" :w-auto])} title)
          (d/th {:scope "col" :aria-sort (name order) :class-name (css :pb-1 {:width "5.5em"})}
            (d/button {:type "button" :on-click #(set-order! next-order)
                       :class-name (css :flex :w-full :items-center :justify-end :gap-1 :rounded :font-bold
                                        [:hover :bg-gray-100 :cursor-pointer])}
              "Combos" (d/span {:aria-hidden true} arrow)))
          (d/th {:scope "col" :class-name (css :pb-1 ["@container (max-width: 22rem)" :w-24])}
            "Range share")))
      (d/tbody
        (for [[category label] ordered]
          ($ CategoryRow {:key (name category) :label label :stats (groups category)})))
      (d/tfoot {:class-name (css :border-t :border-gray-300 :font-bold)}
        (d/tr
          (d/th {:scope "row" :class-name (css :text-left :pt-1)} "Total")
          (d/td {:class-name (css :pt-1)} (format-combos total))
          (d/td {:class-name (css :pt-1)} "100%"))))))

(defnc RangeBreakdown [{:keys [strategy board]}]
  (let [[rows set-rows!] (hooks/use-state nil)
        [action set-action!] (hooks/use-state nil)
        full (hooks/use-memo [rows] (when rows (ranges/summary rows)))
        summary (hooks/use-memo [rows full action]
                  (if action (ranges/summary (ranges/action-rows rows action)) full))
        panel (hooks/use-ref nil)
        ready? (<= 3 (count board) 5)
        combos (:combos summary 0)]
    (hooks/use-layout-effect
     [rows]
     (when rows (.scrollIntoView @panel #js {:block "nearest"}))
     js/undefined)
    (d/section {:aria-label "Range breakdown" :ref panel
                :class-name (css :grid :container-inline :gap-3 :p-3 :rounded-lg :border :border-gray-300 :shadow-sm
                                 :text-charcoal :text-sm {:font-variant-numeric "tabular-nums"}
                                 [:narrow :px-2])}
      (d/div {:class-name (css :flex :items-center :justify-between :gap-1)}
        (d/div {:class-name (css :flex :items-center :flex-wrap :gap-x-2)}
          (if ready?
            (d/span {:class-name (css :flex :gap-1 :font-bold :text-base
                                      ["@container (max-width: 20rem)" :text-sm :gap-0.5])}
              (map card-text board))
            (d/span "Flop required"))
          (when (pos? combos)
            (d/span (format-combos combos) (if (= 1 combos) " combo" " combos"))))
        (d/button {:type "button"
                   :class [form/button (css :flex-none [:disabled :opacity-50 :cursor-not-allowed]
                                            ["@container (max-width: 19rem)" :text-sm])]
                   :disabled (not ready?) :aria-expanded (some? rows)
                   :on-click #(do (set-action! nil)
                                  (set-rows! (when-not rows (ranges/analyze strategy board))))}
          (if rows "Hide summary" "Analyze range")))
      (when summary
        (if (zero? combos)
          (d/p {:role "status"} "No combinations on this board.")
          (d/div {:class-name (css :grid :gap-2 ["@container (max-width: 19rem)" :text-xs])}
            ($ ActionFilters {:mix (:mix full) :selected action :on-change set-action!})
            ($ CategoryTable {:title "Made hands" :categories made-hands :groups (:made-hands summary) :total combos})
            ($ CategoryTable {:title "Draws" :categories draws :groups (:draws summary) :total combos})))))))
