(ns app.components.portraitpokertable
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.cards :refer [card-img]]
            [app.components.pokerseat :refer [PokerSeat]]
            [app.components.felt :as felt :refer [Felt]]
            [app.theme :as theme]
            [app.utils.tablelogic :refer [stack-chips]]))

(defnc PortraitSeat [{:keys [active title folded stack dealer]}]
  (d/div {:class-name (css :absolute
                           {:transform "translate(-50%, -50%)"
                            :left "calc(50% + var(--rail-x) * var(--felt-length) + var(--normal-x) * var(--seat-offset))"
                            :top "calc(50% + var(--rail-y) * var(--felt-length) + var(--normal-y) * var(--seat-offset))"
                            :width "16%"})}
    ($ PokerSeat {:active active :title title :fold folded :stack stack})
    (when dealer
      (d/span {:class-name (css :absolute :top-0 :right-0 :grid {:place-items "center"} :bg-white
                                :border :border-charcoal :text-charcoal :font-bold :leading-none
                                {:width "32%" :aspect-ratio "1" :border-radius "50%" :font-size "3.2cqw"})
               :aria-label "Dealer" :title "Dealer"} "D"))))

(defnc Bet [{:keys [amount pot]}]
  (when (pos? amount)
    (let [chips (stack-chips (* 2 amount))
          layer-step (min 6 (/ 50 (max 1 (dec (count chips)))))]
      (d/div {:class-name (css :flex :items-center :whitespace-nowrap
                               {:flex-direction "var(--bet-direction, row)" :gap "var(--bet-gap, 0.15em)"
                                :font-size "clamp(0.625rem, 2.9cqw, 0.8125rem)"}
                               ["@container poker-table (max-width: 18rem)" {:font-size "0.6rem"}])}
        (d/span {:class-name (css :relative {:width "var(--chip-width, 1.7em)" :height "1.65em"})
                 :aria-hidden true}
          (for [[color layer] chips]
            (d/img {:key layer :alt "" :src (str "./" (name color) "Chip.svg") :class-name (css :absolute :w-full)
                    :style {:bottom (str (* layer layer-step) "%")}})))
        (d/span {:class-name (css :bg-charcoal :text-white
                                  {:padding "0.09em 0.25em" :border-radius "0.3em" :line-height "1.3"})} (when pot "Pot ") (str amount "BB"))))))

(defn- seat-position [i n]
  (let [radius (/ (- felt/table-height felt/rail-width) 2)
        half-straight (/ (- felt/table-width felt/table-height) 2)
        half-perimeter (+ (* 2 half-straight) (* js/Math.PI radius))
        phase (mod (- (/ (+ i 2.5) n) 0.25) 1)
        side (if (< phase 0.5) 1 -1)
        distance (* 2 half-perimeter (min phase (- 1 phase)))
        angle (max 0 (min js/Math.PI (/ (- distance half-straight) radius)))
        normal-x (* side (js/Math.sin angle))
        normal-y (- (js/Math.cos angle))
        center-x (* side (min distance half-straight (- half-perimeter distance)))
        along (/ (+ center-x (* radius normal-x)) felt/table-width)
        bet-y (* along 0.8)]
    {:--rail-x (/ (* -1 radius normal-y) felt/table-width)
     :--rail-y along
     :--normal-x (- normal-y)
     :--normal-y normal-x
     :--bet-y (if (> phase 0.5) (min -0.105 bet-y) (max 0.105 bet-y))}))

(defnc PortraitPokerTable [{:keys [seats cards active-seat bets stacks folds]}]
  (let [n (count seats)
        button (if (= n 2) :SB :BTN)]
    (d/div {:class-name (css :w-full :border :border-charcoal :rounded-xl
                             {:container "poker-table / inline-size"
                              :box-shadow "0 4px 6px -1px rgb(0 0 0 / 10%)"})}
      (d/div {:class-name (css :relative
                               {:--felt-length "145cqw" :--seat-offset "9cqw"
                                :aspect-ratio "100 / 183"})}
        ($ Felt {:class-name (css :absolute
                                 {:left "50%" :top "50%" :width "var(--felt-length)"
                                  :transform "translate(-50%, -50%) rotate(90deg)"
                                  :filter "drop-shadow(1px 2px 2px rgb(0 0 0 / 22%))"})
                 :width felt/table-width :height felt/table-height
                 :fill (theme/color :green) :border (theme/color :charcoal) :border-width felt/rail-width})
        (d/div {:class-name (css :absolute :flex :flex-col :items-center
                                 {:left "50%" :top "50%" :width "35%" :transform "translate(-50%, -50%)"})}
          (when (seq cards)
            (d/div {:class-name (css :flex :justify-center :w-full
                                     ["& > div" {:width "20%"}]
                                     ["& > div > div" {:margin "0.35cqw"}])}
              (for [card cards]
                (d/div {:key card} (card-img card)))))
          ($ Bet {:amount (apply + (vals bets)) :pot true}))
        (map-indexed
          (fn [i seat]
            (d/div {:key (name seat) :style (seat-position i n)}
              ($ PortraitSeat {:title (name seat) :active (= active-seat seat)
                            :stack (get stacks seat) :folded (contains? folds seat)
                            :dealer (= seat button)})
              (when (pos? (get bets seat))
                (d/div {:class-name (css :absolute
                                         {:transform "translate(-50%, -50%)" :--chip-width "1.4em"
                                          :left "calc(50% + var(--rail-x) * var(--felt-length) * 0.57)"
                                          :top "calc(50% + var(--bet-y) * var(--felt-length))"
                                          :--bet-direction "column" :--bet-gap "0"}
                                         ["@container poker-table (max-width: 18rem)" {:--chip-width "1.2em"}])}
                  ($ Bet {:amount (get bets seat)})))))
          seats)))))
