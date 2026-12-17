(ns app.components.actionhistory
  (:require [clojure.string :as str]
            [helix.core :refer [defnc <>]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.actions :as actions]
            [app.components.cards :refer [card-text]]))

(def ^:private step-style
  (css :relative :inline-flex :my-1 {:margin-inline "0.5em" :vertical-align "middle"}
       ["& + li::before" :absolute :border-gray-400
        {:content "''" :left "-0.5em" :top "50%" :width "0.35rem" :height "0.35rem"
         :border-width "1.5px 1.5px 0 0" :transform "translate(-80%, -50%) rotate(45deg)"}]))

(def ^:private tile-style
  (css :inline-flex :flex-col :justify-center :rounded :py-0.5 :text-white
       {:width "2.625rem" :min-height "2.5rem" :line-height "0.875rem"
        :text-shadow "0 1px 1px rgb(0 0 0 / 25%)"}))

(defn- jump [{:keys [at on-seek]} position style content]
  (d/button {:type "button" :on-click #(on-seek position)
             :aria-current (when (= at position) "step")
             :class-name (str style " "
                              (css :cursor-pointer :rounded
                                   ["&[aria-current=step]" {:outline "2px solid var(--charcoal)" :outline-offset "-2px"}]
                                   [:hover {:opacity 1 :filter "brightness(0.92)"}])
                              (when (> position at) (str " " (css {:opacity 0.5}))))}
    content))

(defn- step [navigation position {:keys [seat action bet]}]
  (let [slot (case action :bet :raise :check :call :all-in :allin action)
        label (case action :bet "Bet" :check "Check" :to-act "To act" (actions/label slot))
        background (if (= action :to-act) (css :bg-charcoal) (actions/bg-class slot))
        style (str tile-style " " background)
        content (<>
                 (d/span {:class-name (css :font-bold)} (name seat) " ")
                 (d/span {:class-name (css :font-medium {:font-size "0.6875rem" :line-height "0.75rem"})}
                   label
                   (when (#{:raise :allin} slot)
                     (d/span {:class-name (css :block :font-normal
                                               {:font-size "0.5625rem" :line-height "0.625rem"
                                                :letter-spacing "-0.04em" :overflow-wrap "anywhere"})}
                       (str " " bet) (d/wbr) "BB"))))]
    (d/li {:key position :class-name step-style
           :style (when (and navigation (= action :to-act) (< (:at navigation) (:last-step navigation)))
                    {:visibility "hidden"})}
      (if (and navigation (not= action :to-act))
        (jump navigation position style content)
        (d/span {:class-name style} content)))))

(defn- steps [history active-seat navigation start]
  (map-indexed #(step navigation (+ start %1 1) %2)
               (cond-> history active-seat (conj {:seat active-seat :action :to-act}))))

(defn- street-row [{:keys [street cards history at]} active-seat navigation]
  (let [label (str/capitalize (name street))
        heading (<>
                 label
                 (when (seq cards)
                   (d/span {:class-name (css :flex :gap-1 :text-sm)}
                     (map card-text cards))))]
    (d/div {:key (name street)
            :class-name (css :flex :items-center :gap-1 :px-2 :py-1 :border-b :border-gray-200 :text-xs)}
      (d/div {:class-name (css :flex-none :font-bold :text-charcoal {:width "5rem"})}
        (if navigation
          (jump navigation at (css :text-left :py-1 :px-1 :-mx-1 [:hover :bg-gray-100]) heading)
          heading))
      (d/ol {:aria-label (str label " actions") :role "list"
             :class-name (css :min-w-0 {:text-wrap "balance"} ["& > li" :text-center])}
        (steps history active-seat navigation at)))))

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

(defn- controls [{:keys [at last-step on-seek]}]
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

(defnc ActionHistory [{:keys [history streets active-seat at last-step last-actor on-seek]}]
  (if (seq streets)
    (let [navigation (when (and on-seek (pos? last-step)) {:at at :last-step last-step :on-seek on-seek})]
      (d/div {:role "group" :aria-label "Action sequence"}
        (when navigation (controls navigation))
        (map-indexed (fn [i street]
                       (street-row street (when (= i (dec (count streets))) last-actor) navigation))
                     streets)))
    (when (seq history)
      (d/ol {:aria-label "Action sequence" :role "list"
             :class-name (css :text-center :text-xs :p-1 :border-b :border-gray-200
                              {:text-wrap "balance"})}
        (steps history active-seat nil 0)))))
