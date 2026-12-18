(ns app.components.handimport
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [helix.hooks :as hooks]
            [shadow.css :refer [css]]
            [app.styles.forms :as form]
            [app.utils.pokerstars :as pokerstars]))

(defnc HandImport [{:keys [on-import]}]
  {:helix/features {:fast-refresh true}}
  (let [[text set-text!] (hooks/use-state "")
        [error set-error!] (hooks/use-state nil)
        submit! (fn [event]
                  (.preventDefault event)
                  (let [{:keys [error] :as hand} (pokerstars/parse text)]
                    (set-error! error)
                    (when-not error
                      (set-text! "")
                      (on-import hand))))]
    (d/form {:class [form/panel (css :grid :gap-2 :min-w-0)] :on-submit submit!}
      (d/label {:class-name form/field}
        (d/span {:class-name (css :font-bold)} "PokerStars hand history")
        (d/textarea {:value text :rows 4 :auto-capitalize "off" :auto-correct "off" :spell-check false
                     :class-name (css :w-full :min-w-0 :rounded :p-2 :font-mono :text-sm :bg-white :text-charcoal
                                      [:narrow :text-base] [:focus :outline :outline-2 :outline-charcoal])
                     :on-change #(do (set-error! nil) (set-text! (.. % -target -value)))}))
      (when error
        (d/p {:role "alert" :class-name (css :text-sm :bg-maroon :rounded :p-2)} error))
      (d/button {:type "submit" :class [form/submit (css :justify-self-start)]} "Import hand"))))
