(ns app.components.accreport
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [clojure.set :as set]
            [shadow.css :refer [css]]
            [app.components.percentgauge :refer [PercentGauge]]
            [app.components.cardchart :refer [PureChart]]
            [app.components.freqchart :refer [FreqBar]]
            [app.utils.strategy :refer [strat-accuracy percent-summary diff-summary all-fold abbrv-range]]))

(def all-hands (set (keys all-fold)))

(def ^:private report-button
  (css :rounded-md :bg-charcoal :text-white
       [:narrow {:min-height "2.75rem" :padding ".45rem .75rem"}
        ["&:enabled:hover" {:background "#303030"}]]
       ["&:focus-visible" {:outline "2px solid white" :outline-offset "2px"}]))

(def ^:private compact-label (css [:desktop :hidden]))

(defnc AccReport [{:keys [guess answer on-close set-strategy!]}]
  (let [dialog (hooks/use-ref nil)
        [selected set-selected!] (hooks/use-state nil)
        [hovered set-hovered!] (hooks/use-state nil)
        accuracy (hooks/use-memo [guess answer] (strat-accuracy guess answer))
        results (hooks/use-memo
                 [guess answer]
                 (let [diff (diff-summary guess answer)]
                   {:mistakes (mapv first (filter #(<= 2 (second %) 5) diff))
                    :blunders (mapv first (filter #(> (second %) 5) diff))}))
        highlighted (get results (or hovered selected))
        hidelist (if (seq highlighted) (set/difference all-hands (set highlighted)) #{})]
    (hooks/use-layout-effect
     :once
     (let [el (.-current dialog)]
       (.showModal el)
       #(.close el)))

    (d/dialog {:ref dialog :aria-labelledby "score-title"
               :class-name (css :m-auto :p-0 :overflow-auto :rounded-xl :text-white
                                {:--score-gutter "clamp(.75rem, 2vw, 1.5rem)"
                                 :width "calc(100% - 1rem)" :max-width "96rem" :max-height "calc(100dvh - 1rem)"
                                 :overscroll-behavior "contain" :background "#525252"
                                 :box-shadow "0 1rem 3rem rgb(0 0 0 / .3)"}
                                ["&::backdrop" :overflow-hidden
                                 {:background "rgb(30 41 59 / .7)" :overscroll-behavior "contain" :touch-action "none"}]
                                ["@media (min-width: 46rem)"
                                 {:width "calc(100% - 2rem)" :max-height "calc(100dvh - 2rem)"}]
                                ["@media (aspect-ratio < 1)" {:max-width "42rem"}]
                                [:desktop :p-5 :text-black :shadow-xl
                                 {:width "85%" :max-width "none" :margin "1.25rem auto" :top "0" :bottom "auto"
                                  :max-height "calc(100dvh - 2.5rem)" :background "rgb(120 120 120)"}
                                 ["&::backdrop" {:background "rgb(51 65 85 / .7)"}]])
               :on-close #(when-not (.. % -currentTarget -open) (on-close))}
      (d/header {:class-name (css :sticky :top-0 :flex :items-center :justify-between :gap-4
                                  {:z-index 1 :padding ".5rem var(--score-gutter)"
                                   :border-bottom "1px solid rgb(255 255 255 / .2)" :background "inherit"}
                                  [:desktop :p-0 :border-0])}
        (d/h2 {:id "score-title" :class-name (str compact-label " " (css :text-xl :font-bold))} "Results")
        (d/button {:class-name (str report-button " " (css [:desktop :px-2 :py-1]))
                   :on-click #(.close (.-current dialog))} "Close"))
      (d/div {:class-name (css :grid :items-start
                               {:grid-template-columns "minmax(0, 1fr)" :grid-template-areas "'summary' 'guess' 'answer'"
                                :gap "var(--score-gutter)" :padding "var(--score-gutter)"}
                               ["@media (min-width: 46rem) and (aspect-ratio >= 1)"
                                {:grid-template-columns "repeat(2, minmax(0, 1fr))"
                                 :grid-template-areas "'summary summary' 'guess answer'"}]
                               [:desktop :flex :p-0 :gap-0])}
        (d/section {:aria-label "Score breakdown"
                    :class-name (css :grid :items-center :gap-4 {:grid-area "summary"}
                                     ["@media (min-width: 46rem)" {:grid-template-columns "minmax(0, 1.3fr) minmax(0, 1fr)"}]
                                     [:desktop :flex :flex-col :items-center :gap-0 {:width "30%" :order 2}])}
          (d/div {:class-name (css :flex :flex-wrap :items-center :justify-center :gap-3 [:desktop {:display "contents"}])}
            (d/figure {:class-name (css :grid :justify-items-center :font-semibold)}
              (d/figcaption {:class-name compact-label} "Accuracy")
              (if (some? accuracy)
                (d/div {:class-name (css :w-32 {:aspect-ratio "1"} [:desktop {:width "200px"}]) :role "img" :aria-label (str accuracy "%")}
                  ($ PercentGauge {:percentage accuracy}))
                (d/p "No hands in this range.")))
            (d/div {:class-name (css {:flex "1 1 12rem" :max-width "17rem"}
                                    [:desktop :flex-none {:width "250px"}])}
              (d/div {:class-name (css :flex :justify-between :mb-1 :font-semibold [:desktop :hidden])} (d/span "Your range") (d/span "Answer"))
              ($ FreqBar {:left (percent-summary guess) :right (percent-summary answer)})))
          (d/div {:class-name (css :grid :gap-2 :content-start {:grid-template-columns "repeat(2, minmax(0, 1fr))"}
                                   [:desktop {:display "contents"}])}
            (for [[category label] [[:mistakes "Mistakes"] [:blunders "Blunders"]]
                  :let [hands (get results category)]]
              (d/button {:key (name category)
                         :class-name (str report-button " "
                                          (css :flex :flex-col :items-start :text-left {:overflow-wrap "anywhere"}
                                               [:narrow {:border "1px solid rgb(255 255 255 / .3)"}
                                                ["&[aria-pressed=true]" :border-white {:background "#303030"}]]
                                               [:desktop {:width "80%"} :m-1 :p-1 :border-2 :border-black
                                                :rounded-none :bg-transparent :text-black]))
                         :aria-pressed (= selected category) :disabled (empty? hands)
                         :on-pointer-enter #(when (= "mouse" (.-pointerType %)) (set-hovered! category))
                         :on-pointer-leave #(set-hovered! nil)
                         :on-click #(set-selected! (if (= selected category) nil category))}
                (d/strong {:class-name (css [:desktop :font-normal :text-white
                                             ["&::after" {:content "':'"}]])} label)
                (if (seq hands) (d/span (abbrv-range hands)) (d/span {:class-name compact-label} "None"))))
            (d/button {:class-name (str report-button " " (css :justify-self-start {:grid-column "1 / -1"}
                                                         [:desktop :m-3 :p-2]))
                       :on-click #(do (set-selected! nil) (set-strategy! answer))} "Match Answer")))
        (for [[title strategy area] [["Your range" guess (css {:grid-area "guess" :order 1})]
                                     ["Answer" answer (css {:grid-area "answer" :order 3})]]]
          (d/section {:key title :aria-label title :class-name (str area " " (css [:desktop :m-2 {:width "50%" :height "50%"}]))}
            (d/h3 {:class-name (str compact-label " " (css :mb-1.5 :text-lg :font-semibold))} title)
            ($ PureChart {:strategy strategy :hidelist hidelist})))))))
