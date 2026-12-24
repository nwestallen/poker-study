(ns app.utils.equity.input
  (:require [clojure.string :as str]
            [app.utils.hand :as hand]
            [app.utils.postflop :as postflop]
            [app.utils.strategy :as strategy]))

(def ^:private classes
  (into {} (for [k hand/hand-classes] [(str/upper-case (name k)) (name k)])))

(defn- descending? [start end]
  (and end
       (= (strategy/hand-type start) (strategy/hand-type end))
       (or (= 2 (count start)) (= (first start) (first end)))
       (> (hand/rank-value (second start)) (hand/rank-value (second end)))))

(defn- expand [label]
  (if-let [[_ a b] (re-matches #"([2-9TJQKA][CDHS])([2-9TJQKA][CDHS])" label)]
    (when-let [cards (hand/ordered-pair (mapv str/capitalize [a b]))] [cards])
    (let [[_ from plus to] (re-matches #"(\w+)(?:(\+)|-(\w+))?" label)
          start (classes from)
          end (classes to)]
      (when (and start (or (nil? to) (descending? start end)))
        (map keyword (strategy/hand-range (str start plus (when end (str "-" end)))))))))

(defn- overlaps? [weights holding]
  (or (weights (hand/hand-class holding))
      (some weights (hand/hole-cards holding))))

(defn- add-token [weights token]
  (let [[_ label fraction] (re-matches #"([^:]+)(?::(\d*\.?\d+(?:E-\d+)?))?" token)
        weight (if fraction (js/Number fraction) 1)
        holdings (when label (expand label))]
    (if (and (seq holdings) (pos? weight) (<= weight 1) (not-any? #(overlaps? weights %) holdings))
      (let [pct (js/Number (.toPrecision (* 100 weight) 15))]
        (into weights (map #(vector % pct)) holdings))
      (reduced nil))))

(defn parse-range [text]
  (when-not (str/blank? text)
    (let [tokens (-> text str/trim str/upper-case
                     (str/replace #"\s*:\s*|\s+(?=[01.])" ":")
                     (str/split #"\s*,\s*|\s+" -1))]
      (reduce add-token {} tokens))))

(defn- labels [holdings]
  (let [classes (filter keyword? holdings)]
    (concat (when (seq classes) (str/split (strategy/abbrv-range classes) #", "))
            (sort (map str/join (filter vector? holdings))))))

(defn range-text [weights]
  (str/join ", "
            (for [[pct entries] (sort-by key > (group-by val weights))
                  :when (pos? pct)
                  label (labels (map key entries))]
              (str label (when (or (< pct 100) (and (= 1 (count weights)) (vector? (ffirst weights))))
                           (str ":" (/ pct 100)))))))

(defn paint [weights hands pct]
  (reduce (fn [weights hand]
            (let [next (apply dissoc weights (hand/hole-cards hand))]
              (if (= pct (get weights hand))
                (dissoc next hand)
                (assoc next hand pct))))
          weights hands))

(defn- holding [text]
  (if (or (str/blank? text) (= "random" (str/lower-case (str/trim text))))
    :random
    (let [cards (postflop/parse-cards text)]
      (if (<= 1 (count cards) 2) cards (parse-range text)))))

(defn parse [seats fields]
  (let [board (postflop/parse-cards (:board fields))
        hands (into {} (for [seat seats] [seat (holding (get fields seat))]))
        fixed (into {} (for [[seat cards] hands :when (vector? cards)]
                         [seat {:cards cards}]))]
    {:board board
     :hands hands
     :error (or (postflop/board-error board)
                (some #(when-not (hands %) (str "Check the cards or range for " (name %) ".")) seats)
                (postflop/hole-error fixed board))}))
