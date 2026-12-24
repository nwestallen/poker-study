(ns app.components.editor
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            ["react-router-dom" :as router]
            [shadow.css :refer [css]]
            [app.components.handreplayer :refer [HandReplayer]]
            [app.components.rangebreakdown :refer [RangeBreakdown]]
            [app.components.strategyeditor :refer [StrategyEditor]]
            [app.components.studylayout :refer [StudyLayout strategy-layout]]
            [app.styles.forms :as form]
            [app.utils.postflop :as postflop]
            [app.utils.strategy :refer [encode-strategy]]))

(defn- use-table [spot]
  (let [{:keys [actions board hole-cards awards table-size stack-size stack-overrides
                small-blind collected-pot ante big-blind-ante? at]} spot
        hand (hooks/use-memo [actions board hole-cards awards table-size stack-size stack-overrides
                              small-blind collected-pot ante big-blind-ante?]
               (postflop/timeline spot))]
    (hooks/use-memo [hand at] (postflop/table-state hand at))))

(defnc CopyTestURL [{:keys [on-copy]}]
  (let [[message set-message!] (hooks/use-state nil)
        copy #(-> (on-copy)
                  (.then (fn [] (set-message! "Copied")))
                  (.catch (fn [] (set-message! "Copy failed"))))]
    (hooks/use-effect
     [message]
     (when message
       (let [timer (js/setTimeout #(set-message! nil) 1800)]
         #(js/clearTimeout timer))))
    (d/button {:type "button" :class [form/button (css :flex-none)]
               :on-click copy :aria-live "polite" :title "Copy test URL"}
      (or message "Test URL"))))

(defnc Editor []
  {:helix/features {:fast-refresh true}}
  (let [location (router/useLocation)
        navigate (router/useNavigate)
        query (.-search location)
        params (hooks/use-memo [query] (js/URLSearchParams. query))
        last-edit (hooks/use-ref nil)
        spot (hooks/use-memo [params]
               (if (= query (:search @last-edit)) (:spot @last-edit) (postflop/from-params params)))
        table (use-table spot)
        encoded (.get params "strategy")
        copy-test-url! (fn []
                         (if-let [clipboard js/navigator.clipboard]
                           (let [decision (postflop/through-position spot table)
                                 url (str js/window.location.origin "/?" (postflop/to-params decision encoded))]
                             (.writeText clipboard url))
                           (js/Promise.reject)))
        update-spot! (fn [changes]
                       (let [answer (if-let [strategy (:strategy changes)] (encode-strategy strategy) encoded)
                             updated (merge spot changes)
                             search (str "?" (postflop/to-params updated answer))]
                         (reset! last-edit {:search search :spot updated})
                         (navigate #js {:search search :hash (.-hash location)}
                                   #js {:replace true :flushSync true})))]
    (hooks/use-effect
     [spot]
     (when (and (some? (:at spot)) (not= (:at spot) (:at table)))
       (let [valid (js/URLSearchParams. params)]
         (.set valid "at" (:at table))
         (navigate #js {:search (str valid) :hash (.-hash location)} #js {:replace true})))
     js/undefined)

    ($ StudyLayout
      (d/div {:class-name (css :flex :flex-col :min-w-0 :gap-4)}
        (d/header {:class-name (css :flex :items-center :gap-3 :w-full
                                    [:portrait :mx-auto :max-w-md])}
          (d/input {:type "text" :aria-label "Scenario title" :placeholder "Scenario title..."
                    :value (:title spot) :on-change #(update-spot! {:title (.. % -target -value)})
                    :class-name (css :min-w-0 :w-full :p-2 :text-2xl :font-bold :border :border-gray-300
                                     :rounded-md [:focus :border-blue :outline-none])})
          ($ CopyTestURL {:on-copy copy-test-url!}))
        ($ HandReplayer {:spot (dissoc spot :title :strategy) :table table :on-change update-spot!})
        ($ RangeBreakdown {:key (pr-str [encoded (:cards table)])
                           :strategy (:strategy spot) :board (:cards table)}))
      ($ StrategyEditor {:class-name strategy-layout :strategy (:strategy spot)
                         :on-change #(update-spot! {:strategy %})}))))
