(ns app.components.mixslider
  (:require [helix.core :refer [defnc $]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.actions :as action-spec]
            [app.utils.strategy :refer [actions mix-boundaries move-boundary]]))

(defnc PercentInput [{:keys [value on-change]}]
  (let [[empty? set-empty!] (hooks/use-state false)]
    (d/input {:type "text" :input-mode "numeric"
              :class-name (css :w-full :text-center :bg-transparent [:narrow :min-w-0 :text-base])
              :value (if empty? "" value)
              :on-blur #(set-empty! false)
              :on-change (fn [e]
                           (let [text (.. e -target -value)]
                             (set-empty! (= "" text))
                             (when-let [n (parse-long text)]
                               (when (<= 0 n 100) (on-change n)))))})))

(defnc ActionInputs [{:keys [mix on-change]}]
  (d/div {:class-name (css :flex :w-full :text-xs
                           [:narrow :grid :gap-1
                            {:grid-template-columns "repeat(auto-fit, minmax(min(100%, 2.5rem), 1fr))"}])}
    (for [action actions]
      (d/label {:key (name action)
                :class-name (str (css :flex-1 :p-1 :rounded-md :text-white :text-center
                                      [:narrow :min-w-0 :px-0 :font-semibold {:font-size "0.8rem"}])
                                 " " (action-spec/bg-class action))}
        (d/span {:class-name (css :block)} (action-spec/label action))
        ($ PercentInput {:value (get mix action 0) :on-change #(on-change (assoc mix action %))})))))

(def ^:private thumb-style
  (css :absolute :w-full :h-0
       {:top "50%" :appearance "none" :pointer-events "none"}
       ["&::-webkit-slider-thumb" :box-content :border-0
        {:appearance "none" :background-color "lightgrey"
         :width "14px" :height "20px" :border-radius "3px"
         :cursor "pointer" :pointer-events "auto"}]
       ["&::-moz-range-thumb" :box-content :border-0
        {:background-color "lightgrey"
         :width "14px" :height "20px" :border-radius "3px"
         :cursor "pointer" :pointer-events "auto"}]))

(defnc MixSlider [{:keys [mix on-change]}]
  (let [bounds (mix-boundaries mix)]
    (d/div {:class-name (css :relative :w-full :shadow-lg
                             [:narrow :grid :items-center :h-8 :shadow-none])}
      (d/svg {:class-name (css :w-full :rounded-sm :overflow-hidden {:height "14px"} [:narrow :shadow-lg])
              :viewBox "0 0 100 12" :preserveAspectRatio "none" :aria-hidden true}
        (map (fn [i x {:keys [pct color]}]
               (d/rect {:key i :x x :width pct :height 12 :fill color}))
             (range) (cons 0 bounds) (action-spec/mix->segments mix)))
      (for [[i bound] (map-indexed vector bounds)]
        (d/input {:type "range" :min 0 :max 100 :key i :class-name thumb-style
                  :aria-label (str (action-spec/label (nth actions i)) " mix boundary")
                  :value bound
                  :on-change #(on-change (move-boundary mix i (.. % -target -valueAsNumber)))})))))
