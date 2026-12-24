(ns app.styles.cards
  (:require [shadow.css :refer [css]]))

(def ^:private dimensions
  (css :w-full {:aspect-ratio "5 / 7"}))

(def ^:private back
  (css {:background "url(\"../blackback.svg\") center / cover no-repeat"}))

(def ^:private sprite
  (css {:background-image "url(\"../PokerSpriteSheet-4.png\")"
        :background-size "1300% 500%"}))

(def ^:private ranks
  {"A" (css {:background-position-x "0%"})
   "K" (css {:background-position-x "8.33%"})
   "Q" (css {:background-position-x "16.67%"})
   "J" (css {:background-position-x "25%"})
   "T" (css {:background-position-x "33.33%"})
   "9" (css {:background-position-x "41.67%"})
   "8" (css {:background-position-x "50%"})
   "7" (css {:background-position-x "58.33%"})
   "6" (css {:background-position-x "66.67%"})
   "5" (css {:background-position-x "75%"})
   "4" (css {:background-position-x "83.33%"})
   "3" (css {:background-position-x "91.67%"})
   "2" (css {:background-position-x "100%"})})

(def ^:private suits
  {"s" (css {:background-position-y "0%"})
   "h" (css {:background-position-y "25%"})
   "c" (css {:background-position-y "50%"})
   "d" (css {:background-position-y "75%"})})

(def cards
  (into {:back [dimensions back]}
        (for [[rank column] ranks
              [suit row] suits]
          [(str rank suit) [dimensions sprite column row]])))
