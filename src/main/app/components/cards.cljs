(ns app.components.cards
  (:require [helix.core :refer [defnc]]
            [helix.dom :as d]
            [shadow.css :refer [css]]
            [app.styles.cards :as styles]))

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
  (d/div {:role "img" :aria-label (if text (card-label text) "Face-down card")
          :class-name (css :border :border-gray-400 :rounded :shadow-sm :bg-white :overflow-hidden)}
    (d/div {:class (get styles/cards (or text :back))})))

(defnc HoleCards [{:keys [title cards]}]
  (d/div {:role "group" :aria-label (str title " hole cards")
          :class-name (css :absolute :top-0 :w-full :flex :justify-center :pointer-events-none)}
    (for [i [0 1]]
      (d/div {:key i :class-name (css :flex-none {:width "65%"} [:last {:margin-left "-16%"}])}
        (card-img (get cards i))))))

(defn hand-img [& strings]
  (d/div {:class-name (css :flex :flex-row :border-2 :p-2 :border-yellow-700 :w-fit :bg-green-700 :rounded-3xl :shadow-lg)}
    (map #(d/div {:class-name (css :p-1 {:width "70px"})} (card-img %)) strings)))
