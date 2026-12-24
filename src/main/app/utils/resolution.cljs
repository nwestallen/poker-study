(ns app.utils.resolution
  (:require [app.utils.hand :as hand]
            [app.utils.tablelogic :refer [round-bb]]))

(defn- split-pot [amount eligible ranks]
  (let [best (apply min (map ranks eligible))
        winners (filter #(= best (ranks %)) eligible)]
    (zipmap winners (repeat (/ amount (count winners))))))

(defn- distribute [pot contributions ranks]
  (loop [eligible (keys ranks), amount pot, awards {}]
    (let [cap (apply min (map contributions eligible))
          remaining (filter #(> (contributions %) cap) eligible)
          side-pot (if (seq remaining)
                     (reduce + (for [n (vals contributions) :when (> n cap)] (- n cap)))
                     0)
          shares (split-pot (- amount side-pot) eligible ranks)
          awards (merge-with + awards shares)]
      (if (seq remaining)
        (recur remaining side-pot awards)
        (update-vals awards round-bb)))))

(defn- showdown [{:keys [cards pot contributions]} hole-cards live]
  (let [ranks (into {} (for [seat live
                             :let [pair (get hole-cards seat)]
                             :when (not (:face-down? pair))]
                         [seat (:rank (hand/best-hand (:cards pair) cards))]))]
    (when (every? ranks live)
      (distribute pot contributions ranks))))

(defn- recorded-rake [awards live winners pot]
  (when (and (seq awards)
             (if winners
               (= (set (keys winners)) (set (keys awards)))
               (every? (set live) (keys awards)))
             (every? #(and (js/Number.isFinite %) (pos? %)) (vals awards)))
    (let [rake (- pot (reduce + (vals awards)))]
      (cond
        (<= (abs rake) (* 1e-12 pot)) 0
        (pos? rake) (js/Number (.toPrecision rake 12))))))

(defn settle [{:keys [seats folds cards active-seat error bets pot stacks] :as table} spot]
  (let [live (remove folds seats)
        type (cond
               (= 1 (count live)) :uncontested
               (= 5 (count cards)) :showdown)]
    (if (or error active-seat (nil? type))
      table
      (let [winners (if (= type :uncontested)
                      {(first live) pot}
                      (showdown table (:hole-cards spot) live))
            rake (recorded-rake (:awards spot) live winners pot)
            awards (if (some? rake) (:awards spot) winners)
            balance (if awards 0 pot)]
        (assoc table
               :result (cond-> {:type type :pot pot :awards awards}
                         (pos? rake) (assoc :rake rake))
               :stacks (merge-with #(round-bb (+ %1 %2)) stacks awards)
               :bets (update-vals bets (constantly 0))
               :pot balance :collected-pot balance)))))
