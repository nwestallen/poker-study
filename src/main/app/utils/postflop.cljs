(ns app.utils.postflop
  (:require [clojure.string :as str]
            [app.utils.scenario :as scenario]
            [app.utils.strategy :refer [all-fold]]
            [app.utils.tablelogic :as table]))

(def ^:private streets [:preflop :flop :turn :river])
(def ^:private action-params ["preflop_actions" "flop_actions" "turn_actions" "river_actions"])

(defn- parse-cards [text]
  (let [compact (-> (or text "") str/upper-case (str/replace #"[\s,/-]+" "") (str/replace "10" "T"))
        cards (mapv str/capitalize (re-seq #"[2-9TJQKA][CDHS]" compact))]
    (when (= (* 2 (count cards)) (count compact)) cards)))

(defn parse-board [text]
  (let [cards (parse-cards text)]
    (cond
      (nil? cards) {:error "Use a rank and suit for each card, like As Th 3s."}
      (not (#{0 3 4 5} (count cards))) {:error "Enter 3, 4 or 5 board cards, or leave the board blank."}
      (not= (count cards) (count (set cards))) {:error "Each board card must be unique."}
      :else {:cards cards})))

(defn- parse-hole-cards [hands board]
  (loop [entries (seq hands), used (set board), parsed {}]
    (if-let [[seat {:keys [cards face-down?]}] (first entries)]
      (let [[a b :as pair] (parse-cards cards)]
        (cond
          (str/blank? cards) (recur (next entries) used parsed)
          (not= 2 (count pair)) {:error (str "Enter two cards for " (name seat) ", like As Kh.")}
          (or (= a b) (some used pair)) {:error (str "Check " (name seat) " hole cards. Each card can appear only once.")}
          :else (recur (next entries) (into used pair)
                       (assoc parsed seat {:cards pair :face-down? (boolean face-down?)}))))
      {:hole-cards parsed})))

(defn- hole-cards-from-params [params]
  (into {} (for [seat scenario/positions
                 :let [text (.get params (str (name seat) "_cards"))]
                 :when (not (str/blank? text))]
             [seat {:cards (if-let [cards (parse-cards text)] (apply str cards) text)
                    :face-down? (= "1" (.get params (str (name seat) "_hidden")))}])))

(defn- groups [actions]
  (mapv #(-> % str/upper-case (str/replace #"^[-\s]+|[-\s]+$" "") (str/replace #"[-\s]+" "-"))
        (str/split actions #"/")))

(defn- join-groups [lines]
  (->> lines reverse (drop-while str/blank?) reverse (str/join " / ") str/trim))

(defn action-text [{:keys [actions board collected-pot]}]
  (let [lines (groups actions)
        dealt (count (:cards (parse-board board)))
        start (if (str/blank? collected-pot) 0 1)
        length (max (count lines) (- dealt start 1))]
    (->> (concat lines (repeat "")) (take length) (str/join " / ") str/triml)))

(defn from-params [params]
  (let [spot (scenario/from-params params)
        lines (mapv #(or (.get params %) "") action-params)
        lines (if (str/blank? (:collected-pot spot)) lines (subvec lines 1))
        board (or (.get params "board") "")
        {:keys [cards]} (parse-board board)]
    (assoc spot
           :at (some-> (.get params "at") parse-long)
           :actions (or (.get params "actions") (join-groups lines))
           :hole-cards (hole-cards-from-params params)
           :board (if cards (apply str cards) board))))

(defn- street-actions [{:keys [actions collected-pot]}]
  (cond->> (groups actions)
    (not (str/blank? collected-pot)) (into [""])))

(defn to-params [{:keys [strategy board hole-cards actions at] :as spot} encoded]
  (let [params (scenario/to-params (dissoc spot :actions) encoded)
        lines (street-actions spot)]
    (when (= strategy all-fold) (.delete params "strategy"))
    (when (seq board) (.set params "board" board))
    (doseq [seat scenario/positions
            :let [{:keys [cards face-down?]} (get hole-cards seat)]
            :when (seq cards)]
      (.set params (str (name seat) "_cards") cards)
      (when face-down? (.set params (str (name seat) "_hidden") "1")))
    (if (> (count lines) (count streets))
      (.set params "actions" actions)
      (doseq [[k v] (map vector action-params lines) :when (seq v)]
        (.set params k v)))
    (when (some? at) (.set params "at" at))
    params))

(defn- split-inline [actions board pot]
  (let [tokens (str/split (str/replace (str/upper-case actions) "/" " / ") #"[-\s]+")
        card-group? #(re-matches #"(?:[2-9TJQKA][CDHS])+" %)
        deals (filter card-group? tokens)
        append? (= 2 (count (first deals)))
        earlier (when append? (:cards (parse-board board)))]
    (cond
      (empty? deals) {:actions actions :board board}
      (or (and append? (empty? earlier))
          (not= (map count deals) (take (count deals) (if append? [2 2] [6 2 2]))))
      {:error "Enter three flop cards together, then one card per street."}
      :else
      (let [line (str/join " " (map #(if (card-group? %) "/" %) tokens))]
        {:actions (if (or append? (str/blank? pot)) line (str/replace-first line #"^/" ""))
         :board (apply str (concat earlier deals))}))))

(defn parse-input
  ([actions board pot] (parse-input actions board pot nil))
  ([actions board pot hands]
   (if (re-find #"[^a-zA-Z0-9./\s-]" actions)
     {:error "Expected action codes."}
     (let [hand (split-inline (str/trim actions) board pot)
           {:keys [cards error]} (parse-board (:board hand))
           holes (parse-hole-cards hands cards)
           lines (groups (or (:actions hand) ""))]
       (cond
         (:error hand) hand
         error {:error error}
         (:error holes) holes
         (> (count lines) (if (str/blank? pot) 4 3)) {:error "Actions can’t extend past the river."}
         :else (cond-> {:board (apply str cards) :actions (join-groups lines)}
                 hands (assoc :hole-cards (update-vals (:hole-cards holes) #(update % :cards str/join)))))))))

(defn hand-input [{:keys [board hole-cards] :as spot}]
  {:actions (action-text spot) :board board :hole-cards hole-cards})

(defn parse-hand [{:keys [collected-pot hole-cards] :as spot} {:keys [actions board] :as draft}]
  (let [seats (scenario/seats spot)
        hands (select-keys (:hole-cards draft) seats)
        hand (parse-input actions board collected-pot hands)]
    (if (:error hand)
      hand
      (assoc hand :hole-cards (merge (apply dissoc hole-cards seats) (:hole-cards hand))))))

(defn- seat-cards [seats hands]
  (into {} (for [seat seats
                 :let [{:keys [cards face-down?]} (get hands seat)]]
             [seat (if (or face-down? (nil? cards)) [nil nil] cards)])))

(defn- replay-street [spot previous i actions]
  (let [line (if (zero? i) actions (str/replace-first actions #"^((?:[XCF]-)*)R(?=[\d.])" "$1B"))]
    (if previous
      (table/next-street-states previous line)
      (scenario/table-states (cond-> (assoc spot :actions line)
                               (and (pos? i) (str/blank? (:collected-pot spot)))
                               (assoc :collected-pot "0"))))))

(defn timeline [{:keys [board hole-cards collected-pot] :as spot}]
  (let [{:keys [cards error]} (parse-board board)
        seats (scenario/seats spot)
        holes (parse-hole-cards (select-keys hole-cards seats) cards)
        pairs (seat-cards seats (:hole-cards holes))
        lines (street-actions spot)
        start (if (str/blank? collected-pot) 0 1)
        end (max start (- (count cards) 2))
        dealt [[] (vec (take 3 cards)) (vec (take 1 (drop 3 cards))) (vec (drop 4 cards))]]
    (loop [i start, table nil, rows [], states []]
      (if-let [problem (when table (table/street-error table))]
        {:states states :streets rows :hole-cards pairs :error problem}
        (let [actions (get lines i "")
              skip? (and (< i end) (str/blank? actions))
              street-states (if (and skip? (zero? i))
                              [(assoc (scenario/table-state (assoc spot :actions "" :collected-pot "0"))
                                      :active-seat nil)]
                              (replay-street spot table i actions))
              state (peek street-states)
              visible (into (get (peek states) :cards []) (dealt i))
              states (if (and (empty? states) (seq visible))
                       [(assoc (first street-states) :cards [] :active-seat nil)]
                       states)
              row {:street (streets i) :cards (dealt i) :history (:history state) :at (count states)}
              rows (conj rows row)
              states (into states (map #(assoc % :cards visible)) street-states)]
          (if (< i end)
            (recur (inc i) (if skip? table state) rows states)
            {:states states :streets rows :hole-cards pairs
             :error (cond
                      (> (count lines) (count streets)) "Actions can’t extend past the river."
                      error error
                      (:error holes) (:error holes)
                      (:error state) (:error state)
                      (some seq (drop (inc end) lines))
                      (str "Enter the " (name (streets (inc end))) " to continue."))}))))))

(defn table-state
  ([spot] (table-state (timeline spot) (:at spot)))
  ([{:keys [states streets hole-cards error]} at]
   (let [last-step (dec (count states))
         at (max 0 (min last-step (or at last-step)))
         state (states at)]
     (cond-> (assoc state :at at :last-step last-step :streets streets
                    :hole-cards (apply dissoc hole-cards (:folds state))
                    :last-actor (:active-seat (peek states)))
       error (assoc :error error)))))

(defn through-position [{:keys [actions] :as spot} {:keys [at cards hole-cards streets]}]
  (let [dealt (take-while #(<= (:at %) at) streets)
        visible (into {} (for [[seat [a b]] hole-cards :when (and a b)]
                           [seat {:cards (str a b) :face-down? false}]))
        prefix (fn [line {start :at history :history}]
                 (let [n (min (count history) (- at start))]
                   (str/join "-" (take n (str/split line #"-")))))]
    (-> spot
        (dissoc :at)
        (assoc :board (apply str cards)
               :hole-cards visible
               :actions (join-groups (map prefix (groups actions) dealt))))))
