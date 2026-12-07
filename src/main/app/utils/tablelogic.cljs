(ns app.utils.tablelogic
  (:require [clojure.string :as str]))

(defn chips [amount]
  (let [denominations [100 25 5 1]]
    (mapv quot (reductions rem amount denominations) denominations)))

(defn stack [counts]
  (->> counts
       (reductions + 0)
       (partition 2 1)
       (mapv (fn [[start end]] (range start end)))))

(def ^:private max-chip-images 256)

(defn stack-chips [amount]
  (let [layers (stack (reverse (chips amount)))]
    (take max-chip-images
          (mapcat (fn [color indexes] (map #(vector color %) indexes))
                  [:Blue :Red :Green :Black] layers))))

(defn- round-bb [n]
  (js/Number (.toPrecision n 15)))

(defn- seats-after [seats seat]
  (let [[before from-seat] (split-with #(not= % seat) seats)]
    (concat (rest from-seat) before)))

(defn- parse-action [token]
  (case token
    "F" [:fold]
    "X" [:check]
    "C" [:call]
    ("AI" "RAI") [:all-in]
    (when-let [[_ kind amount] (re-matches #"([BR])(\d+(?:\.\d+)?|\.\d+)" token)]
      (let [target (parse-double amount)]
        (when (js/Number.isFinite target)
          [(if (= kind "B") :bet :raise) target])))))

(defn- replay-action [seats stack-size {:keys [bets folds pending price min-raise] :as state} token]
  (let [seat (first pending)
        [kind amount] (parse-action token)
        target (case kind :all-in stack-size :call price amount)
        increase (when target (round-bb (- target price)))
        error (cond
                (nil? seat) "betting has already closed"
                (nil? kind) "unknown action"
                (and (= kind :check) (< (bets seat) price)) "there is a bet to call"
                (and (= kind :bet) (pos? price)) "a bet is already open, use R to raise"
                (and (= kind :raise) (zero? price)) "there is no bet to raise, use B to bet"
                (and amount (> amount stack-size)) "amount exceeds the stack"
                (and amount (not (pos? increase))) "amount must exceed the current bet"
                (and amount (< increase min-raise) (< amount stack-size))
                (str "minimum wager is " (round-bb (+ price min-raise)) " BB total"))]
    (cond
      error
      (reduced (assoc state :error (str "Action " (pr-str token) ": " error ".")))

      (= :fold kind)
      (let [folded (conj folds seat)
            hand-over? (= 1 (- (count seats) (count folded)))]
        (assoc state :folds folded :pending (when-not hand-over? (next pending))))

      (and target (pos? increase))
      (assoc state :bets (assoc bets seat target) :price target
             :min-raise (max min-raise increase)
             :pending (filterv #(and (not (folds %)) (< (bets %) stack-size))
                               (seats-after seats seat)))

      :else
      (cond-> (assoc state :pending (next pending))
        target (assoc-in [:bets seat] target)))))

(defn- setup-error [seats stack-size collected-pot]
  (let [positions (when (sequential? seats) (set seats))]
    (cond
      (not (and positions (<= 2 (count seats) 10)))
      "Choose a table size between 2 and 10 seats."

      (or (not= (count positions) (count seats))
          (not (every? positions (if (= 2 (count seats)) [:SB :BB] [:SB :BB :BTN]))))
      "Table positions must be distinct and include the button and both blinds."

      (not (and (js/Number.isFinite stack-size) (pos? stack-size)))
      "Enter a finite starting stack greater than zero."

      (and (some? collected-pot)
           (not (and (js/Number.isFinite collected-pot) (not (neg? collected-pot)))))
      "Enter a finite collected pot of zero or more big blinds.")))

(defn derive-table-state
  ([seats stack-size actions]
   (derive-table-state seats stack-size actions nil))
  ([seats stack-size actions collected-pot]
   (if-let [error (setup-error seats stack-size collected-pot)]
     {:stacks {} :bets {} :folds #{} :pot 0 :active-seat nil :button-seat nil :error error}
     (let [preflop? (nil? collected-pot)
           button (if (= 2 (count seats)) :SB :BTN)
           blinds (when preflop? {:SB 0.5 :BB 1})
           bets (into {} (map (fn [seat] [seat (min stack-size (get blinds seat 0))]) seats))
           price (reduce max 0 (vals bets))
           order (if preflop? seats (concat (seats-after seats button) [button]))
           seats-with-chips (filterv #(< (bets %) stack-size) order)
           pending (when (or (> (count seats-with-chips) 1)
                             (some #(< (bets %) price) seats-with-chips))
                     seats-with-chips)
           initial {:bets bets :folds #{} :price price :min-raise 1 :pending pending}
           tokens (when-not (str/blank? actions)
                    (remove str/blank? (map str/trim (str/split actions #"-"))))
           result (reduce (partial replay-action seats stack-size) initial tokens)
           bets (:bets result)]
       (cond-> {:stacks (update-vals bets #(round-bb (- stack-size %)))
                :bets bets :folds (:folds result) :active-seat (first (:pending result))
                :pot (round-bb (reduce + (or collected-pot 0) (vals bets))) :button-seat button}
         (:error result) (assoc :error (:error result)))))))

(def seatnames
  {
   :10 [:UTG :UTG1 :UTG2 :UTG3 :LJ :HJ :CO :BTN :SB :BB]
   :9 [:UTG :UTG1 :UTG2 :LJ :HJ :CO :BTN :SB :BB]
   :8 [:UTG :UTG1 :LJ :HJ :CO :BTN :SB :BB]
   :7 [:UTG :LJ :HJ :CO :BTN :SB :BB]
   :6 [:LJ :HJ :CO :BTN :SB :BB]
   :5 [:HJ :CO :BTN :SB :BB]
   :4 [:CO :BTN :SB :BB]
   :3 [:BTN :SB :BB]
   :2 [:SB :BB]
   })

