(ns app.components.postflop
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.studylayout :refer [StudyLayout]]
            [app.components.paintchart :refer [Paintchart]]
            [app.components.rangeform :refer [RangeForm]]
            [app.components.pokertable :refer [TableContainer]]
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

(defnc PostflopEditor [{:keys [params replace-params!]}]
  (let [[spot set-spot!] (hooks/use-state #(postflop/from-params params))
        {:keys [strategy actions board table-size stack-size collected-pot ante big-blind-ante? title at]} spot
        [mix set-mix!] (hooks/use-state {:allin 25, :raise 25, :call 25, :fold 25})
        [height set-height!] (hooks/use-state 100)
        brush (hooks/use-memo [mix height] (update-vals mix #(js/parseFloat (.toFixed (* (/ height 100) %) 2))))
        strat-text (hooks/use-memo [strategy] (abbrv-strat strategy action-spec/label))
        encoded (hooks/use-memo [strategy] (encode-strategy strategy))
        hand (hooks/use-memo [actions board table-size stack-size collected-pot ante big-blind-ante?]
               (postflop/timeline spot))
        table (postflop/table-state hand at)
        share-params (hooks/use-memo [spot encoded hand]
                       (postflop/to-params (cond-> spot (some? at) (assoc :at (:at table))) encoded))]

    (hooks/use-effect
     [params share-params replace-params!]
     (when-not (= (str params) (str share-params))
       (replace-params! share-params))
     js/undefined)

    ($ StudyLayout
       {:editor? true
        :wide-controls? true
        :scenario
        (<>
         (d/input {:type "text" :aria-label "Scenario title" :placeholder "Scenario title..."
                   :value title :on-change #(set-spot! assoc :title (.. % -target -value))
                   :class-name (css :w-full :p-2 :text-2xl :font-bold :border :border-gray-300 :rounded-md :text-shadow-md [:focus :border-blue :outline-none])})
         ($ TableContainer {:table table :on-seek #(set-spot! assoc :at %)}))
        :chart ($ Paintchart {:strategy strategy :on-paint #(set-spot! assoc-in [:strategy %] brush)})
        :paint ($ PaintControls {:mix mix :set-mix set-mix! :height height :set-height set-height! :update brush})
        :buttons (<>
                  (d/button {:type "button" :on-click #(set-spot! update :strategy simplify-strat)} "Simplify")
                  (d/button {:type "button" :on-click #(set-spot! assoc :strategy all-fold)} "Clear")
                  ($ CopySpot {:params share-params}))
        :settings (<> ($ TableForm {:size table-size :set-size! #(set-spot! assoc :table-size %)})
                      ($ AmountForm {:label "Stack Size" :value stack-size
                                     :on-change #(set-spot! assoc :stack-size %)})
                      ($ AmountForm {:label "Starting pot" :value collected-pot :placeholder "Preflop blinds"
                                     :on-change #(set-spot! assoc :collected-pot %)})
                      ($ AnteForm {:value ante :big-blind-ante? big-blind-ante?
                                   :disabled? (some? (scenario/starting-pot collected-pot))
                                   :on-change #(set-spot! assoc :ante %)
                                   :on-mode-change #(set-spot! assoc :big-blind-ante? %)}))
        :action-form ($ PostflopForm {:spot spot :on-submit #(set-spot! merge % {:at nil})})
        :range-form ($ RangeForm {:on-submit #(set-spot! assoc :strategy (convert-ranges %))})
        :summary ($ StrategySummary {:strat-text strat-text})})))

(defnc Postflop []
  (let [[params set-params!] (router/useSearchParams)
        location (router/useLocation)
        navigate (router/useNavigate)
        route-state (.-state location)
        editor-key (or (some-> route-state (aget "postflopEditorKey")) (.-key location))
        options #js {:replace true
                     :state (js/Object.assign #js {} route-state #js {:postflopEditorKey editor-key})}
        fragment (.-hash location)
        replace-params! (fn [next-params]
                          (if (seq fragment)
                            (navigate #js {:search (str next-params) :hash fragment} options)
                            (set-params! next-params options)))]
    ($ PostflopEditor {:key editor-key :params params :replace-params! replace-params!})))
