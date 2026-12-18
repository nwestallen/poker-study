(ns app.components.scenario
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.actionhistory :refer [ActionHistory]]
            [app.components.felt :refer [Bet BoardAndPot]]
            [app.components.pokerseat :refer [PokerSeat]]
            [app.components.pokertable :refer [PokerTable]]))

(defn- seat-views [{:keys [seats stacks bets active-seat button-seat folds hole-cards]} starting-stacks on-stack-change]
  (for [seat seats
        :let [bet (get bets seat)]]
    {:id (name seat)
     :player ($ PokerSeat {:title (name seat) :stack (get stacks seat) :cards (get hole-cards seat)
                           :active (= seat active-seat) :dealer (= seat button-seat) :fold (contains? folds seat)
                           :starting-stack (get starting-stacks seat)
                           :on-stack-change (when on-stack-change #(on-stack-change seat %))})
     :bet (when (pos? bet) ($ Bet {:amount bet}))}))

(defnc Scenario [{:keys [table starting-stacks on-seek on-stack-change children]}]
  (let [{:keys [streets at last-step last-actor cards collected-pot error]} table]
    (d/section {:aria-label "Scenario" :class-name (css :min-w-0)}
      (d/div {:class-name (css :w-full :border :border-charcoal :rounded-xl :shadow-md
                               [:portrait :mx-auto :max-w-md])}
        (d/div {:role "group" :aria-label "Action sequence"}
          children
          ($ ActionHistory {:streets streets :at at :last-step last-step
                            :last-actor last-actor :on-seek on-seek}))
        ($ PokerTable {:seats (seat-views table starting-stacks on-stack-change)
                       :board ($ BoardAndPot {:cards cards :collected-pot collected-pot})}))
      (when error
        (d/p {:role "alert" :class-name (css :mt-2 :text-maroon)} error)))))
