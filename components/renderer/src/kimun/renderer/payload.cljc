(ns kimun.renderer.payload
  "A model payload as data: the `field -> value` map a document is rendered from
   (`--data` of `render`/`validate`). Pure: it parses text, it reads no store and writes nothing.

   A payload is a YAML mapping. `parse` answers a map, or nil when the text is blank or is not a
   mapping at all — the caller decides what that means; nothing here raises."
  (:require [clj-yaml.core :as yaml]
            [clojure.java.io :as io]
            [clojure.string :as str]))

(defn- plain
  "`v` as plain data: clj-yaml's ordered maps and seqs become maps and vectors."
  [v]
  (cond
    (map? v) (into {} (map (fn [[k x]] [k (plain x)])) v)
    (or (seq? v) (vector? v)) (mapv plain v)
    :else v))

(defn parse
  "The payload `text` as a map, or nil when it is blank or not a YAML mapping."
  [text]
  (when-not (str/blank? (str text))
    (let [v (try (yaml/parse-string (str text) :keywords false) (catch Exception _ nil))]
      (when (map? v) (plain v)))))

(defn read-file
  "The payload of `path` (`parse` of its text), or nil when it has none."
  [path]
  (parse (slurp (io/file (str path)))))
