(ns app.components.editor
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            ["react-router-dom" :as router]
            [shadow.css :refer [css]]
            [app.components.handreplayer :refer [HandReplayer use-table]]
            [app.components.strategyeditor :refer [StrategyEditor]]
            [app.components.studylayout :refer [StudyLayout]]
            [app.styles.forms :as form]
            [app.utils.postflop :as postflop]
            [app.utils.strategy :refer [encode-strategy]]))

(defnc CopyTestURL [{:keys [test-url]}]
  (let [[message set-message!] (hooks/use-state nil)
        copy (fn []
               (if-let [clipboard js/navigator.clipboard]
                 (-> (.writeText clipboard (test-url))
                     (.then #(set-message! "Copied"))
                     (.catch #(set-message! "Copy failed")))
                 (set-message! "Copy failed")))]
    (hooks/use-effect
     [message]
     (when message
       (let [timer (js/setTimeout #(set-message! nil) 1800)]
         #(js/clearTimeout timer))))
    (d/button {:type "button" :class-name (str form/button " " (css :flex-none))
               :on-click copy :aria-live "polite" :title "Copy test URL"}
      (or message "Test URL"))))

(defnc Editor []
  (let [location (router/useLocation)
        navigate (router/useNavigate)
        query (.-search location)
        params (hooks/use-memo [query] (js/URLSearchParams. query))
        spot (hooks/use-memo [params] (postflop/from-params params))
        table (use-table spot)
        encoded (.get params "strategy")
        test-url (fn []
                   (let [decision (postflop/through-position spot table)]
                     (str js/window.location.origin "/?" (postflop/to-params decision encoded))))
        update-spot! (fn [changes]
                       (let [answer (if-let [strategy (:strategy changes)] (encode-strategy strategy) encoded)
                             updated (postflop/to-params (merge spot changes) answer)]
                         (navigate #js {:search (str updated) :hash (.-hash location)}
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
                                    ["@media (aspect-ratio < 1)" :mx-auto {:max-width "28rem"}])}
          (d/input {:type "text" :aria-label "Scenario title" :placeholder "Scenario title..."
                    :value (:title spot) :on-change #(update-spot! {:title (.. % -target -value)})
                    :class-name (css :min-w-0 :w-full :p-2 :text-2xl :font-bold :border :border-gray-300
                                     :rounded-md :text-shadow-md [:focus :border-blue :outline-none])})
          ($ CopyTestURL {:test-url test-url}))
        ($ HandReplayer {:spot (dissoc spot :title :strategy) :table table :on-change update-spot!}))
      ($ StrategyEditor {:strategy (:strategy spot) :on-change #(update-spot! {:strategy %})}))))
