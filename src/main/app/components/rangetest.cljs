(ns app.components.rangetest
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [clojure.string :as str]
            [app.components.paintchart :refer [Paintchart]]
            [app.components.accreport :refer [AccReport]]
            [app.components.pokertable :refer [TableContainer]]
            [app.components.strategysummary :refer [StrategySummary]]
            [app.components.mixslider :refer [SimpleSlider]]
            [app.components.mixbuttons :refer [MixButtons]]
            [app.actions :as action-spec]
            [app.utils.strategy :refer [all-fold abbrv-strat encode-strategy decode-strategy keep-heights HJvCO]]
            [app.utils.tablelogic :refer [seatnames]]
            ["react-router-dom" :as router]))

(defnc RangeTest [{:keys []}]
  (let [[search-params set-search-params!] (router/useSearchParams)
        [strategy set-strategy!] (hooks/use-state all-fold)
        [answer set-answer!] (hooks/use-state all-fold)
        [show-an set-show-an!] (hooks/use-state false)
        [table-size set-table-size!] (hooks/use-state "9")
        [stack-size set-stack-size!] (hooks/use-state "150")
        [actions set-actions!] (hooks/use-state "")
        [title set-title!] (hooks/use-state "Range Test")
        [mix set-mix!] (hooks/use-state {:allin 25, :raise 25, :call 25, :fold 25})
        strat-text (hooks/use-memo [strategy] (abbrv-strat strategy action-spec/label))

        update-url-from-state (fn []
                                (let [encoded-strategy (encode-strategy answer)]
                                  (when (and (not= answer all-fold) (not (str/blank? actions)) (not= title "Range Test"))
                                    (set-search-params! #js {"strategy" encoded-strategy
                                                             "actions" actions
                                                             "tablesize" table-size
                                                             "depth" stack-size
                                                             "title" title}))))

        load-from-url (fn []
                        (when-let [encoded-strategy (.get search-params "strategy")]
                          (do
                            (set-strategy! (keep-heights (decode-strategy encoded-strategy)))
                            (set-answer! (decode-strategy encoded-strategy))))
                        (when-let [url-actions (or (.get search-params "actions")
                                                   (.get search-params "preflop_actions"))]
                          (set-actions! url-actions))
                        (when-let [url-tablesize (.get search-params "tablesize")]
                          (set-table-size! url-tablesize))
                        (when-let [url-depth (.get search-params "depth")]
                          (set-stack-size! url-depth))
                        (when-let [url-title (.get search-params "title")]
                          (set-title! url-title)))]

    (hooks/use-effect
     :once
     (load-from-url)
     js/undefined)

    (hooks/use-effect
     [answer actions title table-size stack-size]
     (update-url-from-state)
     js/undefined)

    (<>
     (d/div {:class-name (css :m-2 :flex :flex-row :justify-evenly)}

            (d/div {:class-name (css :flex :flex-col :justify-start :gap-4 {:width "40%"})}
                   (d/h2 {:class-name (css :font-bold :text-2xl :my-2 :ml-2 :text-shadow-md)} title)
                   ($ TableContainer {:stack-size (or (parse-double stack-size) 150) :seats ((keyword table-size) seatnames) :actions actions :set-actions! set-actions!})
                   ($ StrategySummary {:strat-text strat-text}))

            (d/div {:class-name (css :flex :flex-col {:width "40%"} :mt-7)}
                   ($ Paintchart {:strategy strategy :set-strategy! set-strategy! :update mix :keep-height? true}))

            (d/div {:class-name (css :flex :flex-col {:width "15.5%"} :mt-15)}
                   ($ SimpleSlider {:mix mix :set-mix set-mix! :update mix})
                   ($ MixButtons {:set-mix! set-mix!})
                   (d/div {:class-name (css :flex :flex-row :flex-wrap)}
                   (d/button {:class-name (css :text-white :text-shadow-sm :font-bold :bg-slate :h-fit :w-fit :px-2 :py-1 :mt-2 :mr-2 :rounded-md :shadow-md [:hover :bg-sky-400] :text-md) :on-click #(set-show-an! (not show-an))} "Submit")
                   (d/button {:class-name (css :text-white :text-shadow-sm :font-bold :bg-slate :h-fit :w-fit :px-2 :py-1 :mt-2 :rounded-md :shadow-md [:hover :bg-sky-400] :text-md) :on-click #(set-strategy! all-fold)} "Clear")))

       )

     (if show-an
       (d/div {:class-name (css :fixed :top-0 :left-0 :w-screen :flex :flex-row :justify-center)}
              (d/div {:class-name (css :absolute :w-screen {:height "150vh"} :bg-slate-700 {:opacity 0.7})})
              ($ AccReport {:guess strategy :answer answer :on-close #(set-show-an! (not show-an)) :set-strategy! set-strategy!}))))))

