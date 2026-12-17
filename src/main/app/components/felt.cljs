(ns app.components.felt
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.cards :refer [card-img]]
            [app.utils.tablelogic :refer [stack-chips]]))

(def table-width 700)
(def table-height 300)
(def rail-width 10)

(defnc Felt [{:keys [fill border border-width width height class-name]}]
  (let [inset (/ border-width 2)
        diameter (- height border-width)]
    (d/svg {:width "100%" :viewBox (str "0 0 " width " " height)
            :fill "none" :aria-hidden true
            :class-name (or class-name (css {:padding "7%" :filter "drop-shadow(2px 2px 2px rgba(0,0,0,0.2))"}))}
      (d/rect {:x inset :y inset :width (- width border-width) :height diameter
               :rx (/ diameter 2) :ry (/ diameter 2) :stroke-width border-width
               :fill fill :stroke border}))))

(defnc Bet [{:keys [amount pot]}]
  (when (pos? amount)
    (let [chips (stack-chips (* 2 amount))
          layer-step (min 6 (/ 50 (max 1 (dec (count chips)))))]
      (d/div {:role (when pot "group") :aria-label (when pot (str "Pot " amount "BB"))
              :class-name (str (css :flex :items-center :whitespace-nowrap
                                    {:font-size "clamp(0.5625rem, 2.55cqw, 0.71875rem)"}
                                    ["@container poker-table (max-width: 18rem)" {:font-size "0.53125rem"}])
                               " " (if pot (css {:gap "0.35em"}) (css :flex-col {:gap "0.25em"})))}
        (d/span {:class-name (css :relative {:width "1.4em" :height "1.5em"}
                                  ["@container poker-table (max-width: 18rem)" {:width "1.2em"}])
                 :aria-hidden true}
          (for [[color layer] chips]
            (d/img {:key layer :alt "" :src (str "./" (name color) "Chip.svg") :class-name (css :absolute :w-full)
                    :style {:bottom (str (* layer layer-step) "%")}})))
        (d/span {:class-name (css :bg-charcoal :text-white
                                  {:padding "0.09em 0.25em" :border-radius "0.3em" :line-height "1.3"})}
          (str amount "BB"))))))

(defnc BoardAndPot [{:keys [cards collected-pot]}]
  (d/div {:class-name (css :absolute :flex :flex-col :items-center
                           {:left "50%" :top "50%" :width "35%" :transform "translate(-50%, -50%)"
                            :gap "clamp(0.5rem, 2.4cqw, 0.7rem)"})}
    (when (seq cards)
      (d/div {:role "group" :aria-label "Board"
              :class-name (css :flex :justify-center :w-full
                               ["& > div" {:width "20%"}]
                               ["& > div > div" {:margin "0.35cqw"}])}
        (for [card cards]
          (d/div {:key card} (card-img card)))))
    ($ Bet {:amount collected-pot :pot true})))
