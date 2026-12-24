(ns app.components.accreport
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.percentgauge :refer [PercentGauge]]
            [app.components.cardchart :refer [CardChart]]
            [app.components.freqchart :refer [FreqBar]]
            [app.utils.strategy :refer [strat-accuracy percent-summary diff-summary abbrv-range]]))

(def ^:private report-button
  (css :rounded-md :bg-charcoal :text-white
       [:narrow :min-h-11 :px-3 {:padding-block ".45rem"}
        [:enabled-hover {:background "#303030"}]]
       [:focus-visible :outline :outline-white :outline-2 :outline-offset-2]))

(def ^:private compact-label (css [:desktop :hidden]))

(defnc AccReport [{:keys [guess set-guess! answer on-close]}]
  (let [dialog (hooks/use-ref nil)
        [selected set-selected!] (hooks/use-state nil)
        [hovered set-hovered!] (hooks/use-state nil)
        accuracy (hooks/use-memo [guess answer] (strat-accuracy guess answer))
        results (hooks/use-memo
                 [guess answer]
                 (let [diff (diff-summary guess answer)]
                   {:mistakes (mapv first (filter #(<= 2 (second %) 5) diff))
                    :blunders (mapv first (filter #(> (second %) 5) diff))}))
        highlighted (get results (or hovered selected))]
    (hooks/use-layout-effect
     :once
     (let [el (.-current dialog)]
       (.showModal el)
       #(.close el)))

    (d/dialog {:ref dialog :aria-labelledby "score-title"
               :class-name (css :m-auto :p-0 :overflow-auto :overscroll-contain :rounded-xl :text-white :bg-neutral-600
                                {:--score-gutter "clamp(.75rem, 2vw, 1.5rem)"
                                 :width "calc(100% - 1rem)" :max-width "96rem" :max-height "calc(100dvh - 1rem)"
                                 :box-shadow "0 1rem 3rem rgb(0 0 0 / .3)"}
                                ["&::backdrop" :overflow-hidden :overscroll-contain :touch-none
                                 {:background "rgb(30 41 59 / .7)"}]
                                ["@media (min-width: 46rem)"
                                 {:width "calc(100% - 2rem)" :max-height "calc(100dvh - 2rem)"}]
                                [:portrait :max-w-2xl]
                                [:desktop :p-5 :text-black :shadow-xl :max-w-none :my-5 :top-0
                                 {:width "85%" :bottom "auto"
                                  :max-height "calc(100dvh - 2.5rem)" :background "rgb(120 120 120)"}
                                 ["&::backdrop" {:background "rgb(51 65 85 / .7)"}]])
               :on-close #(when-not (.. % -currentTarget -open) (on-close))}
      (d/header {:class-name (css :sticky :top-0 :z-1 :flex :items-center :justify-between :gap-4 :py-2 :bg-inherit :border-b
                                  {:padding-inline "var(--score-gutter)"
                                   :border-bottom-color "rgb(255 255 255 / .2)"}
                                  [:desktop :p-0 :border-0])}
        (d/h2 {:id "score-title" :class [compact-label (css :text-xl :font-bold)]} "Results")
        (d/button {:class [report-button (css [:desktop :px-2 :py-1])]
                   :on-click on-close} "Close"))
      (d/div {:class-name (css :grid :grid-cols-1 :items-start
                               {:grid-template-areas "'summary' 'guess' 'answer'"
                                :gap "var(--score-gutter)" :padding "var(--score-gutter)"}
                               ["@media (min-width: 46rem) and (aspect-ratio >= 1)" :grid-cols-2
                                {:grid-template-areas "'summary summary' 'guess answer'"}]
                               [:desktop :flex :p-0 :gap-0])}
        (d/section {:aria-label "Score breakdown"
                    :class-name (css :grid :items-center :gap-4 {:grid-area "summary"}
                                     ["@media (min-width: 46rem)" {:grid-template-columns "minmax(0, 1.3fr) minmax(0, 1fr)"}]
                                     [:desktop :flex :flex-col :gap-0 {:width "30%" :order 2}])}
          (d/div {:class-name (css :flex :flex-wrap :items-center :justify-center :gap-3 [:desktop :contents])}
            (d/figure {:class-name (css :grid :justify-items-center :font-semibold)}
              (d/figcaption {:class-name compact-label} "Accuracy")
              (if (some? accuracy)
                (d/div {:class-name (css :w-32 :aspect-square [:desktop {:width "200px"}]) :role "img" :aria-label (str accuracy "%")}
                  ($ PercentGauge {:percentage accuracy}))
                (d/p "No hands in this range.")))
            (d/div {:class-name (css :grow :shrink :basis-48 :max-w-68
                                    [:desktop :flex-none {:width "250px"}])}
              (d/div {:class-name (css :flex :justify-between :mb-1 :font-semibold [:desktop :hidden])} (d/span "Your range") (d/span "Answer"))
              ($ FreqBar {:left (percent-summary guess) :right (percent-summary answer)})))
          (d/div {:class-name (css :grid :grid-cols-2 :gap-2 [:desktop :contents])}
            (for [[category label] [[:mistakes "Mistakes"] [:blunders "Blunders"]]
                  :let [hands (get results category)
                        selected? (= selected category)]]
              (d/button {:key (name category)
                         :class [report-button
                                 (css :flex :flex-col :items-start :text-left :wrap-anywhere
                                      [:narrow :border {:border-color "rgb(255 255 255 / .3)"}]
                                      [:desktop :w-4of5 :m-1 :p-1 :border-2 :border-black
                                       :rounded-none :bg-transparent :text-black])
                                 (when selected? (css [:narrow :border-white {:background "#303030"}]))]
                         :aria-pressed selected? :disabled (empty? hands)
                         :on-pointer-enter #(when (= "mouse" (.-pointerType %)) (set-hovered! category))
                         :on-pointer-leave #(set-hovered! nil)
                         :on-click #(set-selected! (when-not selected? category))}
                (d/strong {:class-name (css [:desktop :font-normal :text-white
                                             ["&::after" {:content "':'"}]])} label)
                (if (seq hands) (d/span (abbrv-range hands)) (d/span {:class-name compact-label} "None"))))
            (d/button {:class [report-button (css :justify-self-start :col-span-full [:desktop :m-3 :p-2])]
                       :on-click #(do (set-selected! nil) (set-guess! answer))} "Match Answer")))
        (for [[title strategy area] [["Your range" guess (css {:grid-area "guess" :order 1})]
                                     ["Answer" answer (css {:grid-area "answer" :order 3})]]]
          (d/section {:key title :aria-label title :class [area (css [:desktop :m-2 :w-1of2 :h-1of2])]}
            (d/h3 {:class [compact-label (css :mb-1.5 :text-lg :font-semibold)]} title)
            ($ CardChart {:strategy strategy :highlighted highlighted})))))))
