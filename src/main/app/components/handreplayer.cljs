(ns app.components.handreplayer
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.scenario :refer [Scenario]]
            [app.components.tableform :refer [TableForm]]
            [app.components.amountform :refer [AmountForm AnteForm]]
            [app.components.handhistoryform :refer [HandHistoryForm]]
            [app.utils.postflop :as postflop]
            [app.utils.scenario :as scenario]))

(defn use-table [spot]
  (let [{:keys [actions board table-size stack-size collected-pot ante big-blind-ante? at]} spot
        hand (hooks/use-memo [actions board table-size stack-size collected-pot ante big-blind-ante?]
               (postflop/timeline spot))]
    (hooks/use-memo [hand at] (postflop/table-state hand at))))

(defn- arrow [label icon disabled? on-click]
  (d/button {:type "button" :aria-label label :disabled disabled? :on-click on-click
             :class-name (css :flex :items-center :justify-center :rounded :text-charcoal
                              {:width "2.5rem" :height "2rem"}
                              ["&:enabled:hover" :bg-gray-100 :cursor-pointer]
                              ["&:disabled" {:opacity 0.25}])}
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
    (d/span {:class-name (css :text-xs :font-medium :text-charcoal :text-center
                              {:font-variant-numeric "tabular-nums" :min-width "3rem"})
             :aria-live "polite"}
      (str at " / " last-step))
    (arrow "Next step" :next (= at last-step) #(on-seek (inc at)))
    (arrow "Jump to end of hand" :last (= at last-step) #(on-seek last-step))))

(defnc TableSettings [{:keys [spot on-change]}]
  (let [{:keys [table-size stack-size collected-pot ante big-blind-ante?]} spot]
    (d/div {:class-name (css {:container-type "inline-size"})}
      (d/div {:class-name (css :grid :grid-cols-2 :gap-3
                               ["@container (min-width: 30rem)" :grid-cols-4])}
        ($ TableForm {:size table-size :set-size! #(on-change {:table-size %})})
        ($ AmountForm {:label "Stack Size" :value stack-size
                       :on-change #(on-change {:stack-size %})})
        ($ AmountForm {:label "Starting pot" :value collected-pot :placeholder "Preflop blinds"
                       :on-change #(on-change {:collected-pot %})})
        ($ AnteForm {:value ante :big-blind-ante? big-blind-ante?
                     :disabled? (some? (scenario/starting-pot collected-pot))
                     :on-change #(on-change {:ante %})
                     :on-mode-change #(on-change {:big-blind-ante? %})})))))

(defnc HandReplayer [{:keys [spot table on-change]}]
  (let [{:keys [at last-step]} table
        seek! (when (pos? last-step) #(on-change {:at %}))]
    (d/section {:aria-label "Hand replayer"
                :class-name (css :flex :flex-col :min-w-0 :gap-4 [:narrow :gap-3])}
      ($ Scenario {:table table :on-seek seek!}
        (when seek!
          ($ PlaybackControls {:at at :last-step last-step :on-seek seek!})))
      ($ TableSettings {:spot spot :on-change on-change})
      ($ HandHistoryForm {:key (str (:actions spot) "/" (:board spot))
                          :spot spot :on-submit #(on-change (assoc % :at nil))}))))
