(ns app.components.cards
  (:require [helix.core :refer [defnc $ <>]]
            [helix.hooks :as hooks]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            ["react-dom/client" :as rdom]
            [clojure.walk :as walk]
            [goog.string :as gstring]
            [goog.string.format]
            [app.styles.cards :refer [cards]]))

(def colors
  {
   "s" (css :text-charcoal)
   "h" (css :text-red)
   "c" (css :text-green)
   "d" (css :text-blue)
   })

(def shapes
  {
   "s" "♠︎"
   "h" "♥︎"
   "c" "♣︎"
   "d" "♦︎"
   })

(defn card-text [text]
  (d/span {:key text :class-name (get colors (last text))} (str (first text) (get shapes (last text)))))

(defn hand-text [& strings]
  (map card-text strings))

(defn- card-label [text]
  (str (get {"A" "Ace" "K" "King" "Q" "Queen" "J" "Jack" "T" "Ten"} (first text) (first text))
       " of " (get {"s" "spades" "h" "hearts" "c" "clubs" "d" "diamonds"} (last text))))

(defn card-img [text]
  (d/div {:role "img" :aria-label (card-label text)
          :class-name (css :border-solid :border :border-gray-400 :rounded :shadow-sm)}
    (d/div {:class-name (get cards text)})))

(defn hand-img [& strings]
  (d/div {:class-name (css :flex :flex-row :border-solid :border-2 :p-2 :border-yellow-700 :w-fit :bg-green-700 :rounded-3xl :shadow-lg)}
    (map #(d/div {:class-name (css :p-1 {:width "70px"})} (card-img %)) strings)))
