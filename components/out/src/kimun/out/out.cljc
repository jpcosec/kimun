(ns kimun.out.out
  "Writes a result envelope of the `kimun` CLI (`kimun.envelope.interface` builds it):
   `emit` renders one envelope value as json, edn, text, md, yaml or ast (the `:markdown`
   projection of the data when the command provides one, else the text form). Rendering
   never performs I/O; printing is the caller's job."
  (:require [cheshire.core :as json]
            [clj-yaml.core :as yaml]
            [clojure.string :as str]
            [kimun.envelope.interface :as env]))

(defn- value-str [v]
  (cond (string? v) v
        (keyword? v) (env/type-name v)
        (nil? v) "nil"
        :else (pr-str v)))

(defn- kv-line [indent k v]
  (let [v' (value-str v)]
    (if (and (string? v) (str/includes? v "\n"))
      (str indent (value-str k) ":\n" v')
      (str indent (value-str k) ": " v'))))

(defn- sorted-entries [m]
  (sort-by (comp str key) m))

(defn- text-success [{:keys [command data revision]}]
  (let [body (cond (= "help" command) [(:usage data)]
                   (and (map? data) (string? (:report data))) [(:report data)]
                   (map? data) (map (fn [[k v]] (kv-line "" k v)) (sorted-entries data))
                   (sequential? data) (map value-str data)
                   (nil? data) []
                   :else [(value-str data)])
        rev (when (and revision (not (string? data))) [(str "revision: " revision)])]
    (str/join "\n" (concat body rev))))

(defn- text-failure [{:keys [error]}]
  (let [{:keys [type message data]} error]
    (str/join "\n" (cons (str "✗ " type ": " message)
                         (if (and (map? data) (string? (:report data)))
                           ["" (:report data)]
                           (map (fn [[k v]] (kv-line "  " k v)) (sorted-entries data)))))))

(defn emit
  "Renders `envelope` as a string in format `fmt`: \"json\" (pretty, via
   cheshire), \"edn\" (`pr-str`, reads back with clojure.edn) or \"text\"
   (human: the `:report` of :data when it is a map that brings one, the text a command
   wrote to be read, alone; else `key: value` lines of :data when it is a map, one line per item when
   it is sequential, the string itself when :data is a string — a document,
   printed raw so it can be piped — then `revision: …` when present and the
   data is not a string; failures render as
   `✗ <type>: <message>` followed by the `:report` of the data when it brings one, else
   by indented `key: value` lines of the data)."
  [envelope fmt]
  (case fmt
    "json" (json/generate-string envelope {:pretty true})
    "edn" (pr-str envelope)
    "text" (if (:ok envelope) (text-success envelope) (text-failure envelope))
    "ast" (pr-str (or (get-in envelope [:data :ast]) envelope))
    "yaml" (yaml/generate-string (json/parse-string (json/generate-string envelope))
                                 :dumper-options {:flow-style :block})
    "md" (cond (not (:ok envelope)) (text-failure envelope)
               (string? (get-in envelope [:data :markdown])) (get-in envelope [:data :markdown])
               :else (text-success envelope))
    (json/generate-string envelope {:pretty true})))
