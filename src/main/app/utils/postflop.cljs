(ns app.utils.postflop
  (:require [clojure.string :as str]
            [app.utils.resolution :as resolution]
            [app.utils.scenario :as scenario]
            [app.utils.strategy :refer [all-fold]]
            [app.utils.tablelogic :as table]))

(def streets [:preflop :flop :turn :river])

(defn- action-streets [pot]
  (if (nil? pot) streets (subvec streets 1)))

(defn- deals [cards]
  [[] (vec (take 3 cards)) (vec (take 1 (drop 3 cards))) (vec (drop 4 cards))])

(defn parse-cards [text]
  (let [compact (-> (or text "") str/upper-case (str/replace #"[\s,/-]+" "") (str/replace "10" "T"))
        cards (mapv str/capitalize (re-seq #"[2-9TJQKA][CDHS]" compact))]
    (when (= (* 2 (count cards)) (count compact)) cards)))

(defn- board-error [cards]
  (cond
    (nil? cards) "Use a rank and suit for each card."
    (not (#{0 3 4 5} (count cards))) "Enter 3, 4 or 5 board cards, or leave the board blank."
    (not= (count cards) (count (set cards))) "Each board card must be unique."))

(defn parse-board [text]
  (let [cards (parse-cards text)]
    (if-let [error (board-error cards)] {:error error} {:cards cards})))

(defn- hole-error [hands board]
  (loop [entries (seq hands), used (set board)]
    (when-let [[seat {:keys [cards]}] (first entries)]
      (cond
        (not= 2 (count cards)) (str "Enter two cards for " (name seat) ".")
        (or (apply = cards) (some used cards)) (str "Check " (name seat) " hole cards. Each card can appear only once.")
        :else (recur (next entries) (into used cards))))))

(defn- hole-hand [{text :cards :keys [face-down? showdown?]}]
  (cond-> {:cards (or (parse-cards text) [text]) :face-down? (boolean face-down?)}
    showdown? (assoc :showdown? true)))

(defn- street-actions [fields]
  (into {} (for [[street text] fields
                 :when (not (str/blank? text))
                 :let [codes (table/action-codes (str/upper-case text))]
                 :when (seq codes)]
             [street codes])))

(defn- action-param [street]
  (str (name street) "_actions"))

(defn- seat-params [params seat]
  (let [param #(.get params (str (name seat) %))
        text (param "_cards")]
    (when-not (str/blank? text)
      [seat (hole-hand {:cards text :face-down? (= "1" (param "_hidden"))
                        :showdown? (= "1" (param "_showdown"))})])))

(defn from-params [params]
  (let [spot (scenario/from-params params)
        rounds (action-streets (:collected-pot spot))
        lines (if-let [legacy (.get params "actions")]
                (zipmap rounds (str/split legacy #"/" (count rounds)))
                (into {} (for [street streets] [street (.get params (action-param street))])))
        board (.get params "board")]
    (assoc spot
           :at (some-> (.get params "at") parse-long)
           :actions (street-actions lines)
           :board (or (parse-cards board) [board])
           :awards (not-empty (into {} (for [seat scenario/positions
                                             :let [amount (scenario/parse-stack (.get params (str (name seat) "_won")))]
                                             :when amount]
                                         [seat amount])))
           :hole-cards (into {} (keep #(seat-params params %) scenario/positions)))))

(defn to-params [{:keys [strategy board hole-cards actions awards at] :as spot} encoded]
  (let [params (scenario/to-params spot (when-not (= strategy all-fold) encoded))]
    (when (seq board) (.set params "board" (str/join board)))
    (doseq [seat scenario/positions
            :let [{:keys [cards face-down? showdown?]} (get hole-cards seat)]
            :when (seq cards)]
      (.set params (str (name seat) "_cards") (str/join cards))
      (when face-down? (.set params (str (name seat) "_hidden") "1"))
      (when showdown? (.set params (str (name seat) "_showdown") "1")))
    (doseq [[seat amount] awards]
      (.set params (str (name seat) "_won") amount))
    (doseq [street streets :let [codes (get actions street)] :when (seq codes)]
      (.set params (action-param street) (str/join "-" codes)))
    (when (some? at) (.set params "at" at))
    params))

(defn board-fields [cards]
  (zipmap (rest streets) (map str/join (rest (deals cards)))))

(defn hand-input [{:keys [actions collected-pot board hole-cards]}]
  (let [rounds (if (:preflop actions) streets (action-streets collected-pot))]
    {:actions (into {} (for [street rounds] [street (str/join "-" (get actions street))]))
     :board (board-fields board)
     :hole-cards (update-vals hole-cards #(update % :cards str/join))}))

(defn- parse-board-fields [{:keys [flop turn river]}]
  (let [flop-cards (parse-cards flop)
        turn-cards (parse-cards turn)
        river-cards (parse-cards river)]
    (cond
      (and (not-every? str/blank? [flop turn river]) (not= 3 (count flop-cards))) {:error "Enter three flop cards."}
      (and (not-every? str/blank? [turn river]) (not= 1 (count turn-cards))) {:error "Enter one turn card."}
      (and (not (str/blank? river)) (not= 1 (count river-cards))) {:error "Enter one river card."}
      :else {:board (into flop-cards (concat turn-cards river-cards))})))

(defn- inline-deal? [code]
  (re-matches #"(?:[2-9TJQKA][CDHS])+" code))

(defn- import-sequence [rounds codes board]
  (loop [[code & more] codes, [street & later :as remaining] rounds, actions {}, cards board]
    (cond
      (nil? street) {:error "Actions can’t extend past the river."}
      (nil? code) {:actions actions :board cards}
      (= "/" code) (recur more later actions cards)
      (inline-deal? code)
      (let [deal (parse-cards code)
            opening? (and (= street :flop) (= rounds remaining) (empty? actions) (= 3 (count deal)))
            next-rounds (if opening? remaining later)
            offset ({:flop 0 :turn 3 :river 4} (first next-rounds))]
        (cond
          (or (nil? offset) (not= (count deal) (if (zero? offset) 3 1)) (< (count cards) offset))
          {:error "Enter three flop cards together, then one card per street."}
          (= offset (count cards)) (recur more next-rounds actions (into cards deal))
          (= deal (subvec cards offset (+ offset (count deal)))) (recur more next-rounds actions cards)
          :else {:error "Inline cards conflict with the board."}))
      :else (recur more remaining (update actions street (fnil conj []) code) cards))))

(defn- parse-action-fields [fields board pot]
  (let [actions (street-actions fields)
        rounds (action-streets pot)
        combined? #(or (= "/" %) (inline-deal? %))]
    (cond
      (some #(re-find #"[^a-zA-Z0-9./\s-]" %) (vals fields)) {:error "Expected action codes."}
      (not-any? combined? (mapcat val actions)) {:actions actions :board board}
      (= (keys actions) [(first rounds)]) (import-sequence rounds (get actions (first rounds)) board)
      :else {:error "Enter actions for one street per field."})))

(defn- same-play? [spot hand]
  (and (= (:actions spot) (:actions hand))
       (= (:board spot) (:board hand))
       (= (update-vals (:hole-cards spot) :cards) (update-vals (:hole-cards hand) :cards))))

(defn parse-hand [spot draft]
  (let [seats (scenario/seats spot)
        {:keys [board error]} (parse-board-fields (:board draft))
        hand (when-not error (parse-action-fields (:actions draft) board (:collected-pot spot)))
        hands (into {} (for [seat seats
                             :let [pair (get-in draft [:hole-cards seat])]
                             :when (not (str/blank? (:cards pair)))]
                         [seat (hole-hand pair)]))]
    (if-let [problem (or error (:error hand) (board-error (:board hand)) (hole-error hands (:board hand)))]
      {:error problem}
      (let [parsed (assoc hand :hole-cards (merge (apply dissoc (:hole-cards spot) seats) hands))]
        (cond-> parsed
          (and (:awards spot) (not (same-play? spot parsed))) (assoc :awards nil))))))

(defn- seat-cards [{:keys [seats folds result]} hands]
  (into {} (for [seat seats :when (not (folds seat))
                 :let [{:keys [cards face-down? showdown?]} (get hands seat)
                       hidden? (or face-down? (and showdown? (not= :showdown (:type result))))]]
             [seat (if (or hidden? (nil? cards)) [nil nil] cards)])))

(defn- opening-bet [codes]
  (let [i (count (take-while #{"X" "C" "F"} codes))]
    (if-let [code (get codes i)]
      (assoc codes i (str/replace-first code #"^R(?=[\d.])" "B"))
      codes)))

(defn- replay [{:keys [actions board hole-cards collected-pot] :as spot}]
  (let [seats (scenario/seats spot)
        stacks (scenario/starting-stacks spot)
        open-street #(table/opening-states seats stacks %1 %2 spot)
        error (board-error board)
        cards (if error [] board)
        hands (select-keys hole-cards seats)
        hole-problem (hole-error hands cards)
        hand {:starting-stacks stacks :hole-cards (when-not hole-problem hands)}
        start (if (nil? collected-pot) 0 1)
        end (max start (- (count cards) 2))
        dealt (deals cards)]
    (loop [i start, table nil, rows [], states []]
      (if-let [problem (when table (table/street-error table))]
        (assoc hand :states states :streets rows :error problem)
        (let [street (streets i)
              codes (get actions street [])
              preflop (when (zero? i) (open-street codes nil))
              skip? (and (< i end) (empty? codes) (or (pos? i) (:active-seat (peek preflop))))
              street-states (cond
                              (and skip? (zero? i)) [(assoc (first (open-street [] 0)) :active-seat nil)]
                              (zero? i) preflop
                              table (table/next-street-states table (opening-bet codes))
                              :else (open-street (opening-bet codes) (or collected-pot 0)))
              state (peek street-states)
              visible (into (get (peek states) :cards []) (dealt i))
              states (if (and (empty? states) (seq visible))
                       [(assoc (first street-states) :cards [] :active-seat nil)]
                       states)
              row {:street street :cards (dealt i) :history (:history state) :at (count states)}
              rows (conj rows row)
              states (into states (map #(assoc % :cards visible)) street-states)]
          (if (< i end)
            (recur (inc i) (if skip? table state) rows states)
            (assoc hand :states states :streets rows
                   :error (cond
                            (and (pos? start) (:preflop actions)) "Clear preflop actions when using a starting pot."
                            (some #{"/"} (:river actions)) "Actions can’t extend past the river."
                            :else (or error hole-problem (:error state)
                                      (when (some actions (drop (inc end) streets))
                                        (str "Enter the " (name (streets (inc end))) " to continue.")))))))))))

(defn timeline [spot]
  (let [{:keys [states error] :as hand} (replay spot)]
    (if error
      hand
      (update-in hand [:states (dec (count states))] resolution/settle spot))))

(defn table-state
  ([spot] (table-state (timeline spot) (:at spot)))
  ([{:keys [states streets hole-cards starting-stacks error]} at]
   (let [last-step (dec (count states))
         at (max 0 (min last-step (or at last-step)))
         state (states at)]
     (cond-> (assoc state :at at :last-step last-step :streets streets :starting-stacks starting-stacks
                    :hole-cards (seat-cards state hole-cards)
                    :last-actor (:active-seat (peek states)))
       error (assoc :error error)))))

(defn through-position [{:keys [actions awards] :as spot} {:keys [at cards hole-cards streets result]}]
  (let [visible (for [[seat [a b]] hole-cards :when (and a b)] seat)
        played (into {} (for [{:keys [street history] start :at} streets
                              :let [n (min (count history) (- at start))]
                              :when (pos? n)]
                          [street (subvec (get actions street) 0 n)]))]
    (-> spot
        (dissoc :at)
        (assoc :board cards :hole-cards (select-keys (:hole-cards spot) visible) :actions played
               :awards (when result awards)))))
