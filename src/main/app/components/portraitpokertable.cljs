(ns app.components.portraitpokertable
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.felt :as felt :refer [Felt]]))

(def ^:private seat-style
  (css :absolute [:focus-within {:z-index 1}]
       {:transform "translate(-50%, -50%)"
        :left "calc(50% + var(--rail-x) * var(--felt-length) + var(--normal-x) * var(--seat-offset))"
        :top "calc(50% + var(--rail-y) * var(--felt-length) + var(--normal-y) * var(--seat-offset))"
        :width "16%"}))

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

(defnc PortraitPokerTable [{:keys [seats board]}]
  (let [n (count seats)]
    (d/div {:class-name (css :w-full {:container "poker-table / inline-size"})}
      (d/div {:class-name (css :relative
                               {:--felt-length "145cqw" :--seat-offset "9cqw"
                                :aspect-ratio "100 / 183"})}
        ($ Felt {:class-name (css :absolute
                                 {:left "50%" :top "50%" :width "var(--felt-length)"
                                  :transform "translate(-50%, -50%) rotate(90deg)"
                                  :filter "drop-shadow(1px 2px 2px rgb(0 0 0 / 22%))"})})
        board
        (map-indexed
          (fn [i {:keys [id player bet]}]
            (d/div {:key id :style (seat-position i n)}
              (d/div {:class-name seat-style} player)
              (when bet
                (d/div {:class-name (css :absolute
                                         {:transform "translate(-50%, -50%)"
                                          :left "calc(50% + var(--rail-x) * var(--felt-length) * 0.57)"
                                          :top "calc(50% + var(--bet-y) * var(--felt-length))"})}
                  bet))))
          seats)))))
