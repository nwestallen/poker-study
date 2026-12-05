(ns app.components.rechart
  (:require
    ["echarts" :as echarts]
    ["react-dom/client" :as rdom]
    [helix.core :refer [defnc]]
    [helix.dom :as d]
    [helix.hooks :as hooks]
    [shadow.css :refer [css]]
    [cljs-bean.core :refer [->js]]))

(defnc EChart
  [{:keys [option theme] :as _props}]
  (let [container-ref (hooks/use-ref nil)]
    (hooks/use-effect
      [option theme]
      (when-let [el (.-current container-ref)]
        (let [chart (echarts/init el theme)
              observer (js/ResizeObserver. #(.resize chart))]
          (.setOption chart (->js option))
          (.observe observer el)
          (fn [] (.disconnect observer) (.dispose chart))))
      )
    (d/div
      {:ref        container-ref
       :class-name (css :w-full :h-full)})))

