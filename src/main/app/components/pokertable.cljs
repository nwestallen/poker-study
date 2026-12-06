(ns app.components.pokertable
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.breakpoints :as breakpoints]
            [app.components.cards :refer [card-img]]
            [app.components.felt :as felt :refer [Felt]]
            [app.components.portraitpokertable :refer [PortraitPokerTable]]
            [app.components.pokerseat :refer [PokerSeat]]
            [app.theme :as theme]
            [app.utils.tablelogic :refer [stack-chips derive-table-state]]))


(def chip-pos
  [
   (css :absolute {:bottom "0%"})
   (css :absolute {:bottom "7%"})
   (css :absolute {:bottom "14%"})
   (css :absolute {:bottom "21%"})
   (css :absolute {:bottom "28%"})
   (css :absolute {:bottom "35%"})
   (css :absolute {:bottom "42%"})
   (css :absolute {:bottom "49%"})
   (css :absolute {:bottom "56%"})
   (css :absolute {:bottom "63%"})
   (css :absolute {:bottom "70%"})
   (css :absolute {:bottom "77%"})
   (css :absolute {:bottom "84%"})
   (css :absolute {:bottom "91%"})
   (css :absolute {:bottom "98%"})
   (css :absolute {:bottom "105%"})
   ])

(def chip-img
  {
   :Black "./BlackChip.svg"
   :Green "./GreenChip.svg"
   :Red "./RedChip.svg"
   :Blue "./BlueChip.svg"
   })

(def ^:private ring-cx (/ felt/table-width 2))
(def ^:private ring-cy (/ felt/table-height 2))
(def ^:private ring-a 348)
(def ^:private ring-b 152)
(def ^:private ring-exp 1.15)
(def ^:private ring-exp-y 0.4)
(def ^:private bottom-y 289)
(def ^:private bottom-cos -0.45)
(def ^:private bet-k 0.62)
(def ^:private tau (* 2 js/Math.PI))

(defn- ->pct
  "Felt-unit point [x y] -> container {:left :top} as percent strings."
  [[x y]]
  {:left (str (* 100 (/ x felt/table-width)) "%")
   :top  (str (* 100 (/ y felt/table-height)) "%")})

(defn- spow
  "Signed power: keeps the sign of `t` while raising its magnitude to `e`."
  [t e]
  (* (js/Math.sign t) (js/Math.pow (js/Math.abs t) e)))

(defn- seat-point
  "Felt-unit [x y] for seat at vector index `i` of `n` total seats, computed in
   the felt's 700x300 frame (aspect-correct), ready for `->pct`.

   Seats sit at even angular steps clockwise from top-center on a Lamé curve
   (generalized ellipse) sized by half-extents `ring-a`/`ring-b`. Its shape
   exponent is split per axis — legal because x depends only on sin θ and y only
   on cos θ, so the axes are independent (1.0 on an axis = a plain ellipse there):
   - `ring-exp` (horizontal) > 1 compresses the diagonal seats toward the
     top/bottom centers, evening their spacing instead of bunching them into the
     felt's rounded corners (which a < 1, bulged-arch value did).
   - `ring-exp-y` (vertical) < 1 lifts the top row clear of the felt; it helps
     small seat counts most, where the top pair lands at a wider angle / smaller
     cos θ and so sits deeper on the arch. The two combine: pulling a top seat
     inward moves it over the felt's higher straight edge, costing clearance,
     which the vertical lift pays back. Tune them together, not in isolation.
   Seats whose cos θ is below `bottom-cos` snap onto a flat bottom rail at `bottom-y`
   so the bottom row is level. The phase keeps the top-center clear (board area)
   with the blinds straddling it: slot 0 sits just clockwise of top-center, so
   the passed action-ordered seats land in the same orientation as the original
   hand-placed 9-max layout."
  [i n]
  (let [slot (mod (+ i 2) n)
        theta (* (/ (+ slot 0.5) n) tau)
        c (js/Math.cos theta)
        y (if (< c bottom-cos)
            bottom-y
            (- ring-cy (* ring-b (spow c ring-exp-y))))]
    [(+ ring-cx (* ring-a (spow (js/Math.sin theta) ring-exp))) y]))

(defn- lerp-to-center [[x y] k]
  [(+ ring-cx (* k (- x ring-cx)))
   (+ ring-cy (* k (- y ring-cy)))])

(defnc ChipStack [{:keys [amount]}]
  (d/div {:class-name (css {:padding-bottom "100%"} :relative)}
         (map #(d/img {:src ((first %) chip-img) :class-name (get chip-pos (second %))}) (stack-chips amount))
         ))

(defnc Bet [{:keys [amount pot]}]
  (when (or pot (pos? amount))
    (d/div {:role (when pot "group") :aria-label (when pot (str "Pot " amount "BB"))
            :class-name (css :text-white {:width "100%"} :p-1 {:font-size "1.5cqw"} :flex :flex-row
                             :rounded :text-center :items-center)}
      (d/div {:class-name (css {:width "5.7cqw"} :p-1 :m-1)} ($ ChipStack {:amount (* 2 amount)}))
      (d/p {:class-name (css {:background "rgb(120 120 120)"} {:width "70%"} :p-0.5 :h-fit :rounded-md :shadow-md)}
        (str amount "BB")))))

(defnc LandscapePokerTable [{:keys [seats cards active-seat button-seat pot bets stacks folds]}]
  (let [n (count seats)]
    (d/div {:class-name (css :relative {:width "100%"} :border :border-black :rounded-xl :shadow-md :p-7)}
     (d/div {:class-name (css :relative {:width "100%"} {:container-type "inline-size"} :flex :text-shadow-sm)}
         ($ Felt {:fill (theme/color :green) :border (theme/color :charcoal)
                  :border-width felt/rail-width :width felt/table-width :height felt/table-height})
         (d/div {:class-name (css {:width "39%"} :flex :absolute {:top "33%"} {:left "30%"})}
                (map #(d/div {:class-name (css {:width "20%"})} (card-img %)) cards)
                )
         (map-indexed
           (fn [i s]
             (d/div {:key (str "seat-" s)
                     :class-name (css {:width "9%"} {:height "16%"} :absolute {:transform "translate(-50%,-50%)"})
                     :style (->pct (seat-point i n))}
                    ($ PokerSeat {:title (name s) :active (= active-seat s) :dealer (= s button-seat)
                                  :stack (get stacks s) :fold (contains? folds s)})))
           seats)
         (d/div {:class-name (css {:top "44%"} {:left "44%"} :absolute)} ($ Bet {:amount pot :pot true}))
         (map-indexed
           (fn [i s]
             (d/div {:key (str "bet-" s)
                     :class-name (css :absolute {:transform "translate(-50%,-50%)"})
                     :style (->pct (lerp-to-center (seat-point i n) bet-k))}
                    ($ Bet {:amount (get bets s)})))
           seats)
         )))
  )

(defnc PokerTable [{:keys [seats cards active-seat button-seat pot bets stacks folds]}]
  (let [host (hooks/use-ref nil)
        [portrait? set-portrait!] (hooks/use-state false)]
    (hooks/use-layout-effect
      :once
      (let [node (.-current host)
            desktop (js/window.matchMedia breakpoints/desktop)
            measure (fn []
                      (let [rem-size (js/parseFloat (.-fontSize (js/getComputedStyle js/document.documentElement)))
                            table-width (.-width (.getBoundingClientRect node))]
                        (set-portrait! (and (not (.-matches desktop))
                                            (<= (- table-width 2) (* 28 rem-size))))))
            observer (js/ResizeObserver. measure)]
        (measure)
        (.observe observer node)
        (.addEventListener desktop "change" measure)
        (fn []
          (.disconnect observer)
          (.removeEventListener desktop "change" measure))))
    (d/div {:ref host :class-name (css :w-full ["@media (aspect-ratio < 1)" :mx-auto {:max-width "28rem"}])}
      ($ (if portrait? PortraitPokerTable LandscapePokerTable)
         {:seats seats :cards cards :active-seat active-seat :button-seat button-seat
          :pot pot :bets bets :stacks stacks :folds folds}))))

(defnc TableContainer [{:keys [seats stack-size actions collected-pot]}]
  (let [{:keys [active-seat button-seat pot bets stacks folds error]}
        (derive-table-state seats stack-size actions collected-pot)]
    (d/div
      ($ PokerTable {:seats seats :active-seat active-seat :button-seat button-seat
                     :pot pot :bets bets :stacks stacks :folds folds})
      (when error
        (d/p {:role "alert" :class-name (css :mt-2 :text-maroon)} error)))))
