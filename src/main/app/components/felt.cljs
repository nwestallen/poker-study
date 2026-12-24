(ns app.components.felt
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.cards :refer [card-img]]
            [app.styles.theme :as theme]
            [app.utils.tablelogic :refer [stack-chips]]))

(def table-width 700)
(def table-height 300)
(def rail-width 10)

(defnc Felt [{:keys [class-name]}]
  (let [inset (/ rail-width 2)
        diameter (- table-height rail-width)]
    (d/svg {:width "100%" :viewBox (str "0 0 " table-width " " table-height)
            :fill "none" :aria-hidden true
            :class-name (or class-name (css :drop-shadow {:padding "7%"}))}
      (d/rect {:x inset :y inset :width (- table-width rail-width) :height diameter
               :rx (/ diameter 2) :ry (/ diameter 2) :stroke-width rail-width
               :fill (theme/color :green) :stroke (theme/color :charcoal)}))))

(defnc Bet [{:keys [amount pot]}]
  (when (pos? amount)
    (let [chips (stack-chips (* 2 amount))
          layer-step (min 6 (/ 50 (max 1 (dec (count chips)))))]
      (d/div {:role (when pot "group") :aria-label (when pot (str "Pot " amount "BB"))
              :class [(css :flex :items-center :whitespace-nowrap
                           {:font-size "clamp(0.5625rem, 2.55cqw, 0.71875rem)"}
                           ["@container poker-table (max-width: 18rem)" {:font-size "0.53125rem"}])
                      (if pot (css {:gap "0.35em"}) (css :flex-col {:gap "0.25em"}))]}
        (d/span {:class-name (css :relative {:width "1.4em" :height "1.5em"}
                                  ["@container poker-table (max-width: 18rem)" {:width "1.2em"}])
                 :aria-hidden true}
          (for [[color layer] chips]
            (d/img {:key layer :alt "" :src (str "./" (name color) "Chip.svg") :class-name (css :absolute :w-full)
                    :style {:bottom (str (* layer layer-step) "%")}})))
        (d/span {:class-name (css :bg-charcoal :text-white
                                  {:padding "0.09em 0.25em" :border-radius "0.3em" :line-height "1.3"})}
          (str amount "BB"))))))

(defnc TableCenter [{:keys [children]}]
  (d/div {:class-name (css :absolute :left-1of2 :top-1of2 :-translate-1of2 :flex :flex-col :items-center
                           {:width "35%" :gap "clamp(0.5rem, 2.4cqw, 0.7rem)"})}
    children))

(defnc Board [{:keys [cards]}]
  (d/div {:role "group" :aria-label "Board"
          :class-name (css :flex :justify-center :w-full)}
    (for [card cards]
      (d/div {:key card :class-name (css :w-1of5 {:padding "0.35cqw"})}
        (card-img card)))))

(defnc BoardAndPot [{:keys [cards collected-pot]}]
  ($ TableCenter
    (when (seq cards) ($ Board {:cards cards}))
    ($ Bet {:amount collected-pot :pot true})))
