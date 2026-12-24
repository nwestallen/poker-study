(ns app.components.madehands
  (:require [helix.core :refer [defnc $ memo]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.utils.hand :as hand]))

(defnc MadeHandCard [{:keys [seat result]}]
  (d/li {:class-name (css :rounded-lg :border :border-gray-300 :bg-white :shadow-sm
                          :px-3 :py-2 :text-sm :text-charcoal)}
    (d/strong (name seat)) " has " (hand/description result)))

(defnc MadeHands [{:keys [seats hole-cards board]}]
  {:wrap [memo]}
  (let [hands (for [seat seats
                    :let [result (hand/best-hand (get hole-cards seat) board)]
                    :when result]
                ($ MadeHandCard {:key (name seat) :seat seat :result result}))]
    (when (seq hands)
      (d/ul {:aria-label "Made hands"
             :class-name (css :grid :gap-2
                              {:grid-template-columns "repeat(auto-fit, minmax(min(100%, 13rem), 1fr))"})}
        hands))))
