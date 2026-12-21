(ns app.utils.hand
  (:require [clojure.math.combinatorics :refer [combinations]]
            [poker-hand-evaluator.core :as evaluator]))

(def ranks ["2" "3" "4" "5" "6" "7" "8" "9" "T" "J" "Q" "K" "A"])
(def rank-value (zipmap ranks (range 2 15)))

(def ^:private deck
  (sort-by (juxt (comp - rank-value first) second) (keys evaluator/deck)))

(def ^:private card-order (zipmap deck (range)))

(defn ordered-pair [[a b :as cards]]
  (when (and (= 2 (count cards)) (card-order a) (card-order b) (not= a b))
    (if (< (card-order a) (card-order b)) [a b] [b a])))

(defn hand-class [holding]
  (if (keyword? holding)
    holding
    (when-let [[[a suit-a] [b suit-b]] (ordered-pair holding)]
      (keyword (str a b (when (not= a b) (if (= suit-a suit-b) "s" "o")))))))

(def ^:private cards-by-hand
  (group-by hand-class (map vec (combinations deck 2))))

(defn hole-cards [holding]
  (if (keyword? holding)
    (get cards-by-hand holding)
    (when-let [cards (ordered-pair holding)] [cards])))

(defn- grid-position [holding]
  (let [[a b kind] (name holding)
        [row column] (if (= kind "o") [b a] [a b])]
    [(- (rank-value row)) (- (rank-value column))]))

(def hand-classes (sort-by grid-position (keys cards-by-hand)))

(defn best-hand [hole-cards board]
  (when (and (= 2 (count hole-cards)) (every? some? hole-cards) (<= 3 (count board) 5))
    (apply evaluator/evaluate (concat hole-cards board))))

(def ^:private rank-names
  (zipmap ranks ["Two" "Three" "Four" "Five" "Six" "Seven" "Eight"
                 "Nine" "Ten" "Jack" "Queen" "King" "Ace"]))

(defn- plural [rank]
  (str (rank-names rank) (if (= rank "6") "es" "s")))

(defn- ordered-ranks [cards]
  (->> cards
       (map first)
       frequencies
       (sort-by (fn [[rank n]] [(- n) (- (rank-value rank))]))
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

(defn- pair-type [hole-ranks board-ranks]
  (let [pocket? (= 1 (count hole-ranks))
        pair (if pocket? (first hole-ranks) (some board-ranks hole-ranks))]
    (if-not pair
      :board-pair
      (let [rank (rank-value pair)
            above (count (filter #(> (rank-value %) rank) board-ranks))]
        (cond
          (= above (count board-ranks)) :underpair
          (and pocket? (zero? above)) :overpair
          :else (nth [:top-pair :second-pair :third-pair :fourth-pair :fifth-pair] above))))))

(defn- made-hand [hand hole-ranks board-ranks]
  (case hand
    :StraightFlush :straight-flush
    :FourOfAKind :quads
    :FullHouse :full-house
    :Flush :flush
    :Straight :straight
    :ThreeOfAKind (if (= 1 (count hole-ranks)) :set :trips)
    :TwoPairs :two-pair
    :OnePair (pair-type hole-ranks board-ranks)
    :HighCard (cond
                (hole-ranks "A") :ace-high
                (hole-ranks "K") :king-high
                :else :no-made-hand)))

(def ^:private straights
  (partition 5 1 (cons "A" ranks)))

(defn- straight-draw [hole-ranks board-ranks]
  (let [ranks (into board-ranks hole-ranks)
        runs (for [straight straights
                   :let [missing (remove ranks straight)]
                   :when (= 1 (count missing))]
               [(first missing) (filterv ranks straight)])
        outs (set (for [[out best-run] (into {} runs)
                        :when (not-every? board-ranks best-run)]
                    out))]
    (cond
      (empty? outs) nil
      (= 1 (count outs)) :gutshot
      (apply distinct? (for [[out run] runs :when (outs out)] run)) :double-gutshot
      :else :open-ended)))

(defn- nut-flush-draw? [cards board suit]
  (let [suited (map #(str % suit) (rseq ranks))
        highest (first (remove (set board) suited))]
    (contains? (set cards) highest)))

(defn- flush-draw [cards board]
  (let [suits (frequencies (map second cards))
        on-board (frequencies (map second board))]
    (some (fn [[suit n]]
            (case (+ n (get on-board suit 0))
              4 (if (nut-flush-draw? cards board suit) :nut-flush-draw :flush-draw)
              3 (when (= 3 (count board))
                  (if (= n 2) :backdoor-flush-draw-2 :backdoor-flush-draw-1))
              nil))
          suits)))

(defn- draw-category [straight flush]
  (cond
    (and straight (#{:nut-flush-draw :flush-draw} flush)) :combo-draw
    (= :double-gutshot straight) :open-ended
    :else (or straight flush :no-draw)))

(defn classify [cards board]
  (let [hand (:hand (best-hand cards board))
        hole-ranks (set (map first cards))
        board-ranks (set (map first board))
        drawing? (and (< (count board) 5)
                      (not (#{:StraightFlush :FourOfAKind :FullHouse :Flush} hand)))
        straight (when (and drawing? (not= :Straight hand))
                   (straight-draw hole-ranks board-ranks))
        flush (when drawing? (flush-draw cards board))]
    {:made-hand (made-hand hand hole-ranks board-ranks)
     :draw-category (draw-category straight flush)
     :draws (cond-> #{}
              straight (conj straight)
              flush (conj flush)
              (= flush :nut-flush-draw) (conj :flush-draw))}))
