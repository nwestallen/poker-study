(ns app.utils.strategy
  (:require [app.utils.hand :as hand :refer [rank-value]]
            [clojure.string :as str]
            [flatland.ordered.map :refer [ordered-map]]))

;; Canonical action slots, in drawing/encoding order (leftmost segment first).
;; Append-only: the URL encoding is positional in this order.
(def actions [:allin :raise :call :fold])

(def ranks hand/ranks)

(defn- grid [mix]
  (ordered-map (map #(vector % mix) hand/hand-classes)))

(def all-fold (grid {:fold 100}))
(def blank-strat (grid {}))

(defn hand-type [hand]
  (if (= (first hand) (second hand))
    :pair
    (if (= (last hand) "s") :suited :offsuit)))

(defn pair-range [hand]
  (if (= (last hand) "+") (pair-range (apply str "AA-" (drop-last hand)))
  (map (fn [r] (str r r)) (filter #(<= (rank-value (last hand)) (rank-value %) (rank-value (first hand))) ranks))
  ))

(defn unpair-range [hand]
  (if (= (last hand) "+") (unpair-range (apply str (first hand) (nth ranks (- (rank-value (first hand)) 3)) (nth hand 2) "-" (drop-last hand)))
  (let [top (first hand) start (second hand) end (nth hand 5) suit (last hand)]
    (map (fn [b] (str top b suit)) (filter #(<= (rank-value end) (rank-value %) (rank-value start)) ranks))
    )))

(defn hand-range [hand]
  (if (= (first hand) (second hand))
    (pair-range hand)
    (if (= (count hand) 3) (list hand) (unpair-range hand))))

(defn hand-ranges [hands]
  (mapcat hand-range hands))

(defn strat-pipe [base]
  (fn [groups]
    (into base (for [[mix hands] groups
                     label (hand-ranges hands)]
                 [(keyword label) mix]))))

(def strat-ranges (strat-pipe all-fold))

(def six-strat

  {:RFI {
         :EP {:OPEN {{:raise 100} '("77+" "AKo" "A5s+" "K9s+" "QTs+" "JTs+")}}
         :LJ {:OPEN {{:raise 100} '("77+" "ATo+" "KJo+" "A3s+" "K9s+" "Q9s+" "JTs" "T9s") {:raise 50 :fold 50} '("66" "QJo" "K8s") {:raise 12 :fold 88} '("55-22" "98s" "87s" "76s" "65s" "54s")}
              :vs3-BET {{:raise 100} '("AA-QQ" "AKs" "AKo") {:raise 50 :call 50} '("AQs-ATs" "KQs-KJs" "JJ-TT") {:call 100} '("55-22" "98s" "87s" "76s" "65s" "54s") {:call 50 :fold 50} '("99-66" "QTs" "JTs" "T9s")}}
         :HJ {:OPEN {{:raise 100} '("66+" "A2s+" "K6s+" "Q9s+" "J9s+" "T9s" "ATo+" "KTo+" "QJo") {:raise 50 :fold 50} '("QTo" "55" "Q8s" "K5s" "98s" "T8s") {:raise 25 :fold 75} '("87s" "76s" "65s" "54s" "44-22" "JTo" "A9o")}
              :vCO-BTN-3BET {{:raise 100} '("AA-QQ" "AKs" "AKo-AQo" "KJs-KTs") {:call 100} '("99" "AQs" "87s" "76s" "65s" "54s" "44-22") {:raise 50 :call 50} '("KQs-KTs" "AJs-ATs" "JJ-TT") {:call 50 :fold 50} '("JTs" "T9s" "98s" "88-55" "QJs")}
              :vSB-BB-3BET {{:raise 100} '("AA") {:raise 50 :call 50} '("AKs" "KK") {:raise 25 :call 75} '("AJs-ATs" "KJs-KTs" "JJ" "AKo" "AQo") {:call 100} '("QQ" "TT-88" "87s" "76s" "65s" "54s" "JTs" "44-22" "QJs-QTs" "AQs" "KQs") {:call 50 :fold 50} '("T9s" "98s" "77-55")}}
         :CO {:OPEN {{:raise 100} '("44+" "87s+" "97s+" "T8s+" "J8s+" "Q6s+" "K4s+" "A2s+" "A9o+" "KTo+" "QTo+" "JTo+") {:raise 50 :fold 50} '("76s" "T7s" "A8o" "33-22")}
              :vBTN-3BET {{:raise 100} '("TT+" "AKs" "AKo-AQo" "KJs-KTs") {:call 100} '("AQs-A9s" "A5s" "KQs" "QJ-QTs" "JTs" "99-22" "86s" "76s" "65s" "54s")}
              :vSB-BB-3BET {{:raise 100} '("AA" "AKs" "KK") {:call 100} '("AQs-A9s" "A5s-A4s" "QQ-22" "86s" "76s" "65s" "54s" "QJs-QTs" "JTs-J9s" "T9s" "KQs-K9s" "AKo-AQo")}}
         :BTN {:OPEN {{:raise 100} '("22+" "53s+" "64s+" "75s+" "85s+" "96s+" "T6s+" "J4s+" "Q3s+" "K2s+" "A2s+" "A5o+" "K8o+" "Q9o+" "J9o+" "T8o+" "98o")}
               :v3BET {{:raise 100} '("AA-KK" "AKs") {:call 100} '("AQs-A2s" "KQs-K5s" "QJs-Q8s" "JTs-J8s" "T9s-T7s" "98s-96s" "87s-86s" "76s-75s" "65s-64s" "54s-53s" "QQ-22" "AKo-ATo" "KQo-KJo")}}
         :SB {:OPEN {{:raise 100} '("AKs" "ATs-A7s" "A5s" "KJs-K9s" "QJs-Q9s" "JTs-J9s") {:raise 50 :call 50} '("22+" "AQs-AJs" "A4s" "K8s-K5s" "J7-J4s" "Q5s-Q2s" "A5o+" "K8o+" "KQs" "980-97o"  "87o")
              {:call 100} '("A4o-A2o" "K7o-K4o" "Q6o+" "J7o+" "T7o+" "Q8s-Q6s" "J2s+" "K4s-K2s" "T3s+" "94s+" "84s+" "63s+" "53s+" "43s" "A3s" "A6s" "A2s" "74s+")}
              :vBBR {{:raise 100} '("99+" "AQo+" "A8s+" "A5s" "K9s+" "Q9s+" "J9s+" "T9s+") {:call 100} '("88-22" "AJo-A7o" "A5o" "KQo-K9o" "QJo-Q9o" "JTo-J9o" "T9o" "A7s-A6s" "A4s-A2s" "K8s-K2s" "Q8s-Q2s" "J8s-J4s" "T8s-T6s" "98s-96s" "87s-85s" "76s-74s" "65s-64s" "54s-53s")}
              :vBB3BET {{:raise 100} '("JJ+" "AKs" "AKo") {:call 100} '("AQs-A2s" "KQs-K4s" "QJs-Q8s" "JTs-J8s" "T9s-T7s" "98s-97s" "87s-86s" "76s" "65s" "54s" "KTo" "QJo" "JTo" "99-22") {:raise 50 :call 50} '("AQo-ATo" "KQo-KTo" "TT")}}
         }
   :vEP-Open {}
   :vLJ-Open {}
   :v-HJ-Open {}
   :v-CO-Open {}
   :v-BTN-Open {}
   })

(defn combos [holding]
  (count (hand/hole-cards (if (string? holding) (keyword holding) holding))))

(defn combo-count [strat]
  (for [[holding mix] strat
        :let [n (combos holding)]]
    [holding (update-vals mix #(/ (* % n) 100))]))

(def ^:private zero-mix (zipmap actions (repeat 0)))

(defn combodize [strat]
  (ordered-map (for [[holding mix] (combo-count strat)]
                 [holding (merge zero-mix mix)])))

(def HJvCO (strat-ranges (get-in six-strat [:RFI :HJ :vCO-BTN-3BET])))

(defn sum-mixes [mixes]
  (reduce (partial merge-with +) {} mixes))

(defn action-summary [strat]
  (merge zero-mix (sum-mixes (map second (combo-count strat)))))

(defn diff-strats [strat1 strat2]
  (merge-with (partial merge-with -) (combodize strat1) (combodize strat2))
  )

(defn summarize-diff [diff]
  (/ (apply + (map abs (vals diff))) 2)
  )

(defn diff-summary [strat1 strat2]
  (filter #(> (last %) 0) (sort-by val > (update-vals (diff-strats strat1 strat2) summarize-diff)))
  )

(defn strat-accuracy [strat1 strat2]
  (let [base (apply + (vals (action-summary strat2)))]
    (when (pos? base)
      (.toFixed (* 100 (/ (- base (reduce + (vals (diff-summary strat1 strat2)))) base)) 1))))

(defn round-two [n]
  (/ (Math/round (* n 100.0)) 100.0))

(defn- parse-holding [label suited?]
  (if suited?
    (when (= 4 (count label))
      (hand/ordered-pair [(subs label 0 2) (subs label 2)]))
    (let [k (keyword label)]
      (when (contains? blank-strat k) k))))

(defn parse-range [text suited?]
  (reduce (fn [weights token]
            (let [[label amount] (str/split token (if suited? #"\s+" #":") 2)
                  holding (parse-holding label suited?)
                  pct (if amount (* 100 (js/parseFloat amount)) 100)]
              (if (and holding (js/Number.isFinite pct))
                (update weights holding (fnil + 0) pct)
                weights)))
          {} (str/split (str/trim (or text "")) #"\s*,\s*")))

(defn parse-strategy [{:keys [suited?] :as ranges}]
  (reduce (fn [strat action]
            (reduce-kv (fn [strat holding pct]
                         (assoc-in strat [holding action] pct))
                       strat (parse-range (get ranges action) suited?)))
          {} actions))

(defn to-grid [strat]
  (into blank-strat
        (for [[k entries] (group-by (comp hand/hand-class first) (combo-count strat))
              :let [mix (sum-mixes (map second entries))
                    n (combos k)]]
          [k (update-vals mix #(round-two (/ (* 100 %) n)))])))

(def convert-ranges (comp to-grid parse-strategy))

(defn mix-height [mix]
  (reduce + 0 (vals mix)))

(defn normalize-act [mix]
  (let [total (mix-height mix)]
    (if (pos? total)
      (update-vals mix #(/ (* 100 %) total))
      mix)))

(defn percent-summary [strat]
  (normalize-act (action-summary strat)))

(defn mult-round [m n]
  (Math/round (/ (Math/round (* 100 (* (Math/round (/ n m)) m))) 100))
  )

(defn pair-round [n]
  (mult-round (/ 100 6) n))

(defn suited-round [n]
  (mult-round 25 n))

(defn offsuit-round [n]
  (let [p (pair-round n)
        s (suited-round n)]
    (first (min-key second [p (Math/abs (- p n))] [s (Math/abs (- s n))]))
      )
  )

(defn drop-min [act]
  (let [d (apply min-key (juxt second first) act)
        remaining (dissoc act (first d))]
    (update-vals remaining #(+ % (/ (second d) (count remaining))))
    ))

(defn drop-third [act]
  (if (> (count act) 2) (recur (drop-min act)) act))

(defn round-hand [h]
  (let [hand (name (key h))
        act (drop-third (val h))
        rnd (if (= (first hand) (second hand))
              pair-round
              (if (= (last hand) "s") suited-round offsuit-round))]
    (vector (key h) (update-vals act rnd))
  ))

(defn simplify-strat [strat]
  (ordered-map (map round-hand strat)))

(defn group-by-action [strat]
  (update-vals (group-by #(into {} (filter (comp pos? val) (val %))) strat) #(map first %)))

(defn act-str [label-fn act]
(str/join "/" (remove str/blank? (map (fn [[k v]] (if (> v 0) (str (label-fn k) "(" (round-two v) "%)"))) act))))

(defn group-adjacent
  [nums]
  (->> nums
       (sort-by #((comp - rank-value) (second (name %))))
       (map-indexed vector)
       (partition-by (fn [[i n]] (+ (rank-value (second (name n))) i)))
       (map (partial mapv second))))

(defn top? [h]
  (or (= h :AA) (= (- (rank-value (first (name h))) (rank-value (second (name h)))) 1)))

(defn abbreviate [hands]
  (if (= (count hands) 1)
    (name (first hands))
    (if (top? (first hands))
      (str (name (last hands)) "+")
      (str (name (first hands)) "-" (name (last hands))))))

(defn group-range [r]
  (update-vals (group-by #(hand-type (name %)) r) (partial group-by #(first (name %)))))

(defn abbrv-pairs [hands]
  (map abbreviate (group-adjacent (flatten (mapv val hands)))))

(defn abbrv-nopairs [hands]
  (map abbreviate (apply concat (map second (sort-by (fn [[k v]] ((comp - rank-value) k)) (update-vals hands group-adjacent))))))

(defn abbrv-range [range]
(as-> range r
 (group-range r)
 (update r :pair abbrv-pairs)
 (update r :suited abbrv-nopairs)
 (update r :offsuit abbrv-nopairs)
 ((juxt :pair :suited :offsuit) r)
 (flatten r)
 (str/join ", " r)))

(defn abbrv-strat
  ([strat] (abbrv-strat strat (comp str/capitalize name)))
  ([strat label-fn]
   (as-> strat r
     (update-vals r normalize-act)
     (group-by-action r)
     (update-vals r abbrv-range)
     (sort-by (fn [[k v]] (mapv #(- (get k % 0)) actions)) r)
     (into [] (keep (fn [[k v]]
                      (let [label (act-str label-fn k)]
                        (when-not (str/blank? label)
                          {:actions k :text (str label ": " v)}))))
           r))))

(defn brush-mix [{:keys [mix height]}]
  (update-vals mix #(round-two (* % (/ height 100)))))

(defn mix-boundaries [mix]
  (->> (butlast actions)
       (map #(get mix % 0))
       (reductions +)
       (map #(min 100 %))))

(defn move-boundary [mix index value]
  (let [bounds (map-indexed (fn [i bound]
                              (cond
                                (< i index) (min bound value)
                                (> i index) (max bound value)
                                :else value))
                            (mix-boundaries mix))
        edges (concat [0] bounds [100])]
    (zipmap actions (map - (rest edges) edges))))

(defn convert-fold [mix]
  (let [height (mix-height mix)]
    (if (pos? height) {:fold height} {})))

(defn keep-heights [strat]
  (ordered-map (map #(vector (first %) (convert-fold (second %))) strat)))

(defn paint-quiz-hand [guess answer hand brush]
  (let [reach (mix-height (get answer hand))
        total (mix-height brush)]
    (if (and (pos? reach) (pos? total)
             (every? #(and (js/Number.isFinite %) (>= % 0)) (vals brush)))
      (assoc guess hand (update-vals brush #(* reach (/ % total))))
      guess)))

;; Range-based encoding uses existing range compression functions

(defn encode-percentage
  "Encode percentage as integer with 2 decimal places (0-10000)"
  [pct]
  (Math/round (* pct 100)))

(defn decode-percentage
  "Decode percentage from integer back to float"
  [encoded]
  (/ encoded 100.0))

(defn encode-strategy
  "Encode strategy as diff from blank-strat to preserve empty vs fold distinction"
  [strat]
  (try
    (let [;; Only encode hands that differ from blank (empty actions)
          non-blank-hands (filter (fn [[hand actions]]
                                    (not (empty? actions))) strat)
          ;; Group hands by action profile, zero-filled over the canonical slots
          action-groups (group-by (fn [[hand act]]
                                    (zipmap actions (map #(get act % 0) actions)))
                                  non-blank-hands)
          encoded-groups (map (fn [[act hand-entries]]
                                (let [pcts (map #(encode-percentage (get act %)) actions)
                                      hands (map first hand-entries)
                                      range-str (abbrv-range hands)]
                                  (str (str/join "," pcts) ":" range-str))) action-groups)]
      (str/join "|" encoded-groups))
    (catch :default e
      (js/console.error "Error encoding strategy:" e)
      "")))

(defn decode-strategy
  "Decode strategy from range-compressed format using blank-strat baseline"
  [encoded-str]
  (if (str/blank? encoded-str)
    blank-strat
    (try
      (let [action-groups (str/split encoded-str #"\|")
            decoded-actions (mapcat (fn [group]
                                      (let [[action-str range-str] (str/split group #":" 2)
                                            pcts (map #(decode-percentage (js/parseInt %))
                                                      (str/split action-str #","))
                                            ;; Legacy 3-field links predate :allin and are
                                            ;; positional raise,call,fold; 4 fields follow
                                            ;; the canonical action order.
                                            slots (if (= (count pcts) 3) [:raise :call :fold] actions)
                                            hands (hand-ranges (str/split range-str #",\s*"))
                                            act (zipmap slots pcts)]
                                        (map #(vector (keyword %) act) hands))) action-groups)]
        (if (seq decoded-actions)
          (apply assoc blank-strat (flatten decoded-actions))
          blank-strat))
      (catch :default e
        (js/console.error "Error decoding strategy:" e encoded-str)
        blank-strat))))

