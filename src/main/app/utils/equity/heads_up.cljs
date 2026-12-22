(ns app.utils.equity.heads-up
  (:require [app.utils.hand-rank :as rank]))

(defn- add-weight! [by-card a b weight]
  (aset by-card a (+ (aget by-card a) weight))
  (aset by-card b (+ (aget by-card b) weight)))

(defn- compatible [left right value]
  (let [by-card (js/Float64Array. 52)
        total (reduce-kv (fn [total [a b] w]
                           (add-weight! by-card a b (value w))
                           (+ total (value w)))
                         0 right)]
    (reduce-kv (fn [sum [a b :as pair] w]
                 (let [same (if-let [other (right pair)] (value other) 0)
                       available (- (+ total same) (aget by-card a) (aget by-card b))]
                   (+ sum (* (value w) (max 0 available)))))
               0 left)))

(deftype RankedHand [rank a b weight])

(defn- ranked [evaluate board blocked hands]
  (let [rows (array)]
    (doseq [[[a b] w] hands
            :when (and (zero? (aget blocked a)) (zero? (aget blocked b)))]
      (.push rows (RankedHand. (evaluate board a b) a b w)))
    (.sort rows (fn [^RankedHand x ^RankedHand y] (- (.-rank x) (.-rank y))))))

(defn- wins [own opponents]
  (let [by-card (js/Float64Array. 52)]
    (loop [i 0, j 0, stronger 0, won 0]
      (if (< j (alength opponents))
        (let [^RankedHand opponent (aget opponents j)
              ^RankedHand hand (aget own i)]
          (if (and hand (< (.-rank hand) (.-rank opponent)))
            (do
              (add-weight! by-card (.-a hand) (.-b hand) (.-weight hand))
              (recur (inc i) j (+ stronger (.-weight hand)) won))
            (let [available (- stronger (aget by-card (.-a opponent)) (aget by-card (.-b opponent)))]
              (recur i (inc j) stronger (+ won (* (.-weight opponent) (max 0 available)))))))
        won))))

(defn totals [{:keys [hands board known deck blocked] :as spot} runouts!]
  (let [[left right] hands
        remaining (- (alength deck) 4)
        runouts (case known
                  3 (/ (* remaining (dec remaining)) 2)
                  4 remaining
                  5 1)
        trials (* runouts (compatible left right (constantly 1)))
        total (* runouts (compatible left right identity))
        evaluate (rank/ranker)
        left-wins (volatile! 0)
        right-wins (volatile! 0)]
    (when (pos? trials)
      (runouts! spot
                (fn []
                  (let [l (ranked evaluate board blocked left)
                        r (ranked evaluate board blocked right)]
                    (vswap! left-wins + (wins l r))
                    (vswap! right-wins + (wins r l))))))
    {:trials trials :wins [@left-wins @right-wins]
     :tie (max 0 (- total @left-wins @right-wins))}))
