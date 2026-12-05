(ns app.components.creator
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.studylayout :refer [StudyLayout]]
            [app.components.paintchart :refer [Paintchart]]
            [app.components.rangeform :refer [RangeForm]]
            [app.components.pokertable :refer [TableContainer]]
            [app.components.actionform :refer [ActionForm]]
            [app.components.tableform :refer [TableForm]]
            [app.components.amountform :refer [AmountForm]]
            [app.components.strategysummary :refer [StrategySummary]]
            [app.components.mixslider :refer [PaintControls]]
            [app.actions :as action-spec]
            [app.scenario :as scenario]
            [app.utils.strategy :refer [all-fold convert-ranges simplify-strat abbrv-strat encode-strategy]]
            [app.utils.tablelogic :refer [seatnames]]
            ["react-router-dom" :as router]))

(defnc ScenarioEditor [{:keys [initial]}]
  (let [[spot set-spot!] (hooks/use-state initial)
        {:keys [strategy actions table-size stack-size collected-pot title]} spot
        [form-actions set-form-actions!] (hooks/use-state actions)
        [mix set-mix!] (hooks/use-state {:allin 25, :raise 25, :call 25, :fold 25})
        [height set-height!] (hooks/use-state 100)
        brush (hooks/use-memo [mix height] (update-vals mix #(js/parseFloat (.toFixed (* (/ height 100) %) 2))))
        strat-text (hooks/use-memo [strategy] (abbrv-strat strategy action-spec/label))
        encoded (hooks/use-memo [strategy] (encode-strategy strategy))
        query (hooks/use-memo [spot encoded] (scenario/query-string spot encoded))
        copy-url (fn []
                   (-> (js/navigator.clipboard.writeText (str js/window.location.origin "/?" query))
                       (.then #(js/alert "Test URL copied to clipboard!"))
                       (.catch #(js/alert "Could not copy the test URL."))))]

    (hooks/use-effect
     [query]
     (let [location js/window.location]
       (when-not (= (str "?" query) (.-search location))
         (.replaceState js/history (.-state js/history) ""
                        (str (.-pathname location) "?" query (.-hash location)))))
     js/undefined)

    ($ StudyLayout
       {:creator? true
        :scenario
        (<>
         (d/input {:type "text" :aria-label "Scenario title" :placeholder "Scenario title..."
                   :value title :on-change #(set-spot! assoc :title (.. % -target -value))
                   :class-name (css :w-full :p-2 :text-2xl :font-bold :border :border-gray-300 :rounded-md :text-shadow-md [:focus :border-blue :outline-none])})
         ($ TableContainer {:stack-size (scenario/stack-depth stack-size)
                            :collected-pot (scenario/starting-pot collected-pot)
                            :seats ((keyword table-size) seatnames) :actions actions}))
        :chart ($ Paintchart {:strategy strategy :on-paint #(set-spot! assoc-in [:strategy %] brush)})
        :paint ($ PaintControls {:mix mix :set-mix set-mix! :height height :set-height set-height! :update brush})
        :buttons [["Simplify" #(set-spot! update :strategy simplify-strat)]
                  ["Clear" #(set-spot! assoc :strategy all-fold)]
                  ["URL" copy-url]]
        :settings (<> ($ TableForm {:size table-size :set-size! #(set-spot! assoc :table-size %)})
                      ($ AmountForm {:label "Stack Size" :value stack-size
                                     :on-change #(set-spot! assoc :stack-size %)})
                      ($ AmountForm {:label "Starting pot" :value collected-pot :placeholder "Preflop blinds"
                                     :on-change #(set-spot! assoc :collected-pot %)}))
        :action-form ($ ActionForm {:actions form-actions :set-actions! set-form-actions!
                                    :on-submit #(set-spot! assoc :actions %)})
        :range-form ($ RangeForm {:on-submit #(set-spot! assoc :strategy (convert-ranges %))})
        :summary ($ StrategySummary {:strat-text strat-text})})))

(defnc Creator []
  (let [location (router/useLocation)
        search (.-search location)
        initial (hooks/use-memo [search] (scenario/from-search search))]
    ($ ScenarioEditor {:key (.-key location) :initial initial})))
