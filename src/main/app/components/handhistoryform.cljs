(ns app.components.handhistoryform
  (:require [helix.core :refer [defnc]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.forms :as form]
            [app.utils.postflop :as postflop]))

(defnc HandHistoryForm [{:keys [spot on-submit]}]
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
    (d/form {:class-name (str form/panel " " (css :grid :gap-2))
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
