(ns build
  (:require
   [app.breakpoints :as breakpoints]
   [shadow.css.build :as cb]
   [clojure.java.io :as io]))

(defn theme-aliases
  "Tailwind-style aliases (:bg-red :text-red :border-red ...) for each
   --name variable defined in app/theme.css. Values stay in the css file;
   the aliases only reference them via var()."
  []
  (into {}
        (for [n (map second (re-seq #"--([a-z]+):" (slurp (io/resource "app/theme.css"))))
             [prefix prop] {"bg-" :background-color
                             "text-" :color
                             "border-" :border-color
                             "accent-" :accent-color}]
          [(keyword (str prefix n)) {prop (str "var(--" n ")")}])))

(defn css-release [& args]
  (let [stacked (str "not (" breakpoints/desktop ")")
        build-state
        (-> (cb/start)
            (update :aliases merge (theme-aliases)
                    {:desktop (str "@media " breakpoints/desktop)
                     :narrow (str "@media " stacked)
                     :wide-stacked (str "@media (min-width: 36rem) and (" stacked ")")})
            (cb/index-path (io/file "src" "main") {})
            (cb/generate
             '{:ui
               {:entries [app.core]}})
            (cb/minify)
            (cb/write-outputs-to (io/file "docs" "css")))]

    (doseq [mod (:outputs build-state)
            {:keys [warning-type] :as warning} (:warnings mod)]
      (prn [:CSS (name warning-type) (dissoc warning :warning-type)]))))

