(ns app.utils.hand-rank
  (:require [poker-hand-evaluator.core :as evaluator]
            [poker-hand-evaluator.lookup-tables :as lookup]))

(def ranks (vec (sort-by (comp :index evaluator/face-details) (keys evaluator/face-details))))

(def card-id
  (zipmap (for [rank ranks
                suit (sort (keys evaluator/suit-details))]
            (str rank suit))
          (range)))

(def ^:private primes
  (into-array (map (comp :prime evaluator/face-details) ranks)))

(defn- prime-product [mask]
  (reduce * (for [i (range (alength primes)) :when (bit-test mask i)]
              (aget primes i))))

(defn- five-card-ranks [products]
  (let [scores (js/Map.)]
    (doseq [[i product] (map-indexed vector lookup/prime-product-to-combination)]
      (let [rank (lookup/combination-to-rank i)]
        (.set scores product rank)
        (aset products rank product)))
    (doseq [[mask rank] (map-indexed vector lookup/unique5-to-rank)
            :when (pos? rank)
            :let [product (prime-product mask)]]
      (.set scores product rank)
      (aset products rank product)
      (aset products (lookup/flush-to-rank mask) product))
    scores))

(defn- add-card [ranks]
  (let [extended (js/Map.)]
    (.forEach ranks
              (fn [rank product _]
                (dotimes [i (alength primes)]
                  (let [key (* product (aget primes i))
                        previous (.get extended key)]
                    (when (or (nil? previous) (< rank previous))
                      (.set extended key rank))))))
    extended))

(defn- flush-ranks []
  (let [ranks (js/Uint16Array. (bit-shift-left 1 (alength primes)))]
    (.set ranks (into-array lookup/flush-to-rank))
    (dotimes [mask (alength ranks)]
      (let [rank (aget ranks mask)]
        (when (pos? rank)
          (dotimes [i (alength primes)]
            (let [extended (bit-set mask i)
                  previous (aget ranks extended)]
              (when (or (zero? previous) (< rank previous))
                (aset ranks extended rank)))))))
    ranks))

(defn- make-ranker [card-count scores flushes]
  (let [suits (js/Uint16Array. 4)]
    (fn [board a b]
      (.fill suits 0)
      (loop [i 0, product 1]
        (if (< i card-count)
          (let [card (case i 0 a 1 b (aget board (- i 2)))
                suit (bit-and card 3)
                rank (bit-shift-right card 2)]
            (aset suits suit (bit-set (aget suits suit) rank))
            (recur (inc i) (* product (aget primes rank))))
          (let [flush (bit-or (aget flushes (aget suits 0))
                              (aget flushes (aget suits 1))
                              (aget flushes (aget suits 2))
                              (aget flushes (aget suits 3)))]
            (if (pos? flush) flush (.get scores product))))))))

(def ^:private hand-types (sort-by key evaluator/ranks))

(def ^:private tables
  (delay
    (let [products (js/Uint32Array. (inc (key (last hand-types))))
          flushes (flush-ranks)
          five (five-card-ranks products)
          six (delay (add-card five))]
      {:products products
       :rankers {5 (delay (make-ranker 5 five flushes))
                 6 (delay (make-ranker 6 @six flushes))
                 7 (delay (make-ranker 7 (add-card @six) flushes))}})))

(defn ranker
  ([] (ranker 7))
  ([card-count] @(get (:rankers @tables) card-count)))

(defn- winning-cards [cards hand product]
  (let [suit (when (#{:Flush :StraightFlush} hand)
               (key (apply max-key val (frequencies (map second cards)))))]
    (loop [[card & more] cards, product product, selected []]
      (if card
        (let [prime (:prime (evaluator/face-details (first card)))]
          (if (and (or (nil? suit) (= suit (second card))) (zero? (rem product prime)))
            (recur more (/ product prime) (conj selected card))
            (recur more product selected)))
        selected))))

(defn evaluate [[a b :as pair] board]
  (let [cards (into [a b] board)]
    (when (and (= 2 (count pair)) (<= 5 (count cards) 7)
               (every? card-id cards) (= (count cards) (count (set cards))))
      (let [score (ranker (count cards))
            rank (score (into-array (map card-id board)) (card-id a) (card-id b))
            hand (some (fn [[limit hand]] (when (<= rank limit) hand)) hand-types)]
        {:rank rank
         :hand hand
         :cards (if (= 5 (count cards))
                  cards
                  (winning-cards cards hand (aget (:products @tables) rank)))}))))
