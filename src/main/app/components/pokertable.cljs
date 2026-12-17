(ns app.components.pokertable
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.breakpoints :as breakpoints]
            [app.components.felt :as felt :refer [Felt]]
            [app.components.portraitpokertable :refer [PortraitPokerTable]]))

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

(defnc LandscapePokerTable [{:keys [seats board]}]
  (let [n (count seats)
        positions (map-indexed #(assoc %2 :point (seat-point %1 n)) seats)]
    (d/div {:class-name (css :relative :w-full :p-7)}
      (d/div {:class-name (css :relative :w-full {:container "poker-table / inline-size"} :flex :text-shadow-sm)}
        ($ Felt)
        (for [{:keys [id point player]} positions]
          (d/div {:key id :style (->pct point)
                  :class-name (css :absolute {:width "9%" :height "16%" :transform "translate(-50%,-50%)"}
                                   [:focus-within {:z-index 1}])}
            player))
        board
        (for [{:keys [id point bet]} positions :when bet]
          (d/div {:key id :style (->pct (bet-point point))
                  :class-name (css :absolute {:transform "translate(-50%,-50%)"})}
            bet))))))

(defnc PokerTable [{:keys [seats board]}]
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
                                            (<= table-width (* 28 rem-size))))))
            observer (js/ResizeObserver. measure)]
        (measure)
        (.observe observer node)
        (.addEventListener desktop "change" measure)
        (fn []
          (.disconnect observer)
          (.removeEventListener desktop "change" measure))))
    (d/div {:ref host :class-name (css :w-full)}
      ($ (if portrait? PortraitPokerTable LandscapePokerTable) {:seats seats :board board}))))
