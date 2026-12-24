(ns app.components.scenario
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.actionhistory :refer [ActionHistory]]
            [app.components.felt :refer [Bet BoardAndPot]]
            [app.components.pokerseat :refer [PokerSeat]]
            [app.components.pokertable :refer [PokerTable]]))

(defn- seat-views [{:keys [seats stacks bets active-seat button-seat folds hole-cards starting-stacks]} on-stack-change]
  (for [seat seats :let [bet (bets seat)]]
    {:id (name seat)
     :player ($ PokerSeat {:title (name seat) :stack (get stacks seat) :cards (get hole-cards seat)
                           :active (= seat active-seat) :dealer (= seat button-seat) :fold (contains? folds seat)
                           :starting-stack (get starting-stacks seat)
                           :on-stack-change (when on-stack-change #(on-stack-change seat %))})
     :bet (when (pos? bet) ($ Bet {:amount bet}))}))

(defnc HandResult [{:keys [result seats]}]
  (let [{:keys [type pot rake awards]} result]
    (d/footer {:role "status" :aria-label "Hand result"
               :class-name (css :grid :gap-1 :border-t :border-gray-200 :p-3 :text-charcoal :text-sm)}
      (d/div {:class-name (css :flex :flex-wrap :items-baseline :justify-between :gap-1)}
        (d/strong (if (= type :showdown) "Showdown" "Uncontested"))
        (d/span {:class-name (css :text-xs)}
          (str "Pot " pot " BB" (when rake (str " · Rake " rake " BB")))))
      (if awards
        (d/ul {:class-name (css :flex :flex-wrap :gap-x-4 :gap-y-1)}
          (for [seat seats :let [amount (get awards seat)] :when amount]
            (d/li {:key (name seat)}
              (d/strong (name seat)) " wins" (when (pos? amount) (str " " amount " BB")))))
        (d/span "Winner unknown")))))

(defnc Scenario [{:keys [table on-seek on-stack-change children]}]
  (let [{:keys [streets at last-step last-actor cards collected-pot result error]} table]
    (d/section {:aria-label "Scenario" :class-name (css :min-w-0)}
      (d/div {:class-name (css :w-full :border :border-charcoal :rounded-xl :shadow-md
                               [:portrait :mx-auto :max-w-md])}
        (d/div {:role "group" :aria-label "Action sequence"}
          children
          ($ ActionHistory {:streets streets :at at :last-step last-step
                            :last-actor last-actor :on-seek on-seek}))
        ($ PokerTable {:seats (seat-views table on-stack-change)
                       :board ($ BoardAndPot {:cards cards :collected-pot collected-pot})})
        (when result
          ($ HandResult {:result result :seats (:seats table)})))
      (when error
        (d/p {:role "alert" :class-name (css :mt-2 :text-maroon)} error)))))
