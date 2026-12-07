(ns app.components.rangetest
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.studylayout :refer [StudyLayout]]
            [app.components.paintchart :refer [Paintchart]]
            [app.components.accreport :refer [AccReport]]
            [app.components.pokertable :refer [TableContainer]]
            [app.components.strategysummary :refer [StrategySummary]]
            [app.components.mixslider :refer [PaintControls]]
            [app.components.mixbuttons :refer [MixButtons]]
            [app.actions :as action-spec]
            [app.scenario :as scenario]
            [app.utils.strategy :refer [abbrv-strat keep-heights paint-quiz-hand]]
            [app.utils.tablelogic :refer [seatnames]]
            ["react-router-dom" :as router]))

(defnc Quiz [{:keys [spot]}]
  (let [{:keys [actions table-size stack-size collected-pot title] answer :strategy} spot
        [strategy set-strategy!] (hooks/use-state #(keep-heights answer))
        [show-an set-show-an!] (hooks/use-state false)
        [mix set-mix!] (hooks/use-state {:allin 25, :raise 25, :call 25, :fold 25})
        strat-text (hooks/use-memo [strategy] (abbrv-strat strategy action-spec/label))]
    (<>
     ($ StudyLayout
        {:scenario
         (<>
          (d/h2 {:class-name (css :font-bold :text-2xl :my-2 :ml-2 :text-shadow-md
                                  [:narrow :m-0 {:overflow-wrap "anywhere"}])} (if (seq title) title "Range Test"))
          ($ TableContainer {:stack-size (scenario/stack-depth stack-size)
                             :collected-pot (scenario/starting-pot collected-pot)
                             :seats ((keyword table-size) seatnames) :actions actions}))
         :chart ($ Paintchart {:strategy strategy :on-paint #(set-strategy! paint-quiz-hand answer % mix)})
         :paint (<> ($ PaintControls {:mix mix :set-mix set-mix! :update mix})
                    ($ MixButtons {:set-mix! set-mix!}))
         :buttons (<>
                   (d/button {:type "button" :on-click #(set-show-an! true)} "Submit")
                   (d/button {:type "button" :on-click #(set-strategy! (keep-heights answer))} "Clear"))
         :summary ($ StrategySummary {:strat-text strat-text})})

     (when show-an
       ($ AccReport {:guess strategy :answer answer :on-close #(set-show-an! false)
                     :set-strategy! set-strategy!})))))

(defnc RangeTest []
  (let [[params] (router/useSearchParams)
        location (router/useLocation)
        spot (hooks/use-memo [params] (scenario/from-params params))]
    ($ Quiz {:key (.-key location) :spot spot})))
