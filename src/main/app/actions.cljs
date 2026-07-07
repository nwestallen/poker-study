(ns app.actions
  "Presentation spec for the canonical action slots defined in
  app.utils.strategy/actions. The data layer owns action identity and
  order; this namespace owns how each slot is displayed — its color
  (a theme.css variable) and its label. Relabeling what a slot means
  for a scenario (e.g. Raise -> 3-Bet) happens here only."
  (:require [shadow.css :refer [css]]
            [app.theme :as theme]
            [app.utils.strategy :refer [actions]]))

(def action-colors {:allin :fuchsia :raise :red :call :green :fold :blue})

(def bg-class
  "Static shadow-css class painting an element with an action's theme
  color. (css ...) is compile-time, so this enumerates the slots and
  must mirror action-colors; extend both when a slot is appended."
  {:allin (css :bg-fuchsia)
   :raise (css :bg-red)
   :call  (css :bg-green)
   :fold  (css :bg-blue)})

(def action-labels {:allin "All-In" :raise "Raise" :call "Call" :fold "Fold"})

(def color
  "Resolved rgb string for an action's theme color, for SVG fills and
  ECharts options. Memoized: getComputedStyle is not free and the
  palette doesn't change at runtime."
  (memoize (fn [action] (theme/color (action-colors action)))))

(defn css-var
  "CSS var() reference for an action's theme color, for inline HTML styles."
  [action]
  (str "var(--" (name (action-colors action)) ")"))

(defn label [action]
  (action-labels action))

(defn mix->segments
  "Ordered seq of {:pct :color} segments for an action-mix map,
  in canonical action order. Missing actions read as 0."
  [mix]
  (map (fn [a] {:pct (get mix a 0) :color (color a)}) actions))
