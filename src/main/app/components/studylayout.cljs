(ns app.components.studylayout
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]))

(defnc StudyLayout [{:keys [editor? wide-controls? scenario settings summary chart paint action-form range-form buttons]}]
  (d/main {:class-name (str (if editor? (css [:desktop :mx-2 :mb-2 :mt-6])
                                (css [:desktop :m-2])) " "
                            (when wide-controls? (css [:desktop :gap-4])) " "
                            (css :flex :justify-evenly
                                 [:narrow :flex-col :mx-auto
                                  {:gap "clamp(0.75rem, 1.4vw, 1.5rem)" :max-width "42rem"
                                   :reading-flow "flex-visual" :padding "clamp(0.75rem, 1.5vw, 1.75rem)"}]))}
    (d/div {:class-name (str (when editor? (css [:desktop :mt-8])) " "
                             (css :flex :flex-col :justify-start :gap-4 {:width "40%"}
                                  [:narrow {:display "contents"}]))}
      scenario
      (when settings
        (d/div {:class-name (css {:container-type "inline-size"})}
          (d/div {:class-name (css :grid :grid-cols-2 :gap-3
                                   ["@container (min-width: 30rem)" :grid-cols-4])}
            settings)))
      (d/div {:class-name (css [:narrow {:order 5 :overflow-wrap "anywhere"}])}
        summary))
    (d/div {:class-name (str (when-not editor? (css [:desktop :mt-7])) " "
                             (css :flex :flex-col {:width "40%"}
                                  [:narrow :w-full {:order 1}]))}
      chart)
    (d/div {:class-name (str (if editor? (css :mt-4) (css :mt-15)) " "
                             (when wide-controls? (css [:desktop {:min-width "14rem"}])) " "
                             (css :flex :flex-col {:width "15.5%"}
                                  [:narrow {:display "contents"}]))}
      (d/div {:class-name (str (when editor? (css [:desktop :mt-4])) " "
                               (css :flex :flex-col
                                    [:narrow :gap-3 {:order 2}]))}
        paint)
      action-form
      (when range-form
        (d/div {:class-name (css {:display "contents"} [:narrow :block {:order 3}])}
          range-form))
      (d/div {:class-name (str (if editor?
                                 (css ["& > button" :m-1 :text-sm])
                                 (css ["& > button" :mt-2] ["& > button:not(:last-child)" :mr-2]))
                               " "
                               (css :flex :flex-wrap
                                    ["& > button" :bg-slate :text-white :text-shadow-sm :font-bold :h-fit :w-fit
                                     :px-2 :py-1 :rounded-md :shadow-md]
                                    ["& > button:hover" :bg-sky-400]
                                    [:narrow :gap-2 {:order 4}
                                     ["& > button" :m-0 :text-base {:min-height "2.75rem" :padding "0.4rem 0.85rem"}]]))}
        buttons))))
