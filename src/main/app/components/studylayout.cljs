(ns app.components.studylayout
  (:require [helix.core :refer [defnc $]]
            [helix.dom :as d]
            [shadow.css :refer [css]]))

(defnc StudyButtons [{:keys [buttons creator?]}]
  (let [size (if creator?
               (css :m-1 :text-sm)
               (css :mt-2 ["&:not(:last-child)" :mr-2]))]
    (d/div {:class-name (css :flex :flex-wrap
                             [:narrow :gap-2 {:order 4}])}
      (for [[label on-click] buttons]
        (d/button {:key label :type "button" :on-click on-click
                   :class-name (str size " "
                                    (css :bg-slate :text-white :text-shadow-sm :font-bold :h-fit :w-fit
                                         :px-2 :py-1 :rounded-md :shadow-md [:hover :bg-sky-400]
                                         [:narrow :m-0 :text-base
                                          {:min-height "2.75rem" :padding "0.4rem 0.85rem"}]))}
                  label)))))

(defnc StudyLayout [{:keys [creator? scenario settings summary chart paint action-form range-form buttons]}]
  (d/main {:class-name (str (if creator? (css [:desktop :mx-2 :mb-2 :mt-6])
                                (css [:desktop :m-2])) " "
                            (css :flex :justify-evenly
                                 [:narrow :flex-col :mx-auto
                                  {:gap "clamp(0.75rem, 1.4vw, 1.5rem)" :max-width "42rem"
                                   :reading-flow "flex-visual" :padding "clamp(0.75rem, 1.5vw, 1.75rem)"}]))}
    (d/div {:class-name (str (when creator? (css [:desktop :mt-8])) " "
                             (css :flex :flex-col :justify-start :gap-4 {:width "40%"}
                                  [:narrow {:display "contents"}]))}
      scenario
      (when settings
        (d/div {:class-name (css :flex :justify-evenly :gap-x-4
                                 [:narrow :grid :gap-3
                                  {:grid-template-columns "repeat(auto-fit, minmax(min(100%, 10rem), 1fr))"}])}
          settings))
      (d/div {:class-name (css [:narrow {:order 5 :overflow-wrap "anywhere"}])}
        summary))
    (d/div {:class-name (str (when-not creator? (css [:desktop :mt-7])) " "
                             (css :flex :flex-col {:width "40%"}
                                  [:narrow :w-full {:order 1}]))}
      chart)
    (d/div {:class-name (str (if creator? (css :mt-4) (css :mt-15)) " "
                             (css :flex :flex-col {:width "15.5%"}
                                  [:narrow {:display "contents"}]))}
      (d/div {:class-name (str (when creator? (css [:desktop :mt-4])) " "
                               (css :flex :flex-col
                                    [:narrow :gap-3 {:order 2}]))}
        paint)
      action-form
      (when range-form
        (d/div {:class-name (css {:display "contents"} [:narrow :block {:order 3}])}
          range-form))
      ($ StudyButtons {:buttons buttons :creator? creator?}))))
