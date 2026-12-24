(ns app.utils.equity
  (:require [app.utils.equity.heads-up :as heads-up]
            [app.utils.hand :as hand]
            [app.utils.hand-rank :as rank]
            [app.utils.range :as ranges]))

(defn- holdings [player]
  (cond
    (keyword? player) [player]
    (and (vector? player) (some rank/card-id player)) [player]
    :else player))

(defn- player-range [blocked player]
  (let [weights (reduce (fn [weights {:keys [cards weight]}]
                          (update weights (mapv rank/card-id cards) (fnil + 0) weight))
                        {} (ranges/combos (holdings player) blocked))]
    (when-not (and (seq weights) (every? js/Number.isFinite (vals weights)))
      (throw (ex-info "Expected a nonempty range of available hands." {:player player})))
    weights))

(defn- remove-fixed-cards [hands]
  (let [fixed (mapcat ffirst (filter #(= 1 (count %)) hands))
        taken (set fixed)]
    (when-not (= (count taken) (count fixed))
      (throw (ex-info "Players cannot share hole cards." {})))
    (mapv (fn [weights]
            (if (or (empty? taken) (<= (count weights) 1))
              weights
              (let [available (into {} (remove #(some taken (key %))) weights)]
                (when (empty? available)
                  (throw (ex-info "No compatible hands for these players." {})))
                available)))
          hands)))

(defn- prepare [players board dead-cards]
  (let [blocked (concat board dead-cards)
        n (count players)]
    (when-not (and (<= 2 n 10) (#{0 3 4 5} (count board))
                   (every? rank/card-id blocked)
                   (= (count blocked) (count (set blocked)))
                   (<= (+ (* 2 n) 5 (count dead-cards)) 52))
      (throw (ex-info "Expected 2–10 players, a valid street and distinct board and dead cards."
                      {:players n :board board :dead-cards dead-cards})))
    {:hands (remove-fixed-cards (mapv #(when-not (= :random %) (player-range blocked %)) players))
     :board (doto (js/Uint8Array. 5) (.set (into-array (map rank/card-id board))))
     :known (count board)
     :deck (into-array (remove (set (map rank/card-id blocked)) (range 52)))
     :blocked (js/Uint8Array. 52)}))

(defn- runouts! [{:keys [board known deck blocked]} visit!]
  (letfn [(deal! [i start]
            (if (= i 5)
              (visit!)
              (loop [j start]
                (when (<= j (- (alength deck) (- 5 i)))
                  (let [card (aget deck j)]
                    (when (zero? (aget blocked card))
                      (aset board i card)
                      (aset blocked card 1)
                      (deal! (inc i) (inc j))
                      (aset blocked card 0)))
                  (recur (inc j))))))]
    (deal! known 0)))

(defn- result [method trials total wins ties shares]
  (when-not (and (pos? trials) (pos? total))
    (throw (ex-info "No compatible hands for these players." {})))
  (let [pct #(/ (* 100 %) total)]
    {:method method :trials trials
     :players (mapv (fn [win tie share]
                      {:win-pct (pct win) :tie-pct (pct tie) :equity-pct (pct (+ win share))})
                    wins ties shares)}))

(defn- winner-mask [evaluate board cards]
  (loop [i 0, best js/Infinity, winners 0]
    (let [j (* 2 i)]
      (if (< j (alength cards))
        (let [r (evaluate board (aget cards j) (aget cards (inc j)))]
          (cond
            (< r best) (recur (inc i) r (bit-set 0 i))
            (= r best) (recur (inc i) best (bit-set winners i))
            :else (recur (inc i) best winners)))
        winners))))

(defn- showdown [{:keys [hands board]}]
  (let [n (count hands)
        evaluate (rank/ranker)
        cards (js/Uint8Array. (* 2 n))
        wins (js/Float64Array. n)
        ties (js/Float64Array. n)
        shares (js/Float64Array. n)
        trials (volatile! 0)
        total (volatile! 0)]
    {:cards cards
     :score! (fn [weight]
               (vswap! trials inc)
               (vswap! total + weight)
               (let [winners (winner-mask evaluate board cards)
                     k (bit-count winners)]
                 (dotimes [i n]
                   (when (bit-test winners i)
                     (if (= k 1)
                       (aset wins i (+ (aget wins i) weight))
                       (do (aset ties i (+ (aget ties i) weight))
                           (aset shares i (+ (aget shares i) (/ weight k)))))))))
     :finish (fn [method] (result method @trials @total wins ties shares))}))

(defn- enumerate [{:keys [hands blocked] :as spot}]
  (let [{:keys [cards score! finish]} (showdown spot)]
    (letfn [(deal! [i weight]
              (if (= i (count hands))
                (runouts! spot #(score! weight))
                (doseq [[[a b] w] (hands i)
                        :when (and (zero? (aget blocked a)) (zero? (aget blocked b)))]
                  (aset cards (* 2 i) a)
                  (aset cards (inc (* 2 i)) b)
                  (aset blocked a 1)
                  (aset blocked b 1)
                  (deal! (inc i) (* weight w))
                  (aset blocked a 0)
                  (aset blocked b 0))))]
      (deal! 0 1)
      (finish :exact))))

(defn exact
  ([players board] (exact players board {}))
  ([players board {:keys [dead-cards]}]
   (let [players (replace {:random hand/hand-classes} players)
         {:keys [hands] :as spot} (prepare players board dead-cards)]
     (if (and (= 2 (count players)) (seq board) (every? #(< 1 (count %)) hands))
       (let [{:keys [trials wins tie]} (heads-up/totals spot runouts!)]
         (result :exact trials (+ (reduce + wins) tie) wins [tie tie] (repeat (/ tie 2))))
       (enumerate spot)))))

(defn- draw-index [cumulative target]
  (loop [low 0, high (dec (count cumulative))]
    (if (= low high)
      low
      (let [mid (bit-shift-right (+ low high) 1)]
        (if (< target (cumulative mid))
          (recur low mid)
          (recur (inc mid) high))))))

(defn- sampler [hands random]
  (if (= 1 (count hands))
    (constantly (ffirst hands))
    (let [pairs (vec (keys hands))
          cumulative (vec (reductions + (vals hands)))
          total (peek cumulative)]
      (fn [] (pairs (draw-index cumulative (* total (random))))))))

(defn- sample-hands! [pickers cards blocked]
  (.fill blocked 0)
  (loop [i 0]
    (if (= i (count pickers))
      true
      (if-let [pick (pickers i)]
        (let [[a b] (pick)]
          (when (and (zero? (aget blocked a)) (zero? (aget blocked b)))
            (aset cards (* 2 i) a)
            (aset cards (inc (* 2 i)) b)
            (aset blocked a 1)
            (aset blocked b 1)
            (recur (inc i))))
        (recur (inc i))))))

(defn- sample-cards! [{:keys [board known deck blocked]} cards seats random]
  (let [remaining (volatile! (alength deck))
        draw! (fn []
                (loop []
                  (let [i (int (* (random) @remaining))
                        j (vswap! remaining dec)
                        card (aget deck i)]
                    (aset deck i (aget deck j))
                    (aset deck j card)
                    (if (zero? (aget blocked card)) card (recur)))))]
    (doseq [i seats]
      (aset cards (* 2 i) (draw!))
      (aset cards (inc (* 2 i)) (draw!)))
    (dotimes [i (- 5 known)]
      (aset board (+ known i) (draw!)))))

(defn- checked-random [random]
  (fn []
    (let [x (random)]
      (when-not (and (js/Number.isFinite x) (<= 0 x) (< x 1))
        (throw (ex-info "Expected a random number in [0, 1)." {:value x})))
      x)))

(defn- simulation [{:keys [hands blocked] :as spot} {:keys [samples random] :or {samples 20000 random rand}}]
  (when-not (and (js/Number.isSafeInteger samples) (pos? samples))
    (throw (ex-info "Expected a positive sample count." {:samples samples})))
  (let [{:keys [cards score! finish]} (showdown spot)
        random (checked-random random)
        pickers (mapv #(when % (sampler % random)) hands)
        seats (keep-indexed (fn [i pick] (when-not pick i)) pickers)
        remaining (volatile! samples)
        rejected (volatile! 0)]
    (fn []
      (if (sample-hands! pickers cards blocked)
        (do
          (vreset! rejected 0)
          (sample-cards! spot cards seats random)
          (score! 1)
          (when (zero? (vswap! remaining dec)) (finish :monte-carlo)))
        (when (= 10000 (vswap! rejected inc))
          (throw (ex-info "Unable to sample compatible hands." {:samples (- samples @remaining)})))))))

(defn estimate
  ([players board] (estimate players board {}))
  ([players board {:keys [dead-cards] :as opts}]
   (let [step! (simulation (prepare players board dead-cards) opts)]
     (loop [] (or (step!) (recur))))))

(defn- fixed-preflop [{:keys [hands board deck] :as spot}]
  (let [{:keys [cards score! finish]} (showdown spot)
        fixed (mapcat ffirst hands)
        available (into-array (remove (set fixed) deck))
        n (alength available)
        flops (volatile! (for [i (range (- n 4))
                               j (range (inc i) (- n 3))
                               k (range (inc j) (- n 2))]
                           [i j k]))]
    (.set cards (into-array fixed))
    (fn []
      (if-let [[i j k] (first @flops)]
        (do
          (aset board 0 (aget available i))
          (aset board 1 (aget available j))
          (aset board 2 (aget available k))
          (runouts! (assoc spot :known 3 :deck (.slice available (inc k))) #(score! 1))
          (vswap! flops next)
          nil)
        (finish :exact)))))

(defn calculation [players board]
  (let [{:keys [hands known] :as spot} (prepare players board nil)
        sizes (map #(if % (count %) 1326) hands)
        per-board (if (= 2 (count hands)) (reduce + sizes) (* (count hands) (reduce * sizes)))
        boards (case known 3 1176 4 48 5 1 0)]
    (cond
      (and (zero? known) (every? #{1} sizes)) (fixed-preflop spot)
      (and (pos? boards) (<= (* boards per-board) 100000)) #(exact players board)
      :else (simulation spot {}))))
