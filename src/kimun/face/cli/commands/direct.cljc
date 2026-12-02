(ns kimun.face.cli.commands.direct
  "Direct-mode commands `extract`, `render`, and `validate`: accept `MODEL`
   as a path ending in `.edn` (loaded directly) or the name of a declared
   `(def-projection ...)` in the project session (`:cli/unknown-model` if absent)."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clj-yaml.core :as yaml]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.walk :as walk]
            [kimun.face.cli.out :as out]
            [kimun.kernel.base.err :as err]
            [kimun.lib.models.descriptor :as descriptor]
            [kimun.lib.models.edit :as edit]
            [kimun.lib.models.extract :as extract]
            [kimun.lib.models.projection :as projection]
            [kimun.lib.models.render :as render]
            [kimun.lib.models.validate :as validate]
            [kimun.lib.session.session :as session]
            [kimun.ops.plugins :as plugins]))

(def spec
  "Options of the direct commands (merged by `kimun.face.cli.main`)."
  {:model  {:alias :m :ref "MODEL" :desc "Path to MODEL.edn or declared def-projection name"}
   :input  {:alias :i :ref "FILE"  :desc "Markdown file to extract or validate"}
   :data   {:alias :d :ref "FILE"  :desc "Payload file (.json, .yaml, .yml) to render or validate"}
   :output {:alias :o :ref "FILE"  :desc "Write the result to FILE (`-` = envelope only)"}
   :mode   {:ref "MODE" :desc "validate: render-validity (default) | strict-roundtrip"}})

(defn- file!
  "Resolves existing regular `what` file `path` relative to `cwd`."
  [path cwd what]
  (let [p (fs/absolutize (fs/path (or cwd ".") path))]
    (when-not (fs/regular-file? p)
      (err/raise :docs/no-file (str "no such " what " file: " p) {:path (str p)}))
    (str p)))

(defn- read-data
  "Parses JSON/YAML payload map from `path`."
  [path cwd]
  (let [p (file! path cwd "data")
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

(defn- extract-strict
  "Extracts `text` under `d` and raises `:validate/missing` if any `rev` field is nil or blank."
  [d text]
  (let [payload (extract/extract d text)
        empty (vec (filter #(contains? #{nil ""} (get payload %)) (edit/rev-fields d)))]
    (when (seq empty)
      (err/raise :validate/missing
                 (str "the document has no value for required field(s): " (str/join ", " empty))
                 {:model (:model/name d) :fields empty}))
    payload))

(defn resolve-model
  "Resolves `MODEL`: if ending in `.edn`, reads and validates the model descriptor
   file; otherwise looks up a declared `(def-projection ...)` in the project session
   and compiles its descriptor (`:cli/unknown-model` when missing)."
  [model-arg opts {:keys [cwd]}]
  (let [m (or (:model opts) model-arg)]
    (when-not (and (string? m) (not (str/blank? m)))
      (err/raise :cli/usage "missing MODEL (path to .edn or declared projection name)" {}))
    (if (str/ends-with? m ".edn")
      (let [p (file! m cwd "model")]
        (descriptor/validate! (edn/read-string (slurp p))))
      (let [root (plugins/project-root (or cwd "."))]
        (plugins/with-project-session
         (str root)
         {:memory true :read-only true :no-reading true}
         (fn [{:keys [session]}]
           (let [db (:db (session/snapshot session))
                 proj (get-in db [:projections m])]
             (when-not proj
               (err/raise :cli/unknown-model
                          (str "unknown projection model `" m "`")
                          {:model m}))
             (projection/projection-descriptor db proj))))))))

(defn- write-out
  "Writes rendered `text` to `:output` file unless nil or `\"-\"`."
  [opts cwd text]
  (let [o (:output opts)]
    (when (and o (not= "-" o))
      (let [p (str (fs/absolutize (fs/path (or cwd ".") o)))]
        (spit p text)
        p))))

(defn extract-cmd
  "`extract [MODEL] --input doc.md [-o FILE]`: extracts structured fields into `{:model :payload}`."
  [sub opts {:keys [cwd] :as ctx}]
  (let [d (resolve-model sub opts ctx)
        input (or (:input opts) (err/raise :cli/usage "`extract` needs --input FILE" {:command "extract"}))
        payload (extract-strict d (slurp (file! input cwd "input")))
        o (:output opts)
        written (write-out opts cwd (if (and o (re-find #"\.ya?ml$" o))
                                      (yaml/generate-string payload :dumper-options {:flow-style :block})
                                      (json/generate-string payload {:pretty true})))]
    (out/ok "extract" {:data (cond-> {:model (:model/name d) :payload payload}
                               written (assoc :output written))})))

(defn render-cmd
  "`render [MODEL] --data payload.json|yaml [-o FILE]`: compiles payload to Markdown."
  [sub opts {:keys [cwd] :as ctx}]
  (let [d (resolve-model sub opts ctx)
        data (or (:data opts) (err/raise :cli/usage "`render` needs --data FILE" {:command "render"}))
        md (render/render d (read-data data cwd))
        written (write-out opts cwd (str md "\n"))]
    (out/ok "render" {:data (if written {:model (:model/name d) :output written} md)})))

(defn validate-cmd
  "`validate [MODEL] (--input doc.md | --data FILE) [--mode M]`: validates round-trip conformance."
  [sub opts {:keys [cwd] :as ctx}]
  (let [d (resolve-model sub opts ctx)
        mode (case (:mode opts)
               (nil "render-validity") :render-validity
               "strict-roundtrip" :strict-roundtrip
               (err/raise :cli/usage "--mode must be render-validity or strict-roundtrip" {:mode (:mode opts)}))
        _ (when (:input opts) (extract-strict d (slurp (file! (:input opts) cwd "input"))))
        input (cond
                (:input opts) {:markdown (slurp (file! (:input opts) cwd "input"))}
                (:data opts) {:data (read-data (:data opts) cwd)}
                :else (err/raise :cli/usage "`validate` needs --input FILE or --data FILE" {:command "validate"}))
        r (validate/validate d input mode)]
    (if (:ok r)
      (out/ok "validate" {:data {:ok true :model (:model/name d) :mode mode :errors []}})
      (out/failure :validate/invalid
                   (str "document does not round-trip under " (:model/name d))
                   {:model (:model/name d) :mode mode :errors (:errors r)}
                   3))))

(defn dispatcher
  "Group dispatcher for `extract`, `render`, and `validate`."
  [command]
  (let [f ({"extract" extract-cmd "render" render-cmd "validate" validate-cmd} command)]
    (fn [sub _args opts ctx] (f sub opts ctx))))
