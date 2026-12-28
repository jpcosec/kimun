(ns kimun.command.commands.direct
  "Direct-mode commands `extract`, `render`, and `validate`: accept `MODEL`
   as a path ending in `.edn` (loaded directly) or the name of a declared
   `(def-projection ...)` in the project session (`:cli/unknown-model` if absent)."
  (:require [babashka.fs :as fs]
            [kimun.document-fields.interface :as ops-models]
            [cheshire.core :as json]
            [clj-yaml.core :as yaml]
            [clojure.string :as str]
            [kimun.command.args :as cli-args]
            [kimun.envelope.interface :as env]
            [kimun.kernel.interface.err :as err]))

(def spec
  "Options of the direct commands (merged by `kimun.command.core`)."
  {:model  {:alias :m :ref "MODEL" :desc "Path to MODEL.edn or declared def-projection name"}
   :input  {:alias :i :ref "FILE"  :desc "Markdown file to extract or validate"}
   :data   {:alias :d :ref "FILE"  :desc "Payload file (.json, .yaml, .yml) to render or validate"}
   :output {:alias :o :ref "FILE"  :desc "extract, render, graph export: write the result to FILE (`-` = envelope only); any other command refuses it"}
   :mode   {:ref "MODE" :desc "validate: render-validity (default) | strict-roundtrip"}})

(defn resolve-model
  "Resolves `MODEL` (`--model` or the positional): a path ending in `.edn` or a declared
   `(def-projection ...)` name, `:model/linked?` when it reads the `--input` document."
  [model-arg opts {:keys [cwd]}]
  (let [m (or (:model opts) model-arg)]
    (when-not (and (string? m) (not (str/blank? m)))
      (err/raise :cli/usage "missing MODEL (path to .edn or declared projection name)" {}))
    (ops-models/resolve-model (:sdk opts) cwd m (:input opts))))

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
        payload (ops-models/extract-strict d (slurp (ops-models/existing-file input cwd "input")))
        o (:output opts)
        written (write-out opts cwd (if (and o (re-find #"\.ya?ml$" o))
                                      (yaml/generate-string payload :dumper-options {:flow-style :block})
                                      (json/generate-string payload {:pretty true})))]
    (env/ok "extract" {:data (cond-> {:model (:model/name d) :payload payload}
                               written (assoc :output written))})))

(defn render-cmd
  "`render [MODEL] --data payload.json|yaml [-o FILE]`: compiles payload to Markdown."
  [sub opts {:keys [cwd] :as ctx}]
  (let [d (resolve-model sub opts ctx)
        data (or (:data opts) (err/raise :cli/usage "`render` needs --data FILE" {:command "render"}))
        md (ops-models/render d (ops-models/read-payload data cwd))
        written (write-out opts cwd (str md "\n"))]
    (env/ok "render" {:data (if written {:model (:model/name d) :output written} md)})))

(defn validate-cmd
  "`validate [MODEL] (--input doc.md | --data FILE) [--mode M]`: validates round-trip conformance."
  [sub opts {:keys [cwd] :as ctx}]
  (let [d (resolve-model sub opts ctx)
        mode (case (:mode opts)
               (nil "render-validity") :render-validity
               "strict-roundtrip" :strict-roundtrip
               (err/raise :cli/usage "--mode must be render-validity or strict-roundtrip" {:mode (:mode opts)}))
        _ (when (:input opts) (ops-models/extract-strict d (slurp (ops-models/existing-file (:input opts) cwd "input"))))
        input (cond
                (:input opts) {:markdown (slurp (ops-models/existing-file (:input opts) cwd "input"))}
                (:data opts) {:data (ops-models/read-payload (:data opts) cwd)}
                :else (err/raise :cli/usage "`validate` needs --input FILE or --data FILE" {:command "validate"}))
        r (ops-models/validate d input mode)]
    (if (:ok r)
      (env/ok "validate" {:data {:ok true :model (:model/name d) :mode mode :errors []}})
      (env/failure :validate/invalid
                   (str "document does not round-trip under " (:model/name d))
                   {:model (:model/name d) :mode mode :errors (:errors r)}
                   3))))

(defn dispatcher
  "Group dispatcher for `extract`, `render`, and `validate`. The group takes the model as its
   first positional argument and nothing else: an extra one is a mistake, not something to
   ignore (`extract TaskDoc --input doc.md extra` used to answer ok, 2026-12-13)."
  [command]
  (let [f ({"extract" extract-cmd "render" render-cmd "validate" validate-cmd} command)]
    (fn [sub args opts ctx]
      ;; The model arrives as `sub` (`kimun extract TaskDoc …`); any positional after it is extra.
      (when (seq args)
        (cli-args/usage! command sub
                         (str "`" command "` takes at most one MODEL, got "
                              (pr-str (vec (cons sub args))))
                         {:args (vec (cons sub args))}))
      (f sub opts ctx))))
