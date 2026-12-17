(ns app.styles.forms
  (:require [shadow.css :refer [css]]))

(def panel
  (css :h-fit :w-full :p-2 :rounded-lg :bg-gray :text-white
       [:narrow :grid :gap-2 :p-3 :min-w-0 {:align-content "start"}]))

(def field (css :grid :gap-2 :min-w-0 {:align-content "start"}))

(def button
  (css :bg-slate :text-white :text-shadow-sm :font-bold :text-sm :px-2 :py-1 :rounded-md :shadow-md
       [:hover :bg-sky-400 :cursor-pointer]
       [:narrow :text-base {:min-height "2.75rem" :padding "0.4rem 0.85rem"}]))

(def input
  (css :min-w-0 :text-black {:width "98%" :box-shadow "inset 0 0 3px black"}
       ["&[type=number]" :text-center]
       [:narrow :w-full :rounded :bg-white :text-base
        {:padding "0.35rem 0.5rem" :box-shadow "inset 0 0 3px #555"}]))

(def submit
  (css :mt-2 :py-1 :px-2 :rounded-md :bg-charcoal :text-white :text-sm :font-bold
       [:hover :bg-slate :cursor-pointer]
       [:narrow :mt-0 :justify-self-start :cursor-pointer
        {:min-height "2.5rem" :padding "0.35rem 0.875rem"}]))
