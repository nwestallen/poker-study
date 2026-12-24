(ns app.components.equity
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [helix.hooks :as hooks]
            [shadow.css :refer [css]]
            [app.components.felt :refer [Board TableCenter]]
            [app.components.holdingpicker :refer [HoldingPicker]]
            [app.components.pokerseat :refer [Seat SeatIcon]]
            [app.components.pokertable :refer [PokerTable]]
            [app.components.studylayout :refer [StudyLayout]]
            [app.utils.equity :as equity]
            [app.utils.equity.input :as input]
            [app.utils.tablelogic :refer [seatnames]]))

(defn- percent [n]
  (if (some? n) (str (.toFixed n 2) "%") "—"))

(defnc EquitySeat [{:keys [seat holding result selected? on-select]}]
  (let [title (name seat)
        cards (when (vector? holding) holding)
        subtitle (cond
                   result (str (.toFixed (:equity-pct result) 1) "%")
                   (map? holding) "Range"
                   (= :random holding) "Random"
                   :else "Cards")]
    (d/button {:type "button" :aria-label (str "Edit " title " hand") :aria-pressed selected?
               :class-name (css :block :w-full :rounded-lg :cursor-pointer [:hover :opacity-80])
               :on-click #(on-select seat)}
      ($ Seat {:title title :cards (or cards [nil nil])}
        ($ SeatIcon {:title title :active selected? :subtitle subtitle
                     :description (str title ", " subtitle)})))))

(defnc EquityTable [{:keys [seats hands board target results on-select]}]
  (d/section {:aria-label "Equity table"
              :class-name (css :w-full :rounded-xl :border :border-gray-300 :shadow-sm
                               [:portrait :mx-auto :max-w-md])}
    ($ PokerTable
      {:seats (for [seat seats]
                {:id (name seat)
                 :player ($ EquitySeat {:seat seat :holding (hands seat) :selected? (= seat target)
                                        :result (get results seat) :on-select on-select})})
       :board ($ TableCenter
                (d/button {:type "button" :aria-label "Edit board" :aria-pressed (= :board target)
                           :class-name (css :w-full :font-semibold :rounded-md :cursor-pointer
                                            [:hover :underline] {:font-size "clamp(0.75rem, 3cqw, 1rem)"})
                           :on-click #(on-select :board)}
                  (if (seq board)
                    ($ Board {:cards (take 5 (distinct board))})
                    "Set board")))})))

(defnc HoldingInput [{:keys [seat value selected? on-select on-change]}]
  (let [board? (= seat :board)]
    (d/input {:type "text" :value (or value "") :auto-complete "off" :auto-capitalize "off"
              :spell-check false :auto-correct "off"
              :aria-label (if board? "Board" (str (name seat) " cards or range"))
              :placeholder (if board? "Preflop" "Random")
              :class [(css :w-full :min-w-0 :p-2 :rounded-md :border :text-charcoal :bg-white
                           [:focus :outline :outline-2 :outline-charcoal] [:narrow :text-base])
                      (if selected? (css :border-charcoal) (css :border-gray-300))]
              :on-focus #(on-select seat)
              :on-change #(on-change seat (.. % -target -value))})))

(defnc Players [{:keys [seats fields target results on-select on-change]}]
  (let [field (fn [seat]
                ($ HoldingInput {:seat seat :value (fields seat) :selected? (= target seat)
                                 :on-select on-select :on-change on-change}))]
    (d/div {:class-name (css :grid :gap-2 :min-w-0 :text-sm :container-inline)}
      (d/label {:class-name (css :flex :gap-3 :items-center :font-semibold)}
        "Board" (field :board))
      (d/table {:aria-label "Player equities"
                :class-name (css :w-full :text-right {:table-layout "fixed" :font-variant-numeric "tabular-nums"}
                                 ["@container (max-width: 27rem)" :text-xs])}
        (d/thead
          (d/tr {:class-name (css :h-8 :border-b :border-gray-300)}
            (d/th {:scope "col" :class-name (css :w-14 :text-left ["@container (max-width: 27rem)" :w-10])} "Seat")
            (d/th {:scope "col" :class-name (css :text-left)} "Cards or range")
            (for [label ["Win" "Tie" "Equity"]]
              (d/th {:scope "col" :key label
                     :class-name (css :w-20 ["@container (max-width: 27rem)" {:width "4.25rem"}]
                                      ["@container (max-width: 23rem)" {:width "3.65rem"}])}
                label))))
        (d/tbody
          (for [seat seats
                :let [{:keys [win-pct tie-pct equity-pct]} (get results seat)]]
            (d/tr {:key (name seat) :class-name (css :border-b :border-gray-200)}
              (d/th {:scope "row" :class-name (css :text-left)}
                (d/button {:type "button" :class-name (css :font-bold :cursor-pointer [:hover :underline])
                           :on-click #(on-select seat)}
                  (name seat)))
              (d/td {:class-name (css :py-1.5)} (field seat))
              (d/td (percent win-pct))
              (d/td (percent tie-pct))
              (d/td {:class-name (css :font-bold :pl-1)}
                (percent equity-pct)
                (when equity-pct
                  (d/div {:class-name (css :h-1.5 :rounded-full :overflow-hidden :bg-gray-200 :mt-1)}
                    (d/div {:class-name (css :h-full :bg-blue)
                            :style {:width (str equity-pct "%")}})))))))))))

(defn- calculate! [seats {:keys [hands board]} set-result!]
  (let [step! (delay (equity/calculation (mapv hands seats) board))
        timer (volatile! nil)]
    (letfn [(batch! []
              (try
                (let [advance! @step!
                      deadline (+ (js/performance.now) 12)]
                  (loop []
                    (if-let [result (advance!)]
                      (set-result! (update result :players #(zipmap seats %)))
                      (if (< (js/performance.now) deadline)
                        (recur)
                        (vreset! timer (js/setTimeout batch! 0))))))
                (catch :default e
                  (set-result! {:error (ex-message e)}))))]
      (vreset! timer (js/setTimeout batch! 0))
      #(js/clearTimeout @timer))))

(defnc Equity []
  {:helix/features {:fast-refresh true}}
  (let [[size set-size!] (hooks/use-state "2")
        [fields set-fields!] (hooks/use-state {})
        [target set-target!] (hooks/use-state :SB)
        [picker-mode set-mode!] (hooks/use-state nil)
        [result set-result!] (hooks/use-state nil)
        seats (seatnames size)
        {:keys [board hands error] :as spot} (hooks/use-memo [seats fields] (input/parse seats fields))
        mode (or picker-mode (if (map? (hands target)) :range :cards))
        picker (hooks/use-ref nil)
        select! (fn [seat]
                  (set-target! seat)
                  (set-mode! nil))
        edit! (fn [seat]
                (select! seat)
                (.scrollIntoView @picker #js {:block "nearest"}))
        change! (fn [seat text]
                  (set-fields! (assoc fields seat text))
                  (set-result! nil))
        resize! (fn [size]
                  (when-not (some #{target} (conj (seatnames size) :board)) (select! :SB))
                  (set-size! size)
                  (set-result! nil))
        reset! (fn []
                 (set-target! :SB)
                 (set-mode! nil)
                 (set-fields! {})
                 (set-result! nil))
        pending? (= result :pending)]
    (hooks/use-effect
     [pending? seats spot]
     (when pending? (calculate! seats spot set-result!)))
    ($ StudyLayout
      (d/form {:class-name (css :col-span-full :grid :items-start :gap-4 :text-charcoal :w-full :mx-auto :min-w-0
                                :grid-cols-1 [:desktop :grid-cols-2 :gap-6 :max-w-7xl])
               :on-submit #(do (.preventDefault %) (set-result! (if error {:error error} :pending)))}
        (d/header {:class-name (css :col-span-full :flex :items-center :gap-3 :flex-wrap)}
          (d/h2 {:class-name (css :mr-auto :text-2xl :font-bold [:narrow :text-xl])} "Equity calculator")
          (d/label {:class-name (css :flex :gap-2 :items-center :font-semibold :text-sm)}
            "Players"
            (d/select {:class-name (css :border :border-gray-300 :rounded-md :px-2 :py-1.5 :bg-white :text-base)
                       :value size :on-change #(resize! (.. % -target -value))}
              (for [n (range 2 11)] (d/option {:key n :value n} n))))
          (d/button {:type "button" :on-click reset!
                     :class-name (css :text-sm :font-semibold :py-2 :px-3 :rounded-md :bg-gray-100
                                      [:hover :cursor-pointer :bg-gray-200])}
            "Reset"))
        (d/div {:class-name (css :grid :min-w-0 :gap-4)}
          ($ EquityTable {:seats seats :hands hands :board board :target target
                          :results (:players result) :on-select edit!})
          ($ Players {:seats seats :fields fields :target target :results (:players result)
                      :on-select select! :on-change (fn [seat text] (set-mode! nil) (change! seat text))})
          (d/div {:class-name (css :flex :items-center :gap-3 :flex-wrap)}
            (d/button {:type "submit" :disabled pending?
                       :class-name (css :rounded-lg :shadow-sm :bg-charcoal :px-4 :py-2.5 :text-white :font-bold
                                        [:enabled-hover :bg-slate :cursor-pointer] [:disabled :opacity-50])}
              (if pending? "Calculating…" "Calculate equity"))
            (when pending?
              (d/button {:type "button" :on-click #(set-result! nil)
                         :class-name (css :text-sm :font-semibold :cursor-pointer [:hover :underline])}
                "Cancel"))
            (when-let [problem (:error result)]
              (d/p {:role "alert" :class-name (css :text-maroon :text-sm)} problem))
            (when-let [trials (:trials result)]
              (d/p {:role "status" :class-name (css :text-slate :text-sm)}
                (if (= :exact (:method result))
                  (str "Exact · " (.toLocaleString trials) (if (= trials 1) " deal" " deals"))
                  (str "Monte Carlo · " (.toLocaleString trials) " samples"))))))
        (d/div {:ref picker :class-name (css :min-w-0)}
          ($ HoldingPicker {:seats seats :hands hands :board board :target target :mode mode
                            :on-select select! :on-mode set-mode!
                            :on-change #(do (set-mode! mode) (change! target %))}))))))
