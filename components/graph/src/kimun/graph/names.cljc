(ns kimun.graph.names
  "The look-alikes an unknown name of a question is answered with."
  (:require [clojure.string :as str]))

(def ^:private suggestions
  "How many look-alikes an unknown name is answered with."
  5)

(defn- distance
  "Edit distance between strings `a` and `b`."
  [a b]
  (peek (reduce (fn [row [i ca]]
                  (reduce (fn [out [j cb]]
                            (conj out (min (inc (peek out))
                                           (inc (nth row (inc j)))
                                           (+ (nth row j) (if (= ca cb) 0 1)))))
                          [(inc i)]
                          (map-indexed vector b)))
                (vec (range (inc (count b))))
                (map-indexed vector a))))

(defn similar
  "Up to five of `names` that hold `wanted`, or are a few edits from it."
  [wanted names]
  (let [w (str/lower-case wanted)
        near (max 2 (quot (count w) 4))]
    (->> names
         (into #{})
         (keep (fn [n]
                 (let [l (str/lower-case n)]
                   (cond
                     (str/includes? l w) [0 (count l) n]
                     (< near (abs (- (count l) (count w)))) nil
                     :else (let [d (distance w l)]
                             (when (<= d near) [1 d n]))))))
         sort
         (take suggestions)
         (mapv peek))))

(defn and-similar
  "`message`, followed by the look-alikes when there are any."
  [message similar]
  (if (seq similar) (str message "; similar: " (str/join ", " similar)) message))
