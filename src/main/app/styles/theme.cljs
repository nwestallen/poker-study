(ns app.styles.theme)

(defn color [k]
  (-> (js/getComputedStyle js/document.documentElement)
      (.getPropertyValue (str "--" (name k)))
      (.trim)))
