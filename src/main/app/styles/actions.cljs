(ns app.styles.actions
  (:require [shadow.css :refer [css]]
            [app.styles.theme :as theme]
            [app.utils.strategy :refer [actions]]))

(def action-colors {:allin :fuchsia :raise :red :call :green :fold :blue})

(def controls
  (css :flex [:narrow :grid :gap-1
              {:grid-template-columns "repeat(auto-fit, minmax(min(100%, 2.5rem), 1fr))"}]))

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
