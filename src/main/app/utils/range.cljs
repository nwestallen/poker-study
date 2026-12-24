(ns app.utils.range
  (:require [app.utils.hand :as hand]
            [app.utils.strategy :as strategy]
            [poker-hand-evaluator.core :as evaluator]))

(defn from-hands [hands]
  (let [classes (strategy/hand-ranges (map name (remove vector? hands)))
        weights (zipmap (map keyword classes) (repeat 100))]
    (into weights (for [cards (keep hand/ordered-pair (filter vector? hands))
                        :when (not (contains? weights (hand/hand-class cards)))]
                    [cards 100]))))

(defn from-action [strat action]
  (into {} (for [[holding mix] strat
                 :let [pct (get mix action 0)]
                 :when (pos? pct)]
             [holding pct])))

(defn combos
  ([hands] (combos hands []))
  ([hands dead-cards]
   (let [blocked (set dead-cards)]
     (for [[holding value] (if (map? hands) hands (from-hands hands))
           :let [mix (when (map? value) value)
                 pct (if mix (strategy/mix-height mix) value)]
           :when (pos? pct)
           cards (hand/hole-cards holding)
           :when (not-any? blocked cards)]
       (cond-> {:hand (hand/hand-class holding) :cards cards :weight (/ pct 100)}
         mix (assoc :mix mix))))))

(defn analyze [hands board]
  (when-not (and (<= 3 (count board) 5)
                 (every? evaluator/deck board)
                 (= (count board) (count (set board))))
    (throw (ex-info "Expected three to five distinct board cards." {:board board})))
  (mapv (fn [{:keys [cards] :as combo}]
          (merge combo (hand/classify cards board)))
        (combos hands board)))

(defn action-rows [rows action]
  (for [{:keys [mix] :as row} rows
        :let [pct (get mix action 0)]
        :when (pos? pct)]
    (assoc row :weight (/ pct 100) :mix {action pct})))

(defn- combo-count [rows]
  (transduce (map :weight) + rows))

(defn- totals [rows]
  (let [mix (strategy/sum-mixes (keep :mix rows))]
    (cond-> {:combos (combo-count rows)}
      (seq mix) (assoc :mix (strategy/normalize-act mix)))))

(defn breakdown [classify rows]
  (let [total (combo-count rows)
        groups (reduce (fn [groups row]
                         (let [group (classify row)]
                           (reduce #(update %1 %2 (fnil conj []) row)
                                   groups (if (set? group) group [group]))))
                       {} rows)]
    (update-vals groups
                 (fn [members]
                   (let [stats (totals members)]
                     (assoc stats :pct (/ (* 100 (:combos stats)) total)))))))

(defn summary [rows]
  (assoc (totals rows)
         :made-hands (breakdown :made-hand rows)
         :draws (breakdown :draw-category rows)))
