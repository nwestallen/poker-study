(ns app.components.pokerseat
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [helix.hooks :as hooks]
            [shadow.css :refer [css]]
            [app.styles.theme :as theme]
            [app.utils.scenario :as scenario]))

(defnc SeatIcon [{:keys [active title fold stack dealer description editable?]}]
  (d/svg {:width "100%" :viewBox "0 0 100 100" :fill "none"
          :role "img" :aria-label description
          :class-name (when editable? (css [:hover {:--seat-opacity "1" :--stack-decoration "underline"}]))}
    (d/g {:opacity (if fold "var(--seat-opacity, 0.3)" 1) :fill "white"}
      (d/circle {:cx 50 :cy 50 :r 44 :stroke-width 6
                 :fill (theme/color (if active :red :blue))
                 :stroke (if active (theme/color :charcoal) "white")
                 :class-name (css {:filter "drop-shadow(2px 2px 2px rgba(0,0,0,0.2))"})})
      (d/text {:x 50 :y 45 :text-anchor "middle" :dominant-baseline "middle"
               :font-size "1.5em" :font-weight "bold"} title)
      (d/text {:x 50 :y 68 :text-anchor "middle" :dominant-baseline "middle"
               :font-size "1.2em" :lengthAdjust "spacingAndGlyphs"
               :class-name (css {:text-decoration "var(--stack-decoration, none)"})
               :textLength (when (> (count (str stack)) 3) 62)} (str stack "BB")))
    (when dealer
      (d/g
        (d/circle {:cx 83 :cy 17 :r 15 :stroke-width 2 :fill "white" :stroke (theme/color :charcoal)})
        (d/text {:x 83 :y 17 :fill (theme/color :charcoal) :text-anchor "middle" :dominant-baseline "central"
                 :font-size 20 :font-weight "bold"} "D")))))

(defnc EditableStack [{:keys [title start description on-change children]}]
  (let [[draft set-draft!] (hooks/use-state nil)
        button (hooks/use-ref nil)
        amount (scenario/parse-stack draft)
        finish! (fn [event]
                  (set-draft! nil)
                  (when (and amount (not= amount start) (not= (.-relatedTarget event) @button))
                    (on-change amount)))
        key-down (fn [event]
                   (case (.-key event)
                     "Escape" (.focus @button)
                     "Enter" (do
                               (.preventDefault event)
                               (when amount
                                 (.blur (.-target event))
                                 (.focus @button)))
                     nil))]
    (d/div {:class-name (css :relative)}
      (d/button {:type "button" :ref button :tab-index (when draft -1)
                 :class-name (css :block :w-full :rounded-full :cursor-text
                                  ["&[tabindex='-1']" {:opacity 0 :pointer-events "none"}]
                                  ["&:focus-visible" {:outline "2px solid var(--charcoal)"}])
                 :title (str "Edit " title " starting stack (" start " BB)")
                 :aria-label (str "Edit " title " starting stack, " start " BB")
                 :aria-description description
                 :on-click #(set-draft! (str start))}
        children)
      (when draft
        (d/label {:class-name (css :absolute :p-0.5 :rounded-md :shadow-md :text-white :text-center
                                   :bg-charcoal :font-medium :tracking-tight
                                   {:left "50%" :top "50%" :transform "translate(-50%, -50%)"
                                    :width "4.875rem" :font-size "0.625rem" :text-shadow "none"})}
          (if amount (str title " start (BB)") "Enter > 0 BB")
          (d/input {:type "text" :input-mode "decimal" :auto-focus true :auto-complete "off"
                    :aria-label (str title " starting stack in BB") :aria-invalid (nil? amount)
                    :class-name (css :block :w-full :rounded :text-base :font-semibold :tracking-normal
                                     :text-center :outline-none
                                     :bg-white :text-charcoal ["&[aria-invalid=true]" :text-maroon])
                    :value draft :on-focus #(.select (.-target %))
                    :on-change #(set-draft! (.. % -target -value))
                    :on-key-down key-down :on-blur finish!}))))))

(defnc PokerSeat [{:keys [title stack active dealer fold starting-stack on-stack-change]}]
  (let [description (str title ", " stack " BB" (when dealer ", dealer")
                         (cond fold ", folded" active ", to act"))
        icon ($ SeatIcon {:title title :active active :dealer dealer :description description
                          :stack stack :fold fold :editable? (some? on-stack-change)})]
    (if on-stack-change
      ($ EditableStack {:title title :start starting-stack :description description
                        :on-change on-stack-change}
        icon)
      icon)))
