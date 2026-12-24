(ns app.components.holdingpicker
  (:require [clojure.string :as str]
            [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [helix.hooks :as hooks]
            [shadow.css :refer [css]]
            [app.components.cardchart :refer [CardChart]]
            [app.components.cards :refer [card-img]]
            [app.utils.equity.input :as input]
            [app.utils.hand :as hand]
            [app.utils.range :as ranges]
            [app.utils.strategy :as strategy]))

(defn- choice [label selected? on-click]
  (d/button {:key label :type "button" :aria-pressed selected? :on-click on-click
             :class [(css :rounded-md :font-semibold :text-sm :py-1.5 :px-3 :cursor-pointer
                          [:narrow :min-h-10])
                     (if selected? (css :bg-charcoal :text-white)
                         (css :bg-gray-100 [:hover :bg-gray-200]))]}
    label))

(defnc CardPicker [{:keys [cards blocked limit on-change]}]
  (let [selected (set cards)
        full? (>= (count cards) limit)]
    (d/div {:role "group" :aria-label "Available cards"
            :class-name (css :grid :gap-2 :container-inline)}
      (for [suit ["s" "h" "c" "d"]]
        (d/div {:key suit
                :class-name (css :grid :gap-1 {:grid-template-columns "repeat(13, minmax(0, 1fr))"}
                                 ["@container (max-width: 25rem)" :grid-cols-7])}
          (for [rank (reverse hand/ranks)
                :let [card (str rank suit)
                      picked? (contains? selected card)]]
            (d/button {:key card :type "button" :title card :aria-pressed picked?
                       :class [(css :rounded [:enabled-hover :cursor-pointer :outline :outline-2 :outline-charcoal])
                               (cond
                                 picked? (css :outline :outline-2 :outline-blue)
                                 (blocked card) (css :opacity-25)
                                 full? (css :opacity-50))]
                       :disabled (and (not picked?) (or full? (contains? blocked card)))
                       :on-click #(on-change (str/join (if picked? (remove #{card} cards) (conj cards card))))}
              (card-img card))))))))

(defnc RangePicker [{:keys [weights blocked on-change]}]
  (let [[pct set-pct!] (hooks/use-state 100)
        grid (hooks/use-memo [weights]
               (strategy/to-grid (update-vals weights #(hash-map :call %))))
        combos (strategy/round-two (transduce (map :weight) + (ranges/combos weights blocked)))
        paint! #(on-change (input/range-text (input/paint weights % pct)))]
    (d/div {:class-name (css :grid :gap-3)}
      (d/div {:class-name (css :flex :justify-between :items-center :gap-3 :text-sm)}
        (d/span (str combos (if (= combos 1) " combo" " combos")))
        (d/label {:class-name (css :flex :items-center :gap-2 :font-semibold)}
          "Weight"
          (d/select {:class-name (css :border :border-gray-300 :rounded-md :px-2 :py-1 :bg-white)
                     :value pct :on-change #(set-pct! (js/Number (.. % -target -value)))}
            (for [weight [100 75 50 25]]
              (d/option {:key weight :value weight} (str weight "%"))))))
      (d/div {:class-name (css :w-full :min-w-0 :aspect-square)}
        ($ CardChart {:strategy grid :on-paint paint!})))))

(defnc HoldingPicker [{:keys [seats hands board target mode on-select on-mode on-change]}]
  (let [board? (= target :board)
        value (if board? board (hands target))
        cards (if (vector? value) value [])
        limit (if board? 5 2)
        blocked (into (if board? #{} (set board))
                      (mapcat identity (filter vector? (vals (dissoc hands target)))))]
    (d/section {:aria-label "Hand and board selection"
                :class-name (css :grid :gap-4 :p-4 :min-w-0 :rounded-xl :border :border-gray-300 :shadow-sm
                                 [:narrow :p-2 :gap-3])}
      (d/div {:role "group" :aria-label "Edit position"
              :class-name (css :flex :flex-wrap :gap-1 :pb-3 :border-b :border-gray-200)}
        (for [seat (conj seats :board)]
          (choice (if (= seat :board) "Board" (name seat)) (= target seat) #(on-select seat))))
      (d/div {:class-name (css :flex :items-center :justify-between :gap-2)}
        (if board?
          (d/h3 {:class-name (css :font-bold)} "Board")
          (d/div {:role "group" :aria-label "Holding type" :class-name (css :flex :gap-1)}
            (choice "Cards" (= :cards mode) #(on-mode :cards))
            (choice "Range" (= :range mode) #(on-mode :range))))
        (when (= mode :cards)
          (d/span {:class-name (css :ml-auto :text-sm :text-slate)}
            (str (count cards) " / " limit)))
        (d/button {:type "button" :class-name (css :text-sm :font-semibold :px-2 :py-1.5 :rounded-md
                                                   [:hover :cursor-pointer :bg-gray-100])
                   :on-click #(on-change "")}
          "Clear"))
      (if (= :range mode)
        ($ RangePicker {:weights (if (map? value) value {}) :blocked blocked :on-change on-change})
        ($ CardPicker {:cards cards :blocked blocked :limit limit :on-change on-change})))))
