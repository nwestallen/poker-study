(ns app.theme)

(defn color
  "Resolve a theme color defined in app/theme.css, e.g. (color :red).
  For ECharts options and SVG attributes, which can't use var() directly."
  [k]
  (-> (js/getComputedStyle js/document.documentElement)
      (.getPropertyValue (str "--" (name k)))
      (.trim)))
