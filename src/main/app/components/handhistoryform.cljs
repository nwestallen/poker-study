(ns app.components.handhistoryform
  (:require [clojure.string :as str]
            [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.forms :as form]))

(defnc HoleCardInput [{:keys [seat active? hand on-change]}]
  (let [{:keys [cards face-down?]} hand
        empty? (str/blank? cards)
        label (str (name seat) " hole cards")
        toggle (str (if (or empty? face-down?) "Show " "Hide ") label)]
    (d/div {:class [(css :relative :min-w-0 :rounded)
                    (if active? (css :bg-red) (css :bg-blue))]}
      (d/label {:class-name (css :grid)}
        (d/span {:class-name (css :flex :items-center :h-7 :pl-2 :text-sm :font-bold [:narrow :h-9])}
          (name seat))
        (d/input {:type "text" :aria-label label :value (or cards "")
                  :aria-description (when active? "To act")
                  :class-name (css :min-w-0 :w-full :h-7 :rounded-b :bg-white :text-charcoal :text-center
                                   [:focus :outline :outline-2 :outline-charcoal]
                                   [:narrow :h-9 :text-base])
                  :auto-complete "off" :auto-capitalize "off" :spell-check false
                  :on-change #(on-change (assoc hand :cards (.. % -target -value)))}))
      (d/button {:type "button" :aria-label toggle :title toggle :disabled empty?
                 :class-name (css :absolute :top-0 :right-0 :flex :items-center :justify-center :rounded-tr :w-7 :h-7
                                  [:narrow :w-9 :h-9]
                                  [:enabled-hover :cursor-pointer :bg-slate]
                                  [:disabled :opacity-50])
                 :on-click #(on-change (update hand :face-down? not))}
        (d/svg {:width 18 :height 18 :viewBox "0 0 24 24" :fill "none" :stroke "currentColor"
                :stroke-width 2 :stroke-linecap "round" :aria-hidden true}
          (d/path {:d "M2 12Q12 -2 22 12Q12 26 2 12Z"})
          (d/circle {:cx 12 :cy 12 :r 3})
          (when (or empty? face-down?)
            (d/path {:d "M3 3L21 21"})))))))

(defnc HandHistoryForm [{:keys [value seats active-seat on-submit]}]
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
      (d/label {:class-name form/field}
        (d/span {:class-name (css :font-bold)} "Action Sequence Input")
        (d/input {:type "text" :class-name form/input :value actions :auto-complete "off"
                  :auto-capitalize "off" :spell-check false
                  :on-change #(change! [:actions] (.. % -target -value))}))
      (d/label {:class-name form/field}
        (d/span {:class-name (css :font-bold)} "Board Input")
        (d/input {:type "text" :class-name form/input :value board :auto-complete "off"
                  :auto-capitalize "off" :spell-check false
                  :on-change #(change! [:board] (.. % -target -value))}))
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
