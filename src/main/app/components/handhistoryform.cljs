(ns app.components.handhistoryform
  (:require [clojure.string :as str]
            [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.forms :as form]
            [app.utils.postflop :as postflop]))

(def ^:private street-color
  {:preflop (css :bg-fuchsia)
   :flop (css :bg-red)
   :turn (css :bg-green)
   :river (css :bg-blue)})

(def ^:private hand-input
  (css :min-w-0 :w-full :h-7 :bg-white :text-charcoal
       [:focus :outline :outline-2 :outline-charcoal]
       [:narrow :h-9 :text-base]))

(defn- street-width [values street]
  (cond
    (= :preflop street) (css :basis-28 [:narrow :basis-32])
    (contains? values :preflop) (css :basis-32 [:desktop :basis-16] ["@container (min-width: 25rem)" :basis-16])
    :else (css :basis-16)))

(defn- paste-board! [event on-change]
  (let [{:keys [cards]} (postflop/parse-board (.getData (.-clipboardData event) "text"))]
    (when (> (count cards) 3)
      (.preventDefault event)
      (on-change [:board] (postflop/board-fields cards)))))

(defnc StreetInputs [{:keys [title field values on-change]}]
  {:helix/features {:fast-refresh true}}
  (d/fieldset {:class-name (css :min-w-0 :container-inline)}
    (d/legend {:class-name (css :font-bold)} title)
    (d/div {:class-name (css :flex :flex-wrap :gap-2 [:narrow :mt-2])}
      (for [street postflop/streets
            :when (contains? values street)
            :let [label (str/capitalize (name street))]]
        (d/label {:key (name street)
                  :class [(css :flex :flex-col :grow :min-w-0 [:narrow :gap-2])
                          (street-width values street)]}
          (d/span {:class [form/badge (street-color street)]} label)
          (d/input {:type "text" :aria-label (str label " " (name field))
                    :value (get values street) :auto-complete "off" :auto-capitalize "off"
                    :auto-correct "off" :spell-check false
                    :class [hand-input (css :rounded :px-1 [:desktop :text-sm] [:narrow :px-2])]
                    :on-paste (when (and (= :board field) (= :flop street) (every? str/blank? (vals values)))
                                #(paste-board! % on-change))
                    :on-change #(on-change [field street] (.. % -target -value))}))))))

(defnc HoleCardInput [{:keys [seat active? hand on-change]}]
  {:helix/features {:fast-refresh true}}
  (let [{:keys [cards face-down? showdown?]} hand
        empty? (str/blank? cards)
        hidden? (or empty? face-down? showdown?)
        label (str (name seat) " hole cards")
        toggle (str (if hidden? "Show " "Hide ") label (when showdown? " throughout replay"))]
    (d/div {:class [(css :relative :min-w-0 :rounded)
                    (if active? (css :bg-red) (css :bg-blue))]}
      (d/label {:class-name (css :grid)}
        (d/span {:class-name (css :flex :items-center :h-7 :pl-2 :text-sm :font-bold [:narrow :h-9])}
          (name seat))
        (d/input {:type "text" :aria-label label :value (or cards "")
                  :aria-description (when active? "To act")
                  :class [hand-input (css :rounded-b :text-center)]
                  :auto-complete "off" :auto-capitalize "off" :auto-correct "off" :spell-check false
                  :on-change #(on-change (assoc hand :cards (.. % -target -value)))}))
      (d/button {:type "button" :aria-label toggle :title toggle :disabled empty?
                 :class-name (css :absolute :top-0 :right-0 :flex :items-center :justify-center :rounded-tr :w-7 :h-7
                                  [:narrow :w-9 :h-9]
                                  [:enabled-hover :cursor-pointer :bg-slate]
                                  [:disabled :opacity-50])
                 :on-click #(on-change (if showdown? (dissoc hand :showdown?) (update hand :face-down? not)))}
        (d/svg {:width 18 :height 18 :viewBox "0 0 24 24" :fill "none" :stroke "currentColor"
                :stroke-width 2 :stroke-linecap "round" :aria-hidden true}
          (d/path {:d "M2 12Q12 -2 22 12Q12 26 2 12Z"})
          (d/circle {:cx 12 :cy 12 :r 3})
          (when hidden?
            (d/path {:d "M3 3L21 21"})))))))

(defnc HandHistoryForm [{:keys [value seats active-seat on-submit]}]
  {:helix/features {:fast-refresh true}}
  (let [[draft set-draft!] (hooks/use-state nil)
        {:keys [actions board hole-cards] :as hand} (or draft value)
        [error set-error!] (hooks/use-state nil)
        change! (fn [path value]
                  (set-error! nil)
                  (set-draft! (assoc-in hand path value)))
        submit (fn [event]
                 (.preventDefault event)
                 (let [message (on-submit hand)]
                   (set-error! message)
                   (when-not message (set-draft! nil))))]
    (d/form {:class [form/panel (css :grid :gap-2)]
             :on-submit submit}
      ($ StreetInputs {:title "Action Sequence Input" :field :actions :values actions :on-change change!})
      ($ StreetInputs {:title "Board Input" :field :board :values board :on-change change!})
      (when (seq seats)
        (d/fieldset {:class-name (css :min-w-0)}
          (d/legend {:class-name (css :font-bold)} "Hole cards")
          (d/div {:class-name (css :grid :gap-2 :mt-2
                                   {:grid-template-columns "repeat(auto-fit, minmax(5.25rem, 1fr))"}
                                   [:narrow {:grid-template-columns "repeat(auto-fit, minmax(6.5rem, 1fr))"}])}
            (for [seat seats]
              ($ HoleCardInput {:key (name seat) :seat seat :active? (= seat active-seat)
                                :hand (get hole-cards seat)
                                :on-change #(change! [:hole-cards seat] %)})))))
      (when error
        (d/p {:role "alert" :class-name (css :text-sm :bg-maroon :rounded :p-2)} error))
      (d/input {:type "submit" :value "Submit" :class [form/submit (css :justify-self-start)]}))))
