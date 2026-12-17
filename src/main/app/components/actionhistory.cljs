(ns app.components.actionhistory
  (:require [clojure.string :as str]
            [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.actions :as actions]
            [app.components.cards :refer [card-text]]))

(def ^:private step-style
  (css :relative :inline-flex :flex-col :justify-center :rounded :my-1 :py-0.5 :text-white
       {:width "2.625rem" :min-height "2.5rem" :margin-inline "0.5em"
        :vertical-align "middle" :line-height "0.875rem" :text-shadow "0 1px 1px rgb(0 0 0 / 25%)"}
       ["& + li::before" :absolute :border-gray-400
        {:content "''" :left "-0.5em" :top "50%" :width "0.35rem" :height "0.35rem"
         :border-width "1.5px 1.5px 0 0" :transform "translate(-80%, -50%) rotate(45deg)"}]))

(defn- step [i {:keys [seat action bet]}]
  (let [slot (case action :bet :raise :check :call :all-in :allin action)
        label (case action :bet "Bet" :check "Check" :to-act "To act" (actions/label slot))
        background (if (= action :to-act) (css :bg-charcoal) (actions/bg-class slot))]
    (d/li {:key i :class-name (str step-style " " background)}
      (d/span {:class-name (css :font-bold)} (name seat) " ")
      (d/span {:class-name (css :font-medium {:font-size "0.6875rem" :line-height "0.75rem"})}
        label
        (when (#{:raise :allin} slot)
          (d/span {:class-name (css :block :font-normal
                                    {:font-size "0.5625rem" :line-height "0.625rem"
                                     :letter-spacing "-0.04em" :overflow-wrap "anywhere"})}
            (str " " bet) (d/wbr) "BB"))))))

(defn- steps [history active-seat]
  (map-indexed step (cond-> history
                      active-seat (conj {:seat active-seat :action :to-act}))))

(defn- street-row [{:keys [street cards history]} active-seat]
  (let [label (str/capitalize (name street))]
    (d/div {:key (name street)
            :class-name (css :flex :items-center :gap-1 :px-2 :py-1 :border-b :border-gray-200 :text-xs)}
      (d/div {:class-name (css :flex-none :font-bold :text-charcoal {:width "5rem"})}
        label
        (when (seq cards)
          (d/div {:class-name (css :flex :gap-1 :text-sm)}
            (map card-text cards))))
      (d/ol {:aria-label (str label " actions") :role "list"
             :class-name (css :min-w-0 {:text-wrap "balance"} ["& > li" :text-center])}
        (steps history active-seat)))))

(defnc ActionHistory [{:keys [history streets active-seat]}]
  (if (seq streets)
    (d/div {:role "group" :aria-label "Action sequence"}
      (map-indexed (fn [i street]
                     (street-row street (when (= i (dec (count streets))) active-seat)))
                   streets))
    (when (seq history)
      (d/ol {:aria-label "Action sequence" :role "list"
             :class-name (css :text-center :text-xs :p-1 :border-b :border-gray-200
                              {:text-wrap "balance"})}
        (steps history active-seat)))))
