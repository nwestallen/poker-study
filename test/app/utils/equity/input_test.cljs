(ns app.utils.equity.input-test
  (:require [cljs.test :refer-macros [deftest is]]
            [app.utils.equity.input :as input]))

(deftest weighted-range-input
  (is (= {:QQ 100 :KK 100 :AA 100 :AKs 25 :QJs 50 :QTs 50 ["Ah" "Qh"] 75}
         (input/parse-range "qq+ AKs:0.25, qjs-qts:.5 QhAh 0.75")))
  (let [weights (input/parse-range "AA+ AKs+")]
    (is (= {:AA 100 :AKs 100} weights (input/parse-range (input/range-text weights))))))

(deftest invalid-or-overlapping-ranges
  (doseq [text ["" "AA, bad" "AK" "AA:1.2" "JJ:0.5x" "88-QQ" "QJs-JTs" "A5s-A2o"
                "AhAh" "AA, KK+" "AhKh AKs" "AKs KhAh" "AsKd KdAs"]]
    (is (nil? (input/parse-range text)) text)))

(deftest chart-range-round-trip
  (let [weights {:AA 100 :KK 100 :AJs 50 :ATs 50 :KQo 50 ["Ah" "Kd"] 29}
        text (input/range-text weights)]
    (is (= "KK+, AJs-ATs:0.5, KQo:0.5, AhKd:0.29" text))
    (is (= weights (input/parse-range text)))))

(deftest current-seats-only
  (let [fields {:BTN "AhKh" :SB "ah kd" :BB "TT+, ATs" :board "2c3d4s"}]
    (is (= {:board ["2c" "3d" "4s"] :error nil
            :hands {:SB ["Ah" "Kd"] :BB {:TT 100 :JJ 100 :QQ 100 :KK 100 :AA 100 :ATs 100}}}
           (input/parse [:SB :BB] fields)))
    (is (:error (input/parse [:BTN :SB :BB] fields))))
  (is (= {:board [] :hands {:SB :random :BB :random} :error nil}
         (input/parse [:SB :BB] {}))))

(deftest invalid-spot
  (doseq [fields [{:board "Ks7s"} {:board "Ks7s2h" :BB "KsAd"} {:SB "Ac"} {:SB "AA, nope"}]]
    (is (:error (input/parse [:SB :BB] fields)) (pr-str fields))))

(deftest painting-changes-only-the-selected-classes
  (is (= {:AA 25 :AKs 50}
         (input/paint {:AA 25 ["Ah" "Kh"] 10 :KK 50} [:KK :AKs] 50)))
  (let [weights (input/paint (input/parse-range "AhKh, QQ") [:QQ] 100)]
    (is (= {["Ah" "Kh"] 100}
           (get-in (input/parse [:SB :BB] {:SB (input/range-text weights)}) [:hands :SB])))))
