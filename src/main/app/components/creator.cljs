(ns app.components.creator
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [clojure.string :as str]
            [app.components.paintchart :refer [Paintchart]]
            [app.components.rangeform :refer [RangeForm]]
            [app.components.pokertable :refer [TableContainer]]
            [app.components.actionform :refer [ActionForm]]
            [app.components.tableform :refer [TableForm]]
            [app.components.stackform :refer [StackForm]]
            [app.components.strategysummary :refer [StrategySummary]]
            [app.components.mixslider :refer [SliderSquare]]
            [app.actions :as action-spec]
            [app.utils.strategy :refer [all-fold blank-strat convert-ranges simplify-strat abbrv-strat encode-strategy decode-strategy]]
            [app.utils.tablelogic :refer [seatnames]]
            ["react-router-dom" :as router]))

(defnc Creator [{:keys []}]
  (let [[search-params set-search-params!] (router/useSearchParams)
        [strategy set-strategy!] (hooks/use-state all-fold)
        [form-actions set-form-actions!] (hooks/use-state "")
        [table-actions set-table-actions!] (hooks/use-state "")
        [table-size set-table-size!] (hooks/use-state "9")
        [stack-size set-stack-size!] (hooks/use-state "150")
        [title set-title!] (hooks/use-state "")
        [mix set-mix!] (hooks/use-state {:allin 25, :raise 25, :call 25, :fold 25})
        [height set-height!] (hooks/use-state 100)
        update (hooks/use-memo [mix height] (update-vals mix #(js/parseFloat (.toFixed (* (/ height 100) %) 2))))
        strat-text (hooks/use-memo [strategy] (abbrv-strat strategy action-spec/label))

        update-url-from-state (fn []
                                (let [encoded-strategy (encode-strategy strategy)]
                                  (if (= strategy blank-strat)
                                    (set-search-params! #js {})
                                    (let [params #js {"strategy" encoded-strategy}]
                                      (when (not (str/blank? table-actions))
                                        (js/Object.assign params #js {"actions" table-actions}))
                                      (when (not (str/blank? table-size))
                                        (js/Object.assign params #js {"tablesize" table-size}))
                                      (when (not (str/blank? stack-size))
                                        (js/Object.assign params #js {"depth" stack-size}))
                                      (when (not (str/blank? title))
                                        (js/Object.assign params #js {"title" title}))
                                      (set-search-params! params)))))

        copy-url (fn []
                   (let [encoded-strategy (encode-strategy strategy)
                         url (str js/window.location.origin "/"
                                  "?strategy=" (js/encodeURIComponent encoded-strategy)
                                  "&actions=" (js/encodeURIComponent table-actions)
                                  "&tablesize=" (js/encodeURIComponent table-size)
                                  "&depth=" (js/encodeURIComponent stack-size)
                                  (when (not (str/blank? title))
                                    (str "&title=" (js/encodeURIComponent title))))]
                     (js/navigator.clipboard.writeText url)
                     (js/alert "Test URL copied to clipboard!")))

        load-from-url (fn []
                        (when-let [encoded-strategy (.get search-params "strategy")]
                          (set-strategy! (decode-strategy encoded-strategy)))
                        (when-let [url-actions (or (.get search-params "actions")
                                                   (.get search-params "preflop_actions"))]
                          (set-table-actions! url-actions))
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
     [strategy]
     (update-url-from-state)
     js/undefined)

    (hooks/use-effect
     [table-actions]
       (update-url-from-state)
     js/undefined)

    (hooks/use-effect
     [title]
       (update-url-from-state)
     js/undefined)

    (hooks/use-effect
     [table-size]
     (update-url-from-state)
     js/undefined)

    (hooks/use-effect
     [stack-size]
     (update-url-from-state)
     js/undefined)

    (d/div {:class-name (css :m-2 :flex :flex-row :mt-6 :justify-evenly)}

           (d/div {:class-name (css :flex :flex-col :justify-start :gap-4 {:width "40%"} :mt-8)}
                  (d/div
                         (d/input {:type "text"
                                   :placeholder "Scenario title..."
                                   :value title
                                   :class-name (css :w-full :p-2 :text-2xl :font-bold :border :border-gray-300 :rounded-md :text-shadow-md [:focus :border-blue :outline-none])
                                   :on-change #(set-title! (.. % -target -value))}))
                  ($ TableContainer {:stack-size (or (parse-double stack-size) 150) :seats ((keyword table-size) seatnames) :actions table-actions})
                  (d/div {:class-name (css :flex :flex-row :justify-evenly :gap-x-4)}
                  ($ TableForm {:size table-size :set-size! set-table-size!})
                  ($ StackForm {:stack stack-size :set-stack! set-stack-size!})
                  )
                  ($ StrategySummary {:strat-text strat-text}))

           (d/div {:class-name (css :flex :flex-col {:width "40%"})}
                  ($ Paintchart {:strategy strategy :set-strategy! set-strategy! :update update}))

           (d/div {:class-name (css :flex :flex-col {:width "15.5%"} :mt-4)}
                  (d/div {:class-name (css :flex :flex-col)}
                         (d/div {:class-name (css {:width "100%"} :mt-4 :flex :flex-col :justify-start)} ($ SliderSquare {:mix mix :set-mix set-mix! :height height :set-height set-height! :update update}))
                         ($ ActionForm {:actions form-actions :set-actions! set-form-actions! :on-submit #(set-table-actions! form-actions)})
                         ($ RangeForm {:on-submit #(set-strategy! (convert-ranges %))})
                         (d/div {:class-name (css :flex :flex-row :flex-wrap)}
                         (d/button {:class-name (css :shadow-md :text-shadow-sm :text-white :font-bold :bg-slate :h-fit :w-fit :px-2 :py-1 :m-1 :rounded-md [:hover :bg-sky-400] :text-sm) :on-click #(set-strategy! (simplify-strat strategy))} "Simplify")
                         (d/button {:class-name (css :shadow-md :text-shadow-sm :text-white :font-bold :bg-slate :h-fit :w-fit :px-2 :py-1 :m-1 :rounded-md [:hover :bg-sky-400] :text-sm) :on-click #(set-strategy! all-fold)} "Clear")
                         (d/button {:class-name (css :shadow-md :text-shadow-sm :text-white :font-bold :bg-slate :h-fit :w-fit :px-2 :py-1 :m-1 :rounded-md [:hover :bg-sky-400] :text-sm) :on-click copy-url} "URL"))))

           )))

