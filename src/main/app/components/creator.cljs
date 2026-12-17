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
            [app.components.postflopform :refer [PostflopForm CopySpot]]
            [app.components.tableform :refer [TableForm]]
            [app.components.amountform :refer [AmountForm AnteForm]]
            [app.components.strategysummary :refer [StrategySummary]]
            [app.components.mixslider :refer [PaintControls]]
            [app.styles.actions :as action-spec]
            [app.utils.scenario :as scenario]
            [app.utils.postflop :as postflop]
            [app.utils.strategy :refer [all-fold convert-ranges simplify-strat abbrv-strat encode-strategy]]
            ["react-router-dom" :as router]))

(defnc ScenarioEditor [{:keys [params replace-params! postflop?]}]
  (let [[spot set-spot!] (hooks/use-state #((if postflop? postflop/from-params scenario/from-params) params))
        {:keys [strategy actions table-size stack-size collected-pot ante big-blind-ante? title]} spot
        [form-actions set-form-actions!] (hooks/use-state actions)
        [mix set-mix!] (hooks/use-state {:allin 25, :raise 25, :call 25, :fold 25})
        [height set-height!] (hooks/use-state 100)
        brush (hooks/use-memo [mix height] (update-vals mix #(js/parseFloat (.toFixed (* (/ height 100) %) 2))))
        strat-text (hooks/use-memo [strategy] (abbrv-strat strategy action-spec/label))
        encoded (hooks/use-memo [strategy] (encode-strategy strategy))
        share-params (hooks/use-memo [spot encoded postflop?]
                       ((if postflop? postflop/to-params scenario/to-params) spot encoded))
        copy-url (fn []
                   (-> (js/navigator.clipboard.writeText (str js/window.location.origin "/?" share-params))
                       (.then #(js/alert "Test URL copied to clipboard!"))
                       (.catch #(js/alert "Could not copy the test URL."))))]

    (hooks/use-effect
     [params share-params replace-params!]
     (when-not (= (str params) (str share-params))
       (replace-params! share-params))
     js/undefined)

    ($ StudyLayout
       {:creator? true
        :postflop? postflop?
        :scenario
        (<>
         (d/input {:type "text" :aria-label "Scenario title" :placeholder "Scenario title..."
                   :value title :on-change #(set-spot! assoc :title (.. % -target -value))
                   :class-name (css :w-full :p-2 :text-2xl :font-bold :border :border-gray-300 :rounded-md :text-shadow-md [:focus :border-blue :outline-none])})
         ($ TableContainer {:table ((if postflop? postflop/table-state scenario/table-state) spot)}))
        :chart ($ Paintchart {:strategy strategy :on-paint #(set-spot! assoc-in [:strategy %] brush)})
        :paint ($ PaintControls {:mix mix :set-mix set-mix! :height height :set-height set-height! :update brush})
        :buttons (<>
                  (d/button {:type "button" :on-click #(set-spot! update :strategy simplify-strat)} "Simplify")
                  (d/button {:type "button" :on-click #(set-spot! assoc :strategy all-fold)} "Clear")
                  (if postflop?
                    ($ CopySpot {:params share-params})
                    (d/button {:type "button" :on-click copy-url} "URL")))
        :settings (<> ($ TableForm {:size table-size :set-size! #(set-spot! assoc :table-size %)})
                      ($ AmountForm {:label "Stack Size" :value stack-size
                                     :on-change #(set-spot! assoc :stack-size %)})
                      ($ AmountForm {:label "Starting pot" :value collected-pot :placeholder "Preflop blinds"
                                     :on-change #(set-spot! assoc :collected-pot %)})
                      ($ AnteForm {:value ante :big-blind-ante? big-blind-ante?
                                   :disabled? (some? (scenario/starting-pot collected-pot))
                                   :on-change #(set-spot! assoc :ante %)
                                   :on-mode-change #(set-spot! assoc :big-blind-ante? %)}))
        :action-form (if postflop?
                       ($ PostflopForm {:spot spot :on-submit #(set-spot! merge %)})
                       ($ ActionForm {:actions form-actions :set-actions! set-form-actions!
                                      :on-submit #(set-spot! assoc :actions %)}))
        :range-form ($ RangeForm {:on-submit #(set-spot! assoc :strategy (convert-ranges %))})
        :summary ($ StrategySummary {:strat-text strat-text})})))

(defnc Creator [{:keys [postflop?]}]
  (let [[params set-params!] (router/useSearchParams)
        location (router/useLocation)
        navigate (router/useNavigate)
        route-state (.-state location)
        editor-key (or (some-> route-state (aget "scenarioEditorKey")) (.-key location))
        options #js {:replace true
                     :state (js/Object.assign #js {} route-state #js {:scenarioEditorKey editor-key})}
        fragment (.-hash location)
        replace-params! (fn [next-params]
                          (if (seq fragment)
                            (navigate #js {:search (str next-params) :hash fragment} options)
                            (set-params! next-params options)))]
    ($ ScenarioEditor {:key editor-key :params params :replace-params! replace-params! :postflop? postflop?})))
