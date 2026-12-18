(ns app.styles.forms
  (:require [shadow.css :refer [css]]))

(def panel
  (css :h-fit :w-full :p-2 :rounded-lg :bg-gray :text-white
       [:narrow :grid :gap-2 :p-3 :min-w-0 :content-start]))

(def field (css :grid :gap-2 :min-w-0 :content-start))

(def badge
  (css :block :w-fit :p-1 :rounded-md :text-xs :my-1 :shadow-sm
       [:narrow :m-0 :rounded :font-semibold :shadow-none
        {:padding "0.15rem 0.4rem" :font-size "0.8rem"}]))

(def button
  (css :bg-slate :text-white :font-bold :text-sm :px-2 :py-1 :rounded-md :shadow-md
       [:hover :bg-sky-400 :cursor-pointer]
       [:narrow :text-base :min-h-11 {:padding "0.4rem 0.85rem"}]))

(def input
  (css :min-w-0 :text-black {:width "98%" :box-shadow "inset 0 0 3px black"}
       [:narrow :w-full :rounded :bg-white :text-base
        {:padding "0.35rem 0.5rem" :box-shadow "inset 0 0 3px #555"}]))

(def number-input [input (css :text-center)])

(def submit
  (css :mt-2 :py-1 :px-2 :rounded-md :bg-charcoal :text-white :text-sm :font-bold
       [:hover :bg-slate :cursor-pointer]
       [:narrow :mt-0 :justify-self-start :cursor-pointer :min-h-10
        {:padding "0.35rem 0.875rem"}]))
