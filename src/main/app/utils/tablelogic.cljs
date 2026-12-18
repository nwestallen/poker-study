(ns app.utils.tablelogic)

(def ^:private max-chip-images 256)

(defn stack-chips [amount]
  (let [denominations [100 25 5 1]
        counts (mapv quot (reductions rem amount denominations) denominations)
        colors (mapcat repeat (reverse counts) [:Blue :Red :Green :Black])]
    (map-indexed (fn [layer color] [color layer]) (take max-chip-images colors))))

(defn round-bb [n]
  (js/Number (.toPrecision n 15)))

(defn action-codes [text]
  (vec (re-seq #"/|[^/\s-]+" text)))

(defn- parse-action [token]
  (or ({"F" [:fold] "X" [:check] "C" [:call] "AI" [:all-in] "RAI" [:all-in]} token)
      (when-let [[_ kind digits] (re-matches #"([BR])(\d+(?:\.\d+)?|\.\d+)" token)]
        (let [amount (js/Number digits)]
          (when (js/Number.isFinite amount)
            [(if (= kind "B") :bet :raise) amount])))))

(defn- play [{:keys [bet limit action] :as player} token price min-raise]
  (let [[kind amount] (parse-action token)
        total (case kind :call (min price limit) :all-in limit (:bet :raise) amount bet)
        raise-by (round-bb (- total price))
        error (cond
                (nil? player) "betting has already closed"
                (nil? kind) "unknown action"
                (and (= kind :check) (< bet price)) "there is a bet to call"
                (and (= kind :bet) (pos? price)) "a bet is already open, use R to raise"
                (and (= kind :raise) (zero? price)) "there is no bet to raise, use B to bet"
                (and amount (> total limit)) "amount exceeds the stack"
                (and amount (not (pos? raise-by))) "amount must exceed the current bet"
                (and (pos? raise-by) action (< (round-bb (- price bet)) min-raise))
                "betting has not reopened for a raise"
                (and amount (< raise-by min-raise) (< total limit))
                (str "minimum wager is " (round-bb (+ price min-raise)) " BB total"))]
    (if error
      {:error (str "Action " (pr-str token) ": " error ".")}
      {:player (assoc player :action (if (and (= kind :call) (= bet price)) :check kind) :bet total)
       :min-raise (max min-raise raise-by)})))

(defn- setup-error [seats depth-at pot ante]
  (let [valid-amount? #(and (js/Number.isFinite %) (<= 0 %))]
    (cond
      (not (and (sequential? seats) (<= 2 (count seats) 10)))
      "Choose a table size between 2 and 10 seats."
      (not (and (apply distinct? seats)
                (every? (set seats) (if (= 2 (count seats)) [:SB :BB] [:SB :BB :BTN]))))
      "Table positions must be distinct and include the button and both blinds."
      (not (every? #(and (js/Number.isFinite %) (pos? %)) (map depth-at seats)))
      "Enter a finite starting stack greater than zero."
      (and (some? pot) (not (valid-amount? pot)))
      "Enter a finite collected pot of zero or more big blinds."
      (and (nil? pot) (some? ante) (not (valid-amount? ante)))
      "Enter a finite ante of zero or more big blinds.")))

(defn forced-bets [seat depth pot {:keys [ante big-blind-ante? small-blind]}]
  (let [blind (if (nil? pot) (get {:SB (or small-blind 0.5) :BB 1} seat 0) 0)
        paid (when (and (nil? pot) (pos? (or ante 0)))
               (if big-blind-ante?
                 (when (= seat :BB) (min ante (max 0 (round-bb (- depth blind)))))
                 (min ante depth)))
        limit (if (some? paid) (round-bb (- depth paid)) depth)]
    {:ante (or paid 0) :limit limit :bet (min blind limit)}))

(defn- snapshot [{:keys [pot contributions] :as street} limits players actor history error]
  (let [folds (set (for [[seat player] players :when (= :fold (:action player))] seat))
        wagers (update-vals players :bet)
        matched (when-not actor (second (sort > (vals wagers))))
        excess (when matched (some (fn [[seat bet]] (when (> bet matched) seat)) wagers))
        bets (if excess (assoc wagers excess matched) wagers)]
    (cond-> (assoc street :bets bets :folds folds :active-seat actor :history history
                   :contributions (merge-with #(round-bb (+ %1 %2)) contributions bets)
                   :stacks (merge-with #(round-bb (- %1 %2)) limits bets)
                   :pot (round-bb (reduce + pot (vals bets))))
      excess (assoc :returned {excess (round-bb (- (wagers excess) matched))})
      error (assoc :error error))))

(defn- play-street [seats opening actions pot contributions]
  (let [button (if (= 2 (count seats)) :SB :BTN)
        ring (cycle seats)
        order (if (nil? pot) ring (rest (drop-while #(not= button %) ring)))
        bring-in (if (nil? pot) 1 0)
        limits (update-vals opening :limit)
        collected (or pot (reduce + (map :ante (vals opening))))
        street {:seats seats :button-seat button :collected-pot (round-bb collected)
                :pot collected :contributions contributions}]
    (loop [players opening, order order, min-raise 1, history [], states [], [token & more] actions]
      (let [[turn & opponents] (for [[seat :as turn] (take (count seats) (iterate rest order))
                                     :let [{:keys [bet limit action]} (players seat)]
                                     :when (and (< bet limit) (not= :fold action))]
                                 turn)
            price (reduce max (if opponents bring-in 0) (map :bet (vals players)))
            [seat & remaining] turn
            {:keys [bet action] :as current} (players seat)
            actor (when (or (< bet price) (and opponents (nil? action))) seat)
            {:keys [player error] next-min :min-raise} (when token (play (when actor current) token price min-raise))
            states (conj states (snapshot street limits players actor history error))]
        (if player
          (recur (assoc players actor player) remaining next-min
                 (conj history {:seat actor :action (:action player) :bet (:bet player)}) states more)
          states)))))

(defn opening-states [seats depth actions pot options]
  (let [depth-at (if (map? depth) depth (constantly depth))]
    (if-let [error (setup-error seats depth-at pot (:ante options))]
      [{:seats seats :stacks {} :bets {} :folds #{} :collected-pot 0 :pot 0
        :active-seat nil :button-seat nil :history [] :error error}]
      (let [opening (zipmap seats (map #(forced-bets % (depth-at %) pot options) seats))
            contributions (when-not (:big-blind-ante? options) (update-vals opening :ante))]
        (play-street seats opening actions pot contributions)))))

(defn derive-table-state [seats depth actions & [pot options]]
  (peek (opening-states seats depth (action-codes actions) pot options)))

(defn street-error [{:keys [seats folds active-seat error]}]
  (cond
    error error
    active-seat "Finish betting before dealing the next street."
    (< (- (count seats) (count folds)) 2) "Only one player remains in the hand."))

(defn next-street-states [{:keys [seats stacks folds pot] :as table} actions]
  (if-let [error (street-error table)]
    [(assoc table :error error)]
    (let [opening (into {} (for [seat seats]
                             [seat (cond-> {:limit (stacks seat) :bet 0}
                                     (contains? folds seat) (assoc :action :fold))]))]
      (play-street seats opening actions pot (:contributions table)))))

(defn next-street [table actions]
  (peek (next-street-states table (action-codes actions))))

(def seatnames
  (let [early [:UTG :UTG1 :UTG2 :UTG3]
        six-max [:LJ :HJ :CO :BTN :SB :BB]]
    (into {} (for [n (range 2 11)]
               [(str n) (vec (concat (take (- n 6) early) (take-last n six-max)))]))))

