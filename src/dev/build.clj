(ns build
  (:require
   [app.styles.breakpoints :as breakpoints]
   [shadow.css.build :as cb]
   [clojure.java.io :as io]))

(defn theme-aliases []
  (into {}
        (for [n (map second (re-seq #"--([a-z]+):" (slurp (io/resource "app/styles/theme.css"))))
             [prefix prop] {"bg-" :background-color
                             "text-" :color
                             "border-" :border-color
                             "outline-" :outline-color
                             "accent-" :accent-color}]
          [(keyword (str prefix n)) {prop (str "var(--" n ")")}])))

(def utilities
  {:contents {:display "contents"}
   :content-start {:align-content "start"}
   :col-span-full {:grid-column "1 / -1"}
   :container-inline {:container-type "inline-size"}
   :wrap-anywhere {:overflow-wrap "anywhere"}
   :appearance-none {:appearance "none"}
   :touch-none {:touch-action "none"}
   :overscroll-contain {:overscroll-behavior "contain"}
   :z-1 {:z-index 1}
   :top-1of2 {:top "50%"}
   :left-1of2 {:left "50%"}
   :-translate-1of2 {:transform "translate(-50%, -50%)"}
   :outline-2 {:outline-width "2px"}
   :outline-offset-2 {:outline-offset "2px"}
   :drop-shadow {:filter "drop-shadow(2px 2px 2px rgba(0,0,0,0.2))"}
   :enabled-hover "&:enabled:hover"
   :portrait "@media (aspect-ratio < 1)"})

(defn css-release [& args]
  (let [stacked (str "not (" breakpoints/desktop ")")
        build-state
        (-> (cb/start)
            (update :aliases merge utilities (theme-aliases)
                    {:desktop (str "@media " breakpoints/desktop)
                     :narrow (str "@media " stacked)
                     :wide-stacked (str "@media (min-width: 36rem) and (" stacked ")")})
            (cb/index-path (io/file "src" "main") {})
            (cb/generate
             '{:ui
               {:entries [app.core]}})
            (cb/minify)
            (cb/write-outputs-to (io/file "docs" "css")))]

    (doseq [chunk (vals (:chunks build-state))
            {:keys [warning-type] :as warning} (:warnings chunk)]
      (prn [:CSS (name warning-type) (dissoc warning :warning-type)]))))

