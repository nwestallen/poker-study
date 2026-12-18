(ns app.components.rangetest
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            ["react-router-dom" :as router]
            [shadow.css :refer [css]]
            [app.components.scenario :refer [Scenario]]
            [app.components.strategytest :refer [StrategyTest]]
            [app.components.studylayout :refer [StudyLayout strategy-layout]]
            [app.utils.postflop :as postflop]))

(defn- test-table [spot]
  (let [table (postflop/table-state spot)]
    (if (some? (:at spot))
      (postflop/table-state (postflop/through-position spot table))
      table)))

(defnc RangeTest []
  {:helix/features {:fast-refresh true}}
  (let [location (router/useLocation)
        query (.-search location)
        spot (hooks/use-memo [query] (postflop/from-params (js/URLSearchParams. query)))
        table (hooks/use-memo [spot] (test-table spot))]
    ($ StudyLayout {:header (d/h2 {:class-name (css :font-bold :text-2xl :wrap-anywhere)}
                              (or (not-empty (:title spot)) "Range Test"))}
      ($ Scenario {:table table})
      ($ StrategyTest {:key (.-key location) :class-name strategy-layout :answer (:strategy spot)}))))
