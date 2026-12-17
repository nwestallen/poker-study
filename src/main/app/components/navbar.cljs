(ns app.components.navbar
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            ["react-router-dom" :as router]))

(defnc Navbar []
  (let [navigate (router/useNavigate)]
    (d/nav {:class-name (css :bg-charcoal :p-4 :w-full :shadow-xl)}
      (d/div {:class-name (css :flex :space-x-4)}
        (for [[path label] [["/" "Test"] ["/create" "Create"] ["/postflop" "Postflop"]]]
          (d/button {:key path
                     :class-name (css :text-white :px-3 :py-2 :rounded :font-bold [:hover :text-sky-400])
                     :on-click #(navigate path)}
            label))))))
