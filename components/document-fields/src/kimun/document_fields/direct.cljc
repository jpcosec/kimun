(ns kimun.document-fields.direct
  "A document under a model given directly: the model descriptor (a `.edn` file or a declared
   projection), the payload file and the strict extraction."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clj-yaml.core :as yaml]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.walk :as walk]
            [kimun.kernel.interface.err :as err]
            [kimun.document-fields.core :as models]
            [kimun.project-session.interface :as project-session]))

(defn existing-file
  "Resolves existing regular `what` file `path` relative to `cwd`."
  [path cwd what]
  (let [p (fs/absolutize (fs/path (or cwd ".") path))]
    (when-not (fs/regular-file? p)
      (err/raise :docs/no-file (str "no such " what " file: " p) {:path (str p)}))
    (str p)))

(defn read-payload
  "Parses JSON/YAML payload map from `path`."
  [path cwd]
  (let [p (existing-file path cwd "data")
        text (slurp p)
        v (try
            (if (str/ends-with? p ".json")
              (json/parse-string text)
              (yaml/parse-string text :keywords false))
            (catch Exception e
              (err/raise :validate/bad-data (str "cannot read payload " p ": " (ex-message e)) {:path p})))]
    (when-not (map? v)
      (err/raise :validate/bad-data (str "payload " p " must be a mapping of field -> value") {:path p}))
    (walk/postwalk #(cond (map? %) (into {} %) (seq? %) (vec %) :else %) v)))

(defn- section-hint
  "The hint for `field`, read as `value`, when its description says it is read from a section.
   An empty value is a section that is there with no body; with no value at all the extraction,
   which matches the template's nodes in order, found no place for it: the body has to be
   preceded by the template's prompt line. Nil for the other placements."
  [field value]
  (let [desc (str (:description field))]
    (when (str/includes? desc "(section)")
      (str "«" desc "»: "
           (if (= "" value)
             "the section is there and its body is empty"
             "the section body needs the template's prompt line in front of it")))))

(defn extract-strict
  "Extracts `text` under `d` and raises `:validate/missing` if any `rev` field is nil or blank.
   When `d` is `:model/linked?` (`resolve-model`: its projection reads this document) the
   projection rules instead, as for every other face that reads or writes it: only a field its
   shape requires can be missing, and only with no value at all (an empty one is a value).
   The raw extraction runs first, so the failure can name where the field lives: a section field
   needs the template's prompt line before its body, and that is invisible in a bare field name
   (2026-12-13: two desk tasks lost their prompts and the projection said only `done_when`)."
  [d text]
  (let [raw (models/extract-raw (:template d) text)
        empty (if (:model/linked? d)
                (vec (for [{:keys [name required]} (:fields d)
                           :when (and required (nil? (get raw name)))]
                       name))
                (vec (filter #(contains? #{nil ""} (get raw %)) (models/rev-fields d))))
        by-name (into {} (map (juxt :name identity) (:fields d)))
        hints (into {} (keep (fn [k] (when-let [h (section-hint (get by-name k) (get raw k))] [k h])) empty))]
    (when (seq empty)
      (err/raise :validate/missing
                 (str "the document has no value for required field(s): " (str/join ", " empty)
                      (when (seq hints) (str ". " (str/join "; " (map (fn [[k h]] (str k " — " h)) hints)))))
                 (cond-> {:model (:model/name d) :fields empty}
                   (seq hints) (assoc :sections hints))))
    (models/extract d text)))

(defn resolve-model
  "The descriptor of model `m`: read and validated when `m` ends in `.edn`, else compiled from
   the declared `(def-projection ...)` of that name (`:cli/unknown-model` when missing). Given
   the document `input` it will read, the descriptor of a projection is `:model/linked?` when
   that projection is the one that reads that file of the project."
  ([sdk cwd m] (resolve-model sdk cwd m nil))
  ([sdk cwd m input]
   (if (str/ends-with? m ".edn")
     (let [p (existing-file m cwd "model")]
       (models/validate-descriptor! (edn/read-string (slurp p))))
     (let [root (project-session/project-root (or cwd "."))]
       (project-session/with-project-session
        (str root)
        {:memory true :read-only true :no-reading true :sdk sdk}
        (fn [{:keys [session]}]
          (let [db (models/session-db session)
                proj (get-in db [:projections m])
                _ (when-not proj
                    (err/raise :cli/unknown-model
                               (str "unknown projection model `" m "`")
                               {:model m}))
                rel (when input
                      (str (fs/relativize (fs/canonicalize root)
                                          (fs/canonicalize (fs/path (or cwd ".") input)))))]
            (cond-> (models/descriptor db proj)
              (and rel (= (:name proj) (:name (models/linked-projection db root rel))))
              (assoc :model/linked? true)))))))))
