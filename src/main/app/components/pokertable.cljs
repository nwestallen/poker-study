(ns app.components.pokertable
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.breakpoints :as breakpoints]
            [app.components.actionhistory :refer [ActionHistory]]
            [app.components.felt :as felt :refer [Bet BoardAndPot Felt]]
            [app.components.portraitpokertable :refer [PortraitPokerTable]]
            [app.components.pokerseat :refer [PokerSeat]]
            [app.styles.theme :as theme]))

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

(defn- bet-point [[x y]]
  [(+ ring-cx (* bet-k (- x ring-cx)))
   (-> (+ ring-cy (* bet-k (- y ring-cy))) (max 70) (min 228))])

(defnc LandscapePokerTable [{:keys [seats cards active-seat button-seat collected-pot bets stacks folds]}]
  (let [n (count seats)]
    (d/div {:class-name (css :relative :w-full :p-7)}
     (d/div {:class-name (css :relative :w-full {:container "poker-table / inline-size"} :flex :text-shadow-sm)}
         ($ Felt {:fill (theme/color :green) :border (theme/color :charcoal)
                  :border-width felt/rail-width :width felt/table-width :height felt/table-height})
         (map-indexed
           (fn [i s]
             (d/div {:key (str "seat-" s)
                     :class-name (css {:width "9%"} {:height "16%"} :absolute {:transform "translate(-50%,-50%)"})
                     :style (->pct (seat-point i n))}
                    ($ PokerSeat {:title (name s) :active (= active-seat s) :dealer (= s button-seat)
                                  :stack (get stacks s) :fold (contains? folds s)})))
           seats)
         ($ BoardAndPot {:cards cards :collected-pot collected-pot})
         (map-indexed
           (fn [i s]
             (d/div {:key (str "bet-" s)
                     :class-name (css :absolute {:transform "translate(-50%,-50%)"})
                     :style (->pct (bet-point (seat-point i n)))}
                    ($ Bet {:amount (get bets s)})))
           seats)
         )))
  )

(defnc PokerTable [{:keys [seats cards active-seat button-seat collected-pot bets stacks folds
                           history streets at last-step last-actor on-seek]}]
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
    (d/div {:ref host :class-name (css :w-full :border :border-charcoal :rounded-xl :shadow-md
                                      ["@media (aspect-ratio < 1)" :mx-auto {:max-width "28rem"}])}
      ($ ActionHistory {:history history :streets streets :active-seat active-seat
                        :at at :last-step last-step :last-actor last-actor :on-seek on-seek})
      ($ (if portrait? PortraitPokerTable LandscapePokerTable)
         {:seats seats :cards cards :active-seat active-seat :button-seat button-seat
          :collected-pot collected-pot :bets bets :stacks stacks :folds folds}))))

(defnc TableContainer [{:keys [table on-seek]}]
  (d/div
    ($ PokerTable {:on-seek on-seek & table})
    (when-let [error (:error table)]
      (d/p {:role "alert" :class-name (css :mt-2 :text-maroon)} error))))
