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
  {:allin (css :bg-fuchsia)
   :raise (css :bg-red)
   :call  (css :bg-green)
   :fold  (css :bg-blue)})

(def color
  (memoize (fn [action] (theme/color (action-colors action)))))

(def action-labels {:allin "All-In" :raise "Raise" :call "Call" :fold "Fold"})

(defn label [action]
  (action-labels action))

(defn mix->segments [mix]
  (map (fn [a] {:pct (get mix a 0) :color (color a)}) actions))
