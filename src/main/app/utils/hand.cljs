(ns app.utils.hand
  (:require [poker-hand-evaluator.core :as evaluator]
            [app.utils.strategy :as strategy]))

(defn best-hand [hole-cards board]
  (when (and (= 2 (count hole-cards)) (every? some? hole-cards) (<= 3 (count board) 5))
    (apply evaluator/evaluate (concat hole-cards board))))

(def ^:private rank-names
  (zipmap strategy/ranks ["Two" "Three" "Four" "Five" "Six" "Seven" "Eight"
                          "Nine" "Ten" "Jack" "Queen" "King" "Ace"]))

(defn- plural [rank]
  (str (rank-names rank) (if (= rank "6") "es" "s")))

(defn- ordered-ranks [cards]
  (->> cards
       (map first)
       frequencies
       (sort-by (fn [[rank n]] [(- n) (- (strategy/rank-value rank))]))
       (map key)))

(defn description [{:keys [hand cards]}]
  (let [[primary secondary] (ordered-ranks cards)
        straight-high (if (and (= primary "A") (= secondary "5")) "5" primary)]
    (case hand
      :HighCard (str (rank-names primary) " High")
      :OnePair (str "a Pair of " (plural primary))
      :TwoPairs (str "Two Pair, " (plural primary) " and " (plural secondary))
      :ThreeOfAKind (str "Three of a Kind, " (plural primary))
      :Straight (str "a Straight, " (rank-names straight-high) " High")
      :Flush (str "a Flush, " (rank-names primary) " High")
      :FullHouse (str "a Full House, " (plural primary) " full of " (plural secondary))
      :FourOfAKind (str "Four of a Kind, " (plural primary))
      :StraightFlush (if (= straight-high "A")
                       "a Royal Flush"
                       (str "a Straight Flush, " (rank-names straight-high) " High")))))
