(ns app.components.handreplayer
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [helix.hooks :as hooks]
            [shadow.css :refer [css]]
            [app.components.scenario :refer [Scenario]]
            [app.components.madehands :refer [MadeHands]]
            [app.components.tableform :refer [TableForm]]
            [app.components.amountform :refer [AnteForm]]
            [app.components.handhistoryform :refer [HandHistoryForm]]
            [app.components.handimport :refer [HandImport]]
            [app.utils.postflop :as postflop]
            [app.utils.scenario :as scenario]))

(defn- arrow [label icon disabled? on-click]
  (d/button {:type "button" :aria-label label :disabled disabled? :on-click on-click
             :class-name (css :flex :items-center :justify-center :rounded :text-charcoal :w-10 :h-8
                              [:enabled-hover :bg-gray-100 :cursor-pointer]
                              [:disabled :opacity-25])}
    (d/svg {:width 18 :height 18 :viewBox "0 0 18 18" :aria-hidden true
            :fill "none" :stroke "currentColor" :stroke-width 2 :stroke-linecap "round" :stroke-linejoin "round"}
      (d/path {:d (case icon
                    :first "M4 4v10M13 4l-5 5 5 5"
                    :previous "M11 4l-5 5 5 5"
                    :next "M7 4l5 5-5 5"
                    :last "M14 4v10M5 4l5 5-5 5")}))))

(defnc PlaybackControls [{:keys [at last-step on-seek]}]
  (d/div {:role "group" :aria-label "Replay controls"
          :class-name (css :flex :justify-center :items-center :gap-1 :py-0.5 :border-b :border-gray-200)}
    (arrow "Jump to start of hand" :first (zero? at) #(on-seek 0))
    (arrow "Previous step" :previous (zero? at) #(on-seek (dec at)))
    (d/span {:class-name (css :text-xs :font-medium :text-charcoal :text-center :min-w-12
                              {:font-variant-numeric "tabular-nums"})
             :aria-live "polite"}
      (str at " / " last-step))
    (arrow "Next step" :next (= at last-step) #(on-seek (inc at)))
    (arrow "Jump to end of hand" :last (= at last-step) #(on-seek last-step))))

(defnc HandReplayer [{:keys [spot table on-change]}]
  {:helix/features {:fast-refresh true}}
  (let [{:keys [table-size stack-overrides collected-pot ante big-blind-ante?]} spot
        {:keys [at last-step seats active-seat hole-cards cards]} table
        replayer (hooks/use-ref nil)
        [imports set-imports!] (hooks/use-state 0)
        hand (hooks/use-memo [(:actions spot) (:board spot) (:hole-cards spot) collected-pot]
               (postflop/hand-input spot))
        change-settings! #(on-change (assoc % :awards nil))
        import! (fn [imported]
                  (set-imports! inc)
                  (on-change imported)
                  (.scrollIntoView @replayer))
        submit! (fn [draft]
                  (let [{:keys [error] :as parsed} (postflop/parse-hand spot draft)]
                    (when-not error (on-change (assoc parsed :at nil)))
                    error))
        seek! (when (pos? last-step) #(on-change {:at %}))]
    (d/section {:aria-label "Hand replayer" :ref replayer
                :class-name (css :flex :flex-col :min-w-0 :gap-4 [:narrow :gap-3])}
      ($ Scenario {:table table :on-seek seek!
                   :on-stack-change (fn [seat amount]
                                      (change-settings! {:stack-overrides (assoc stack-overrides seat amount)}))}
        (when seek!
          ($ PlaybackControls {:at at :last-step last-step :on-seek seek!})))
      ($ MadeHands {:seats seats :hole-cards hole-cards :board cards})
      (d/div {:class-name (css :grid :grid-cols-2 :gap-3)}
        ($ TableForm {:size table-size :on-change #(change-settings! {:table-size %})})
        ($ AnteForm {:value (if (js/Number.isFinite ante) ante "") :big-blind-ante? big-blind-ante?
                     :disabled? (some? collected-pot)
                     :on-change #(change-settings! {:ante (scenario/amount %)})
                     :on-mode-change #(change-settings! {:big-blind-ante? %})}))
      ($ HandHistoryForm {:key (pr-str [imports hand]) :value hand :seats seats
                          :active-seat active-seat :on-submit submit!})
      ($ HandImport {:on-import import!}))))
