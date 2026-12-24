(ns app.components.actionhistory
  (:require [clojure.string :as str]
            [helix.core :refer [defnc <>]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.actions :as actions]
            [app.components.cards :refer [card-text]]))

(def ^:private step-style
  (css :relative :inline-flex :my-1 :text-center :align-middle {:margin-inline "0.5em"}
       ["& + li::before" :absolute :border-gray-400 :top-1of2
        {:content "''" :left "-0.5em" :width "0.35rem" :height "0.35rem"
         :border-width "1.5px 1.5px 0 0" :transform "translate(-80%, -50%) rotate(45deg)"}]))

(def ^:private tile-style
  (css :inline-flex :flex-col :justify-center :rounded :py-0.5 :text-white :min-h-10
       {:width "2.625rem" :line-height "0.875rem"
        :text-shadow "0 1px 1px rgb(0 0 0 / 25%)"}))

(defn- jump [{:keys [at on-seek]} position classes content]
  (d/button {:type "button" :on-click #(on-seek position)
             :aria-current (when (= at position) "step")
             :class (conj classes
                          (css :cursor-pointer :rounded [:hover :opacity-100 {:filter "brightness(0.92)"}])
                          (when (= at position) (css :outline :outline-2 :outline-charcoal {:outline-offset "-2px"}))
                          (when (> position at) (css :opacity-50)))}
    content))

(defn- step [navigation position {:keys [seat action bet]}]
  (let [slot (case action :bet :raise :check :call :all-in :allin action)
        label (case action :bet "Bet" :check "Check" :to-act "To act" (actions/label slot))
        background (if (= action :to-act) (css :bg-charcoal) (actions/bg-class slot))
        classes [tile-style background]
        content (<>
                 (d/span {:class-name (css :font-bold)} (name seat) " ")
                 (d/span {:class-name (css :font-medium :leading-3 {:font-size "0.6875rem"})}
                   label
                   (when (#{:raise :allin} slot)
                     (d/span {:class-name (css :block :font-normal :wrap-anywhere
                                               {:font-size "0.5625rem" :line-height "0.625rem"
                                                :letter-spacing "-0.04em"})}
                       (str " " bet) (d/wbr) "BB"))))]
    (d/li {:key position
           :class [step-style
                   (when (and navigation (= action :to-act) (< (:at navigation) (:last-step navigation)))
                     (css :invisible))]}
      (if (and navigation (not= action :to-act))
        (jump navigation position classes content)
        (d/span {:class classes} content)))))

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
      (d/div {:class-name (css :flex-none :font-bold :text-charcoal :w-20)}
        (if navigation
          (jump navigation at [(css :text-left :p-1 [:hover :bg-gray-100])] heading)
          heading))
      (d/ol {:aria-label (str label " actions") :role "list"
             :class-name (css :min-w-0 {:text-wrap "balance"})}
        (steps history active-seat navigation at)))))

(defnc ActionHistory [{:keys [streets at last-step last-actor on-seek]}]
  (let [navigation (when on-seek {:at at :last-step last-step :on-seek on-seek})]
    (<>
     (map-indexed (fn [i street]
                    (street-row street (when (= i (dec (count streets))) last-actor) navigation))
                  streets))))
