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

(defnc ActionHistory [{:keys [table on-seek]}]
  (let [{:keys [streets at last-step last-actor]} table
        navigation (when on-seek {:at at :last-step last-step :on-seek on-seek})]
    (<>
     (map-indexed (fn [i street]
                    (street-row street (when (= i (dec (count streets))) last-actor) navigation))
                  streets))))
