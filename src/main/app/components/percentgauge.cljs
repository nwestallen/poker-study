(ns app.components.percentgauge
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.components.rechart :refer [EChart]]
            [app.theme :as theme]
            ["react-dom/client" :as rdom]))

(defnc PercentGauge [{:keys [percentage]}]
  ($ EChart
   {:option {
            :animation false
            :series [
                     {:type "gauge"
                      :startAngle 90
                      :endAngle -270
                      :color (if (< percentage 51) (theme/color :red) (if (< percentage 76) "gold" (theme/color :green)))
                      :pointer {:show false}
                      :progress {:show true :overlap false :roundCap true :clip false}
                      :axisLine {:lineStyle {:width 10 :color [[1 (theme/color :charcoal)]]}}
                      :splitLine {:show false :distance 0 :length 10}
                      :axisTick {:show false}
                      :axisLabel {:show false :distance 50}
                      :data [{
                              :value percentage
                              :name ""
                              :title {:offsetCenter ["0%" "-15%"]}
                              :detail {:offsetCenter ["0%" "0%"]}
                              }]
                      :title {:fontSize 14}
                      :detail {:color "inherit" :formatter "{value}%" :fontSize 36}}
                     ]
            }
   }
  ))
