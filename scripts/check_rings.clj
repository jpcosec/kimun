#!/usr/bin/env bb
;; Enforces docs/v2/03-estandares-de-codigo.md §1 (the module rules of
;; docs/v2/drafts/diseno-kernel-en-modulos.md §3, no global mutable def in the
;; kernel but ports) and §3 (docstrings) over <root>/**/*.cljc for every
;; root given on the command line (default: src). Exit 1 on any violation.
(ns check-rings
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.tools.reader :as r]
            [clojure.tools.reader.reader-types :as rt]))

(def kernel-modules
  "kernel module → kimun prefixes it may require besides itself (docs/v2/drafts/diseno-kernel-en-modulos.md §3).
   `base` is allowed to every kernel module, ports included."
  {"base"       #{}
   "ports"      #{}
   "graph"      #{"ports"}
   "query"      #{"graph"}
   "trees"      #{"graph" "ports"}
   "anchoring"  #{"trees" "graph" "ports"}
   "projection" #{"trees" "graph" "anchoring" "ports"}
   "support"    #{"graph" "query" "anchoring"}
   "action"     #{"ports" "graph" "query" "support" "anchoring"}})

(def external-libs
  "module prefix → external library prefixes its namespaces may require: the ones the
   ring each namespace came from allowed, no wider than the code needs today."
  {"kimun.kernel.base."       #{"clojure."}
   "kimun.kernel.ports."      #{"clojure." "babashka."}
   "kimun.kernel.graph."      #{"clojure."}
   "kimun.kernel.query."      #{"clojure."}
   "kimun.kernel.trees."      #{}
   "kimun.kernel.anchoring."  #{"clojure."}
   "kimun.kernel.projection." #{"clojure." "babashka."}
   "kimun.kernel.support."    #{"clojure."}
   "kimun.kernel.action."     #{"clojure."}
   "kimun.lib.declare."       #{"clojure." "babashka." "clj-yaml." "sci."}
   "kimun.lib.session."       #{"clojure." "babashka." "sci."}
   "kimun.lib.models."        #{"clojure." "clj-yaml."}
   "kimun.lib.links."         #{"clojure."}
   "kimun.lib.analysis."      #{"clojure." "cheshire."}
   "kimun.lib.notation."      #{"clojure." "cheshire." "clj-yaml."}
   "kimun.lib.typing."        #{"clojure."}
   "kimun.lib.views."         #{"clojure."}
   "kimun.lib.markdown."      #{"clojure."}
   "kimun.lib.clojure."       #{"clojure."}
   "kimun.lib.code."          #{"clojure."}
   "kimun.lib.yaml."          #{"clojure."}
   "kimun.lib.languages."     #{}
   "kimun.lib.rdf."           #{"clojure." "babashka." "cheshire."}
   "kimun.lib.pkg."           #{"clojure." "babashka."}
   "kimun.lib.scxml."         #{"clojure."}
   "kimun.ops."               #{"clojure." "babashka."}
   "kimun.face."              #{"clojure." "babashka." "cheshire." "clj-yaml." "org.httpkit." "sci."}})

(def libs
  "lib name → itself; the library prefixes of `kimun.lib.<name>.`."
  #{"declare" "session" "models" "links" "analysis" "notation" "typing" "views"
    "markdown" "clojure" "code" "yaml" "languages" "rdf" "pkg" "scxml"})

(def pending-crossings
  "namespace → kimun namespaces it still requires against a module rule: the debt
   written down so that it can only shrink (an entry no longer used is itself a
   violation). Since 2026-12-09 a face may require only `kimun.ops.*` and
   `kimun.face.*` (the ring-4 contract of drafts/diseno-anillos-templates-y-paquetes.md);
   these are the faces' direct kernel/lib requires of that day."
  {"kimun.face.cli.args"
    #{"kimun.kernel.base.err"}
   "kimun.face.cli.code-mode-worker"
    #{"kimun.kernel.base.err"}
   "kimun.face.cli.commands.declare"
    #{"kimun.kernel.anchoring.declared"
      "kimun.kernel.base.err"
      "kimun.kernel.ports.default"
      "kimun.kernel.ports.git"
      "kimun.kernel.ports.seen"
      "kimun.lib.declare.declare"
      "kimun.lib.declare.generate"
      "kimun.lib.declare.propositions"
      "kimun.lib.declare.reading"
      "kimun.lib.declare.reading-cache"
      "kimun.lib.languages"
      "kimun.lib.pkg.resolver"}
   "kimun.face.cli.commands.direct"
    #{"kimun.kernel.base.err"
      "kimun.lib.models.descriptor"
      "kimun.lib.models.edit"
      "kimun.lib.models.extract"
      "kimun.lib.models.projection"
      "kimun.lib.models.render"
      "kimun.lib.models.validate"
      "kimun.lib.session.session"}
   "kimun.face.cli.commands.doctor"
    #{"kimun.kernel.base.err"}
   "kimun.face.cli.commands.fields"
    #{"kimun.kernel.base.err"
      "kimun.lib.declare.authoring"
      "kimun.lib.models.extract"
      "kimun.lib.models.projection"
      "kimun.lib.session.session"}
   "kimun.face.cli.commands.include"
    #{"kimun.kernel.base.err"
      "kimun.lib.declare.include"}
   "kimun.face.cli.commands.pkg"
    #{"kimun.lib.pkg.manifest"
      "kimun.lib.pkg.resolver"}
   "kimun.face.cli.commands.serve"
    #{"kimun.kernel.base.err"}
   "kimun.face.cli.commands.sparql"
    #{"kimun.kernel.base.err"
      "kimun.lib.rdf.sparql"
      "kimun.lib.session.session"}
   "kimun.face.cli.commands.stores"
    #{"kimun.kernel.base.err"
      "kimun.kernel.ports.git"
      "kimun.kernel.ports.seen"
      "kimun.lib.session.session"}
   "kimun.face.cli.commands.vocab"
    #{"kimun.kernel.base.err"
      "kimun.kernel.graph.literal"
      "kimun.lib.rdf.engine"
      "kimun.lib.rdf.process"
      "kimun.lib.rdf.turtle"
      "kimun.lib.rdf.vocab"
      "kimun.lib.session.session"}
   "kimun.face.cli.repl"
    #{"kimun.kernel.graph.db"
      "kimun.lib.session.session"}
   "kimun.face.cli.resident"
    #{"kimun.kernel.base.merkle"
      "kimun.kernel.graph.db"
      "kimun.kernel.ports.default"
      "kimun.lib.declare.declare"
      "kimun.lib.pkg.resolver"
      "kimun.lib.session.engine"
      "kimun.lib.session.session"}
   "kimun.face.code-mode"
    #{"kimun.kernel.base.err"}
   "kimun.face.http.guard"
    #{"kimun.kernel.base.err"}
   "kimun.face.http.routes"
    #{"kimun.lib.declare.authoring"
      "kimun.lib.models.extract"
      "kimun.lib.models.projection"
      "kimun.lib.models.render"}
   "kimun.face.http.views"
    #{"kimun.kernel.base.err"
      "kimun.kernel.ports.core"
      "kimun.kernel.ports.default"
      "kimun.lib.declare.authoring"
      "kimun.lib.markdown.blocks"
      "kimun.lib.models.extract"
      "kimun.lib.models.projection"
      "kimun.lib.session.session"}
   "analysis"
    #{"code"
      "markdown"
      "views"}
   "declare"
    #{"analysis"
      "clojure"
      "code"
      "languages"
      "markdown"
      "pkg"}
   "languages"
    #{"clojure"
      "code"
      "markdown"
      "yaml"}
   "markdown"
    #{"code"}
   "models"
    #{"markdown"}
   "notation"
    #{"views"}
   "pkg"
    #{"declare"
      "rdf"}
   "rdf"
    #{"markdown"
      "session"
      "typing"}
   "session"
    #{"declare"
      "models"
      "pkg"
      "scxml"}
   "typing"
    #{"clojure"
      "declare"
      "languages"
      "markdown"}
   "yaml"
    #{"code"}})

(def lib-deps
  "lib → the other libs it may require. Frozen on 2026-12-09, when declare, pkg,
   rdf, session and typing formed one dependency cycle (declare→pkg→rdf→session→
   declare, rdf→typing→declare): a new lib→lib edge is a violation, and an edge no
   longer used must be deleted here, so the cycle can only shrink. The target is a
   DAG."
  {"analysis"
    #{"code"
      "markdown"
      "views"}
   "declare"
    #{"analysis"
      "clojure"
      "code"
      "languages"
      "markdown"
      "pkg"}
   "languages"
    #{"clojure"
      "code"
      "markdown"
      "yaml"}
   "markdown"
    #{"code"}
   "models"
    #{"markdown"}
   "notation"
    #{"views"}
   "pkg"
    #{"declare"
      "rdf"}
   "rdf"
    #{"markdown"
      "session"
      "typing"}
   "session"
    #{"declare"
      "models"
      "pkg"
      "scxml"}
   "typing"
    #{"clojure"
      "declare"
      "languages"
      "markdown"}
   "yaml"
    #{"code"}})

(def mutable-constructors
  "Heads of a `def` value form that create mutable state; forbidden in the kernel
   but for the ports (docs/v2/03 §1: \"Ningún def global mutable\")."
  '#{atom ref agent volatile!})

(defn- module-of
  "Module key of `ns-name` — `[:kernel \"graph\"]`, `[:lib \"models\"]`,
   `[:ops]`, `[:face]` — or nil when it lives under no module prefix."
  [ns-name]
  (let [[_ top second-seg] (re-find #"^kimun\.([a-z]+)\.([a-z0-9\-]+)(?:\.|$)" ns-name)]
    (case top
      "kernel" (when (contains? kernel-modules second-seg) [:kernel second-seg])
      "lib" (when (contains? libs second-seg) [:lib second-seg])
      "ops" [:ops]
      "face" [:face]
      nil)))

(defn- module-prefix
  "The `external-libs` key of `module`."
  [[kind name]]
  (case kind
    :kernel (str "kimun.kernel." name ".")
    :lib (str "kimun.lib." name ".")
    :ops "kimun.ops."
    :face "kimun.face."))

(defn- kimun-violation?
  "True when `module` may not require the kimun namespace `req`."
  [module req]
  (let [target (module-of req)
        [kind name] module]
    (cond
      (not (str/starts-with? req "kimun.")) false
      (nil? target) true
      (= module target) false
      :else
      (case kind
        :kernel (not (and (= :kernel (first target))
                          (let [t (second target)]
                            (or (= t "base") (contains? (kernel-modules name) t)))))
        :lib (not (or (= :kernel (first target))
                      (and (= :lib (first target))
                           (contains? (get lib-deps name) (second target)))))
        :ops (= :face (first target))
        :face (not (contains? #{:ops :face} (first target)))))))

(defn- external-violation?
  "True when `req` is a non-kimun library `module` may not use."
  [module req]
  (and (not (str/starts-with? req "kimun."))
       (not (some #(str/starts-with? req %) (external-libs (module-prefix module))))))

(defn- read-forms [file]
  (let [rdr (rt/indexing-push-back-reader (slurp (str file)))]
    (loop [forms []]
      (let [f (r/read {:read-cond :allow :features #{:clj} :eof ::eof} rdr)]
        (if (= f ::eof) forms (recur (conj forms f)))))))

(defn- requires-of [ns-form]
  (for [clause (rest ns-form)
        :when (and (seq? clause) (= :require (first clause)))
        spec (rest clause)
        :let [lib (if (vector? spec) (first spec) spec)]
        :when (symbol? lib)]
    (str lib)))

(defn- public-vars-without-doc [forms]
  (for [f forms
        :when (and (seq? f) (symbol? (first f)))
        :let [head (name (first f))
              nm (second f)]
        :when (and (contains? #{"defn" "defmacro" "defprotocol" "def" "defrecord"} head)
                   (symbol? nm)
                   (not (:private (meta nm)))
                   (not (str/starts-with? (name nm) "-")))
        :let [doc? (case head
                     ("defn" "defmacro" "defprotocol") (string? (nth f 2 nil))
                     "def" (and (= 4 (count f)) (string? (nth f 2)))
                     "defrecord" true)]
        :when (not doc?)]
    (str head " " nm)))

(defn- protocol-methods-without-doc [forms]
  (for [f forms
        :when (and (seq? f) (= 'defprotocol (first f)))
        m (drop 2 f)
        :when (and (seq? m) (not (string? (last m))))]
    (str "defprotocol " (second f) " / " (first m))))

(defn- global-mutable-defs [forms]
  (for [f forms
        :when (and (seq? f) (= 'def (first f)) (symbol? (second f)))
        :let [v (last f)]
        :when (and (> (count f) 2) (seq? v) (contains? mutable-constructors (first v)))]
    (str "global mutable def in kernel: (def " (second f) " (" (first v) " …))")))

(defn- requiring-resolves-of
  "Target namespace strings from `(requiring-resolve (quote <sym>))` anywhere
   inside `forms`, so cross-ring dynamic requires are reported too."
  [forms]
  (distinct
   (for [f (tree-seq coll? seq forms)
         :when (and (seq? f)
                    (symbol? (first f))
                    (contains? #{'requiring-resolve 'clojure.core/requiring-resolve} (first f)))
         :let [arg (second f)]
         :when (and (seq? arg) (= 'quote (first arg)) (symbol? (second arg)))
         :let [target (namespace (second arg))]
         :when target]
     target)))

(def incremental-sync-primitives
  "Kernel/lib primitives of the incremental file sync. Outside kernel and lib only
   `sync-owner` calls them (`apply-incremental-files!`): one incremental sync, so
   a face or another ops namespace cannot drift from it (2026-12-09)."
  #{"retract-source-files" "apply-incremental!"})

(def sync-owner
  "The one ops namespace that may call `incremental-sync-primitives`."
  "kimun.ops.plugins")

(defn- sync-primitive-calls
  "Qualified calls to `incremental-sync-primitives` inside `forms`."
  [forms]
  (distinct
   (for [f (tree-seq coll? seq forms)
         :when (and (symbol? f) (namespace f) (contains? incremental-sync-primitives (name f)))]
     (str f))))

(defn check-file [file]
  (let [forms (read-forms file)
        ns-form (first (filter #(and (seq? %) (= 'ns (first %))) forms))
        ns-name (str (second ns-form))
        module (module-of ns-name)
        ns-doc? (string? (nth ns-form 2 nil))
        reqs-from-ns (requires-of ns-form)
        resolves (requiring-resolves-of forms)
        pending (get pending-crossings ns-name #{})
        used (set (concat reqs-from-ns resolves))
        crossings (when module
                    (for [req (sort used)
                          :when (and (kimun-violation? module req) (not (pending req)))]
                      req))
        bad-externals (when module
                        (for [req (sort used) :when (external-violation? module req)] req))
        stale-crossings (sort (remove used pending))
        kernel? (= :kernel (first module))
        ports? (= module [:kernel "ports"])
        cond-in-kernel (when (and kernel? (not ports?) (not= ns-name "kimun.kernel.base.err"))
                         (when (str/includes? (slurp (str file)) "#?") ["reader conditional in kernel"]))
        mutable-in-kernel (when (and kernel? (not ports?)) (global-mutable-defs forms))
        sync-calls (when (and (#{:ops :face} (first module)) (not= ns-name sync-owner))
                     (sync-primitive-calls forms))]
    (concat
     (when-not module [(str ns-name ": namespace outside every module")])
     (map #(str ns-name ": forbidden require " %) crossings)
     (map #(str ns-name ": forbidden library " %) bad-externals)
     (map #(str ns-name ": pending crossing no longer needed, remove it from the lint: " %) stale-crossings)
     (map #(str ns-name ": " %) cond-in-kernel)
     (map #(str ns-name ": " %) mutable-in-kernel)
     (map #(str ns-name ": incremental sync primitive " % " outside " sync-owner "/apply-incremental-files!") sync-calls)
     (when-not ns-doc? [(str ns-name ": ns without docstring")])
     (map #(str ns-name ": missing docstring on " %) (public-vars-without-doc forms))
     (map #(str ns-name ": missing docstring on " %) (protocol-methods-without-doc forms)))))

(def ^:private pkg-ring-capabilities
  "Permitted `:provides` keys per ring (1-4)."
  {1 #{:ontologies :shapes :hooks}
   2 #{:engines :indexes}
   3 #{:projections :languages :models :views :hooks}
   4 #{:faces :commands :migrators}})

(defn- read-pkg-manifest
  "Reads `pkg.edn` at `file` returning `{:path :manifest}` or `{:error msg}`."
  [file]
  (try
    (let [m (edn/read-string (slurp (str file)))]
      (if (map? m)
        {:path (str file) :manifest m}
        {:error (str file ": pkg.edn must be a map")}))
    (catch Exception ex
      {:error (str file ": failed to parse pkg.edn (" (.getMessage ex) ")")})))

(defn check-packages
  "Statically checks `pkg.edn` manifests found under `pkg-roots` for valid rings
   (#{1 2 3 4}), allowed `:provides`, `:quarantine?` rules, and ring monotonicity
   (`requires` only `ring <= :ring`). Returns problem strings."
  [pkg-roots]
  (let [files (->> pkg-roots
                   (filter fs/exists?)
                   (mapcat #(map str (fs/glob % "**/pkg.edn")))
                   distinct
                   sort)
        loaded (mapv read-pkg-manifest files)
        read-errors (keep :error loaded)
        manifests (keep :manifest loaded)
        by-id (into {} (keep (fn [{:keys [manifest]}]
                               (when (symbol? (:id manifest))
                                 [(:id manifest) manifest])))
                    loaded)
        manifest-problems
        (for [{:keys [path manifest]} loaded
              :when manifest
              :let [id (:id manifest)
                    ring (:ring manifest)
                    allowed (get pkg-ring-capabilities ring #{})]
              prob
              (concat
               (when-not (contains? #{1 2 3 4} ring)
                 [(str path " (" id "): invalid :ring " (pr-str ring) " (expected 1-4)")])
               (when (and (true? (:quarantine? manifest)) (not= 4 ring))
                 [(str path " (" id "): :quarantine? true only allowed in Ring 4")])
               (when (and (true? (:quarantine? manifest)) (str/blank? (str (:retire-when manifest))))
                 [(str path " (" id "): :quarantine? true requires :retire-when")])
               (for [[cap items] (:provides manifest)
                     :when (and (seq items) (contains? #{1 2 3 4} ring) (not (contains? allowed cap)))]
                 (str path " (" id "): capability " cap " disallowed in Ring " ring))
               (for [[dep _] (:requires manifest)
                     :let [dep-m (get by-id dep)]
                     :when (and dep-m
                                (contains? #{1 2 3 4} ring)
                                (contains? #{1 2 3 4} (:ring dep-m))
                                (> (:ring dep-m) ring))]
                 (str path " (" id "): ring violation: Ring " ring " cannot require " dep " (Ring " (:ring dep-m) ")")))]
          prob)]
    {:files files
     :problems (concat read-errors manifest-problems)}))

(defn- stale-lib-deps
  "Entries of `lib-deps` that no namespace in `files` uses any more."
  [files]
  (let [used (set (for [f files
                        :let [forms (read-forms f)
                              ns-form (first (filter #(and (seq? %) (= 'ns (first %))) forms))
                              m (module-of (str (second ns-form)))]
                        :when (= :lib (first m))
                        req (concat (requires-of ns-form) (requiring-resolves-of forms))
                        :let [t (module-of req)]
                        :when (and (= :lib (first t)) (not= (second t) (second m)))]
                    [(second m) (second t)]))]
    (when (some #(str/includes? % "/src") (map str (map fs/absolutize files)))
      (for [[from tos] (sort lib-deps) to (sort tos)
            :when (not (used [from to]))]
        (str "lib-deps " from " -> " to " is no longer used, remove it from the lint")))))

(defn -main [& roots]
  (let [cljc-roots (if (seq roots) roots ["src"])
        pkg-roots (if (seq roots)
                    roots
                    ["resources/kimun/vocab/packages" "kimun/packages"])
        files (sort (mapcat (fn [root] (map str (fs/glob root "**/*.cljc"))) cljc-roots))
        cljc-problems (concat (mapcat check-file files) (stale-lib-deps files))
        {pkg-files :files pkg-problems :problems} (check-packages pkg-roots)]
    (if (or (seq cljc-problems) (seq pkg-problems))
      (do (doseq [p cljc-problems] (println "RING/DOC:" p))
          (doseq [p pkg-problems] (println "RING/PKG:" p))
          (println (+ (count cljc-problems) (count pkg-problems))
                   "violation(s) in" (count files) "files and" (count pkg-files) "packages")
          (System/exit 1))
      (println "rings and docstrings ok:" (count files) "files," (count pkg-files) "packages"))))

(when (= *file* (System/getProperty "babashka.file")) (apply -main *command-line-args*))
