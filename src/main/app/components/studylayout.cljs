(ns app.components.studylayout
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]))

(defnc StudyLayout [{:keys [header children]}]
  (d/main {:class-name (css :grid :items-start :gap-4
                            [:desktop :mx-4 :mt-6 :mb-4
                             {:grid-template-columns "repeat(2, minmax(0, 1fr)) max(14rem, 15.5%)"}]
                            [:narrow :mx-auto :max-w-2xl :grid-cols-1
                             {:padding "clamp(0.75rem, 1.5vw, 1.75rem)"}])}
    (when header
      (d/header {:class-name (css :min-w-0 :col-span-full)} header))
    children))

(def strategy-layout
  (css :grid :min-w-0 :items-start :gap-4
       [:desktop {:grid-column "span 2" :grid-template-columns "subgrid"}]
       [:narrow :grid-cols-1 :gap-3]))
