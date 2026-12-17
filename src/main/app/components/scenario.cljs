(ns app.components.scenario
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.actionhistory :refer [ActionHistory]]
            [app.components.pokertable :refer [PokerTable]]))

(defnc Scenario [{:keys [table on-seek children]}]
  (d/section {:aria-label "Scenario" :class-name (css :min-w-0)}
    (d/div {:class-name (css :w-full :border :border-charcoal :rounded-xl :shadow-md
                             ["@media (aspect-ratio < 1)" :mx-auto {:max-width "28rem"}])}
      (d/div {:role "group" :aria-label "Action sequence"}
        children
        ($ ActionHistory {:table table :on-seek on-seek}))
      ($ PokerTable {:table table}))
    (when-let [error (:error table)]
      (d/p {:role "alert" :class-name (css :mt-2 :text-maroon)} error))))
