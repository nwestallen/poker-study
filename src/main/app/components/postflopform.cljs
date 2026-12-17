(ns app.components.postflopform
  (:require [helix.core :refer [defnc]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.forms :as form]
            [app.utils.postflop :as postflop]))

(defnc PostflopForm [{:keys [spot on-submit]}]
  (let [[action-draft set-actions!] (hooks/use-state nil)
        [board-draft set-board!] (hooks/use-state nil)
        actions (or action-draft (postflop/action-text spot))
        board (or board-draft (:board spot))
        [error set-error!] (hooks/use-state nil)
        pot (:collected-pot spot)
        submit (fn [event]
                 (.preventDefault event)
                 (let [hand (postflop/parse-input actions board pot)]
                   (set-error! (:error hand))
                   (when-not (:error hand)
                     (set-actions! nil)
                     (set-board! nil)
                     (on-submit hand))))]
    (d/form {:class-name (str form/panel " " (css :grid :gap-2 [:desktop :my-3]))
             :on-submit submit}
      (d/label {:class-name form/field}
        (d/span {:class-name (css :font-bold)} "Action Sequence Input")
        (d/input {:type "text" :class-name form/input :value actions :auto-complete "off"
                  :auto-capitalize "off" :spell-check false
                  :on-change #(do (set-error! nil) (set-actions! (.. % -target -value)))}))
      (d/label {:class-name form/field}
        (d/span {:class-name (css :font-bold)} "Board Input")
        (d/input {:type "text" :class-name form/input :value board :auto-complete "off"
                  :auto-capitalize "off" :spell-check false
                  :on-change #(do (set-error! nil) (set-board! (.. % -target -value)))}))
      (when error
        (d/p {:role "alert" :class-name (css :text-sm :bg-maroon :rounded :p-2)} error))
      (d/input {:type "submit" :value "Submit" :class-name (str form/submit " " (css :justify-self-start))}))))

(defnc CopySpot [{:keys [params]}]
  (let [[message set-message!] (hooks/use-state nil)
        copy (fn []
               (if-let [clipboard js/navigator.clipboard]
                 (-> (.writeText clipboard (str js/window.location.origin "/postflop?" params))
                     (.then #(set-message! "Copied"))
                     (.catch #(set-message! "Copy failed")))
                 (set-message! "Copy failed")))]
    (hooks/use-effect
     [message]
     (when message
       (let [timer (js/setTimeout #(set-message! nil) 1800)]
         #(js/clearTimeout timer))))
    (d/button {:type "button" :on-click copy :aria-live "polite" :title "Copy postflop URL"}
      (or message "URL"))))
