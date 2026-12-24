(ns app.utils.pokerstars
  (:require [clojure.string :as str]
            [app.utils.postflop :as postflop]
            [app.utils.scenario :as scenario]
            [app.utils.tablelogic :as table :refer [round-bb]]))

(defn- check [valid? message]
  (when-not valid?
    (throw (ex-info message {}))))

(defn- chips [text]
  (let [value (some-> text (str/replace #"^[$€£₹]|," "") parse-double)]
    (check (and (js/Number.isFinite value) (<= 0 value)) "Check the chip amounts.")
    value))

(defn- matches [pattern lines]
  (keep #(re-find pattern %) lines))

(defn- close? [n m]
  (< (abs (- n m)) 1e-8))

(defn- players [lines bb]
  (let [button (some-> (first (matches #"Seat #(\d+) is the button" lines)) second parse-long)
        tournament? (str/includes? (first lines) "Tournament")
        seated (for [[line number player stack] (matches #"^Seat (\d+): (.+) \((\S+) in chips.*" lines)
                     :when (or tournament? (not (str/ends-with? line "is sitting out")))]
                 {:number (parse-long number) :player player :stack (bb stack)})
        size (count seated)]
    (check (and (<= 2 size 10) (apply distinct? (map :number seated)) (apply distinct? (map :player seated)))
           "Expected 2 to 10 distinct players.")
    (check (some #{button} (map :number seated)) "Check the button seat.")
    (let [positions (scenario/seats {:table-size (str size)})
          dealer (if (= 2 size) :SB :BTN)
          clockwise (sort-by (juxt #(< (:number %) button) :number) seated)]
      (mapv #(assoc %1 :seat %2) clockwise (drop-while #(not= dealer %) (cycle positions))))))

(defn- blinds-and-antes [lines seats stacks bb small]
  (let [posts (matches #"^(.+): posts (?:the )?(.+?) (\S+)(?: and is all-in)?$" lines)
        antes (into {} (for [[_ player kind amount] posts :when (str/ends-with? kind "ante")]
                         [(seats player) (bb amount)]))
        ante (when (seq antes) (apply max (vals antes)))
        bba? (= #{:BB} (set (keys antes)))
        settings {:small-blind small :ante ante :big-blind-ante? bba?}]
    (check (or (empty? antes) bba? (= (set (keys antes)) (set (keys stacks))))
           "Expected an ante from everyone or the big blind.")
    (doseq [[_ player kind amount] posts
            :let [seat (seats player)
                  ante? (str/ends-with? kind "ante")]]
      (check (and seat (or ante? (= seat ({"small blind" :SB "big blind" :BB} kind))))
             "Check the blind positions. Extra blinds and straddles aren’t supported.")
      (let [forced (table/forced-bets seat (stacks seat) nil settings)]
        (check (close? (bb amount) (if ante? (:ante forced) (:bet forced))) "Check the posted blinds and antes.")))
    settings))

(defn- table-settings [lines]
  (let [[_ small big] (re-find #"\(([^\s/]+)\s*/\s*([^\s/)]+)" (first lines))
        blind (chips big)
        bb #(round-bb (/ (chips %) blind))
        small-blind (bb small)]
    (check (and (pos? blind) (pos? small-blind) (<= small-blind 1)) "Check the blind amounts.")
    (let [players (players lines bb)
          seats (into {} (map (juxt :player :seat) players))
          stacks (into {} (map (juxt :seat :stack) players))
          depth (key (apply max-key val (frequencies (vals stacks))))]
      {:seats seats :bb bb :numbers (into {} (map (juxt :number :seat) players))
       :spot (assoc (blinds-and-antes lines seats stacks bb small-blind)
                    :table-size (str (count players)) :stack-size depth
                    :stack-overrides (into {} (remove #(= depth (val %)) stacks))
                    :collected-pot nil :at nil)})))

(defn- cards [text]
  (or (postflop/parse-cards text) (throw (ex-info "Check the card ranks and suits." {}))))

(defn- add-pair [hands [seat text visibility]]
  (let [pair (cards text)]
    (check (and seat (= 2 (count pair))) "Check the hole cards and player names.")
    (when-let [previous (get hands seat)]
      (check (= (set pair) (set (:cards previous))) "Conflicting hole cards."))
    (assoc hands seat (cond-> {:cards pair :face-down? (= visibility :mucked)}
                        (= visibility :shown) (assoc :showdown? true)))))

(defn- hole-cards [{:keys [seats numbers]} lines summary]
  (let [reported (for [[_ number verb pair] (matches #"^Seat (\d+): .* (showed|mucked) \[([^\]]+)\]" summary)]
                   [(numbers (parse-long number)) pair (if (= verb "showed") :shown :mucked)])
        shows (for [[_ player pair] (matches #"^(.+): shows \[([^\]]+)\]" lines)]
                [(seats player) pair :shown])
        dealt (for [[_ player pair] (matches #"^Dealt to (.+) \[([^\]]+)\]" lines)]
                [(seats player) pair :dealt])]
    (reduce add-pair {} (concat reported shows dealt))))

(defn- awards [{:keys [seats numbers bb]} lines summary]
  (let [collected (for [[_ player amount] (matches #"^(.+) collected (\S+) from " lines)]
                    [(seats player) (bb amount)])
        won (for [[_ number amount] (matches #"^Seat (\d+): .* (?:won|collected) \(([^)]+)\)" summary)]
              [(numbers (parse-long number)) (bb amount)])]
    (not-empty (reduce (fn [totals [seat amount]]
                         (check seat "Check the winning seat.")
                         (update totals seat #(round-bb (+ (or % 0) amount))))
                       {} (or (seq collected) won)))))

(defn- deal [{:keys [board street] :as hand} line]
  (let [[_ label text] (re-matches #"\*\*\* (FLOP|TURN|RIVER) \*\*\* (.+)" line)
        next-street ({"FLOP" :flop "TURN" :turn "RIVER" :river} label)
        expected ({:preflop :flop :flop :turn :turn :river} street)
        board-cards (when text (cards (str/replace text #"[\[\]]" "")))]
    (check (and next-street (= expected next-street)
                (= (count board-cards) ({:flop 3 :turn 4 :river 5} next-street))
                (= board (take (count board) board-cards)))
           "Check the order and cards of each deal.")
    (assoc hand :board board-cards :street next-street)))

(defn- action [{:keys [seats bb]} line]
  (when-let [[_ player verb tail] (re-matches #"(.+): (folds|checks|calls|bets|raises)\b(.*)" line)]
    (let [[_ amount all-in] (re-matches #" (?:\S+ to )?(\S+)( and is all-in)?" tail)
          wager (when (#{"calls" "bets" "raises"} verb) (bb amount))
          code (if all-in "AI"
                   (case verb
                     "folds" "F" "checks" "X" "calls" "C"
                     "bets" (str "B" wager) "raises" (str "R" wager)))]
      {:seat (seats player) :code code :wager wager :call? (= verb "calls")})))

(defn- play [table lines]
  (reduce (fn [{:keys [street] :as hand} line]
            (cond
              (re-find #"^\*\*\* SHOW ?DOWN \*\*\*" line) hand
              (str/starts-with? line "***") (deal hand line)
              :else (if-let [move (action table line)]
                      (update-in hand [:moves street] (fnil conj []) move)
                      hand)))
          {:street :preflop :board [] :moves {}} lines))

(defn- validate [spot moves summary bb]
  (let [{:keys [streets states error]} (postflop/timeline spot)
        {:keys [result]} (peek states)
        [_ pot] (first (matches #"^Total pot (\S+)" summary))
        [_ rake] (first (matches #"\bRake (\S+)" summary))]
    (check (nil? error) error)
    (doseq [{:keys [street at history]} (butlast streets)
            :let [end (states (+ at (count history)))]]
      (check (and (nil? (:active-seat end)) (pos? (:pot end)))
             (str "Missing " (name street) " actions.")))
    (doseq [{:keys [street at history]} streets
            [i {:keys [seat bet]}] (map-indexed vector history)]
      (let [{actor :seat :keys [wager call?]} (get-in moves [street i])
            previous (get-in states [(+ at i) :bets seat])]
        (check (= seat actor) (str "Expected " (name seat) " to act on the " (name street) "."))
        (when wager
          (check (close? wager (if call? (- bet previous) bet)) (str "Check the " (name seat) " wager.")))))
    (check result "The hand history ends before the hand is complete.")
    (when pot (check (close? (bb pot) (:pot result)) "The total pot doesn’t match the betting."))
    (when (:awards spot)
      (check (= (:awards spot) (:awards result)) "Check the collected amounts and winning seats.")
      (when rake
        (check (close? (bb rake) (or (:rake result) 0)) "The payouts don’t match the pot and rake.")))
    spot))

(defn parse [text]
  (try
    (let [lines (remove str/blank? (map str/trim (str/split-lines text)))
          [setup body] (split-with #(not= "*** HOLE CARDS ***" %) lines)
          [actions summary] (split-with #(not= "*** SUMMARY ***" %) (rest body))]
      (check (and (seq setup) (seq body) (re-find #"Hold['’]em No Limit" (first setup)))
             "Enter a PokerStars no-limit Hold’em hand history.")
      (check (= 1 (count (filter #{"*** HOLE CARDS ***"} lines))) "Import one hand at a time.")
      (let [{:keys [spot bb] :as table} (table-settings setup)
            {:keys [board moves]} (play table actions)
            hand (assoc spot :board board :actions (update-vals moves #(mapv :code %))
                        :hole-cards (hole-cards table actions summary)
                        :awards (awards table actions summary))]
        (validate hand moves summary bb)))
    (catch cljs.core/ExceptionInfo e
      {:error (ex-message e)})))
