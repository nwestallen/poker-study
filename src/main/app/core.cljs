(ns app.core
  {:shadow.css/include ["app/styles/theme.css"]}
  (:require [helix.core :refer [defnc $ <>]]
            ["react-dom/client" :as rdom]
            ["react-router-dom" :as router]
            [app.components.editor :refer [Editor]]
            [app.components.equity :refer [Equity]]
            [app.components.rangetest :refer [RangeTest]]
            [app.components.navbar :refer [Navbar]]))

(defnc app []
  {:helix/features {:fast-refresh true}}
  (<> ($ Navbar) ($ router/Outlet)))

(defn ^:export init []
  (let [root (rdom/createRoot (js/document.getElementById "root"))
        routes #js [#js {:Component app
                         :children #js [#js {:path "/" :Component RangeTest}
                                        #js {:path "/editor" :Component Editor}
                                        #js {:path "/equity" :Component Equity}]}]]
    (.render root ($ router/RouterProvider {:router (router/createBrowserRouter routes)}))))
