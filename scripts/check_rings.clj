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
   "action"     #{"ports" "graph" "query" "support" "anchoring"}
   "specir-core" #{"graph"}})

(def external-libs
  "module prefix → external library prefixes its namespaces may require: the ones the
   ring each namespace came from allowed, no wider than the code needs today."
  {"kimun.kernel.base."       #{"clojure."}
   "kimun.base."       #{"clojure."}
   "kimun.kernel.ports."      #{"clojure." "babashka."}
   "kimun.ports."      #{"clojure." "babashka."}
   "kimun.kernel.graph."      #{"clojure."}
   "kimun.graph."      #{"clojure."}
   "kimun.kernel.query."      #{"clojure."}
   "kimun.query."      #{"clojure."}
   "kimun.kernel.trees."      #{}
   "kimun.trees."      #{}
   "kimun.kernel.anchoring."  #{"clojure."}
   "kimun.anchoring."  #{"clojure."}
   "kimun.kernel.projection." #{"clojure." "babashka."}
   "kimun.projection." #{"clojure." "babashka."}
   "kimun.kernel.support."    #{"clojure."}
   "kimun.support."    #{"clojure."}
   "kimun.kernel.action."     #{"clojure."}
   "kimun.action."     #{"clojure."}
   "kimun.specir-core." #{"clojure."}
   "kimun.lib.declare."       #{"clojure." "babashka." "clj-yaml." "sci."}
   "kimun.declare."       #{"clojure." "babashka." "clj-yaml." "sci."}
   "kimun.lib.session."       #{"clojure." "babashka." "sci."}
   "kimun.session."       #{"clojure." "babashka." "sci."}
   "kimun.lib.models."        #{"clojure." "clj-yaml."}
   "kimun.models."        #{"clojure." "clj-yaml."}
   "kimun.lib.links."         #{"clojure."}
   "kimun.links."         #{"clojure."}
   "kimun.lib.analysis."      #{"clojure." "cheshire."}
   "kimun.analysis."      #{"clojure." "cheshire."}
   "kimun.lib.notation."      #{"clojure." "cheshire." "clj-yaml."}
   "kimun.notation."      #{"clojure." "cheshire." "clj-yaml."}
   "kimun.lib.typing."        #{"clojure."}
   "kimun.typing."        #{"clojure."}
   "kimun.lib.views."         #{"clojure."}
   "kimun.views."         #{"clojure."}
   "kimun.lib.markdown."      #{"clojure."}
   "kimun.markdown."      #{"clojure."}
   "kimun.clojure."           #{"clojure."}
   "kimun.lib.code."          #{"clojure."}
   "kimun.code."          #{"clojure."}
   "kimun.yaml."              #{"clojure."}
   "kimun.test-util."         #{"clojure." "babashka."}
   "kimun.lib.languages."     #{"clojure." "clj-yaml."}
   "kimun.languages."     #{"clojure." "clj-yaml."}
   "kimun.lib.rdf."           #{"clojure." "babashka." "cheshire."}
   "kimun.rdf."           #{"clojure." "babashka." "cheshire."}
   "kimun.lib.pkg."           #{"clojure." "babashka."}
   "kimun.pkg."           #{"clojure." "babashka."}
   "kimun.scxml."             #{"clojure."}
   "kimun.ops."               #{"clojure." "babashka."}
   "kimun.capabilities."      #{"clojure."}
   "kimun.detector."          #{"clojure." "babashka."}
   "kimun.doctor."            #{"clojure." "babashka."}
   "kimun.runtime."           #{"clojure." "babashka."}
   "kimun.workspace-io."      #{"clojure." "babashka." "cheshire." "rewrite-clj."}
   "kimun.face."              #{"clojure." "babashka." "cheshire." "clj-yaml." "org.httpkit." "sci."}
   "kimun.cli."               #{"clojure." "babashka." "cheshire." "clj-yaml." "org.httpkit." "sci."}
   "kimun.http."              #{"clojure." "babashka." "cheshire." "clj-yaml." "org.httpkit." "sci."}
   "kimun.mcp."               #{"clojure." "babashka." "cheshire." "clj-yaml." "org.httpkit." "sci."}
   "kimun.errors."            #{"clojure."}
   "kimun.out."               #{"clojure." "cheshire." "clj-yaml."}
   "kimun.pdf."               #{"clojure." "babashka." "cheshire."}
   "kimun.code-mode."         #{"clojure." "cheshire." "sci."}})

(def libs
  "lib name → itself; the library prefixes of `kimun.lib.<name>.`."
  #{"declare" "session" "models" "links" "analysis" "notation" "typing" "views"
    "markdown" "clojure" "code" "yaml" "languages" "rdf" "pkg" "scxml" "pdf" "test-util"})

(def pending-crossings
  "namespace → kimun namespaces it still requires against a module rule: the debt
   written down so that it can only shrink (an entry no longer used is itself a
   violation). Since 2026-12-09 a face may require only `kimun.ops.*` and
   `kimun.face.*` (the ring-4 contract of drafts/diseno-anillos-templates-y-paquetes.md);
   they were the faces' direct kernel/lib requires of that day (70), all paid by
   2026-12-09. Empty: a new crossing is a violation, never a new entry."
  {})

(def face-kernel-allowed
  "Kernel namespaces a face may require besides `kimun.ops.*`: the error
   vocabulary every layer raises and reads (`err/raise`, `err/err?`)."
  #{"kimun.kernel.base.err" "kimun.base.interface.err"})

(def lib-deps
  "lib → the other libs it may require. Frozen on 2026-12-09, when declare, pkg,
   rdf, session and typing formed one dependency cycle (declare→pkg→rdf→session→
   declare, rdf→typing→declare), broken the same day: rdf takes the grammar db
   instead of opening a session, the file `doc` moved to languages, and authoring
   takes the pinned package sources from its caller. It is a DAG now: a new lib→lib
   edge is a violation (`lib-cycles` also fails any cycle), and an edge no longer
   used must be deleted here."
  {"analysis"
    #{"code"
      "markdown"
      "views"}
   "declare"
    #{"analysis"
      "clojure"
      "languages"
      "markdown"}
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
   "pdf"
    #{}
   "pkg"
    #{"declare"
      "rdf"}
   "rdf"
    #{"markdown"
      "typing"}
   "session"
    #{"declare"
      "models"
      "pkg"
      "scxml"}
   "typing"
    #{"clojure"
      "languages"
      "markdown"}
   "yaml"
    #{"code"}})

(def mutable-constructors
  "Heads of a `def` value form that create mutable state; forbidden in the kernel
   but for the ports (docs/v2/03 §1: \"Ningún def global mutable\")."
  '#{atom ref agent volatile!})

(def kernel-component-prefixes
  "kernel module name -> namespace prefix of its Polylith component"
  {"action" "kimun.action." "support" "kimun.support." "projection" "kimun.projection." "anchoring" "kimun.anchoring." "trees" "kimun.trees." "query" "kimun.query." "graph" "kimun.graph." "ports" "kimun.ports." "base" "kimun.base." "specir-core" "kimun.specir-core."})

(def component-prefixes
  "lib name → namespace prefix of its Polylith component. Every lib moved to
   `components/<name>/src/kimun/<name>/` keeps its module key `[:lib name]`
   and its ring rules."
  {"declare" "kimun.declare."
   "session" "kimun.session."
   "models" "kimun.models."
   "links" "kimun.links."
   "analysis" "kimun.analysis."
   "notation" "kimun.notation."
   "typing" "kimun.typing."
   "views" "kimun.views."
   "markdown" "kimun.markdown."
   "clojure" "kimun.clojure."
   "code" "kimun.code."
   "yaml" "kimun.yaml."
   "test-util" "kimun.test-util."
   "languages" "kimun.languages."
   "rdf" "kimun.rdf."
   "pkg" "kimun.pkg."
   "scxml" "kimun.scxml."
   "pdf" "kimun.pdf."})

(def ops-components
  "Polylith component names belonging to the `:ops` ring."
  #{"ops" "capabilities" "workspace-io" "runtime" "detector" "doctor"})

(def ops-deps
  "Allowed directed dependencies between `:ops`-ring components (must stay a DAG)."
  {"capabilities" #{"workspace-io"}
   "workspace-io" #{}
   "ops"          #{"workspace-io"}
   "runtime"      #{"workspace-io" "ops"}
   "detector"     #{"workspace-io" "runtime"}
   "doctor"       #{"ops" "runtime"}})

(def polylith-components
  "All Polylith component names whose internals must be required only via
   `kimun.<comp>.interface` or `kimun.<comp>.interface.*`."
  (into #{"errors" "out" "code-mode"}
        (concat ops-components (keys kernel-component-prefixes) libs)))

(defn- non-interface-require?
  "True when `req` crosses into another Polylith component without going
   through its `interface` namespace."
  [ns-name req]
  (when (str/starts-with? req "kimun.")
    (let [owner-seg (second (str/split ns-name #"\."))
          req-parts (str/split req #"\.")
          target-seg (second req-parts)
          third-seg (nth req-parts 2 nil)]
      (and (contains? polylith-components target-seg)
           (not= owner-seg target-seg)
           (not= "interface" third-seg)))))

(defn- module-of
  "Module key of `ns-name` — `[:kernel \"graph\"]`, `[:lib \"models\"]`,
   `[:ops]`, `[:face]` — or nil when it lives under no module prefix."
  [ns-name]
  (let [[_ top second-seg] (re-find #"^kimun\.([a-z0-9\-]+)\.([a-z0-9\-]+)(?:\.|$)" ns-name)]
    (case top
      "kernel" (when (contains? kernel-modules second-seg) [:kernel second-seg])
      "lib" (when (contains? libs second-seg) [:lib second-seg])
      "ops" [:ops "ops"]
      "face" [:face]
      "cli" [:face "cli"]
      "http" [:face "http"]
      "mcp" [:face "mcp"]
      "errors" [:face "errors"]
      "out" [:face "out"]
      "code-mode" [:face "code-mode"]
      (or (when (contains? ops-components top) [:ops top])
          (when (contains? libs top) [:lib top])
          (when (contains? kernel-component-prefixes top) [:kernel top])))))

(defn- module-prefix
  "The `external-libs` key of `module` (the component prefix for moved libs)."
  [[kind name]]
  (case kind
    :kernel (or (get kernel-component-prefixes name) (str "kimun.kernel." name "."))
    :lib (or (get component-prefixes name) (str "kimun.lib." name "."))
    :ops (str "kimun." (or name "ops") ".")
    :face (case name
            "cli" "kimun.cli."
            "http" "kimun.http."
            "mcp" "kimun.mcp."
            "errors" "kimun.errors."
            "out" "kimun.out."
            "code-mode" "kimun.code-mode."
            "kimun.face.")))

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
        :ops (not (or (contains? #{:kernel :lib} (first target))
                      (and (= :ops (first target))
                           (contains? (get ops-deps name #{}) (second target)))))
        :face (not (or (contains? #{:ops :face} (first target))
                       (contains? face-kernel-allowed req)))))))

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

(def brick-loc-limit
  "Default non-empty LOC ceiling for any Polylith component's `src/` tree (Rule L5)."
  2500)

(def brick-loc-baselines
  "Shrinking per-brick LOC baselines (Rule L5) for components currently above
   `brick-loc-limit`. Raising a baseline or dropping below `brick-loc-limit`
   without removing the entry fails `bb lint`."
  {"declare" 5250
   "models"  3100
   "ops"     4650
   "rdf"     2850
   "session" 2900})

(def requiring-resolve-allowlist
  "Namespaces permitted to invoke `(requiring-resolve ...)` (Rule L6)."
  #{"kimun.cli.main"
    "kimun.mcp.mcp"})

(defn- count-non-empty-loc
  "Counts non-blank lines across `files`."
  [files]
  (reduce (fn [acc f]
            (+ acc (count (remove str/blank? (str/split-lines (slurp (str f)))))))
          0
          files))

(defn check-brick-loc
  "Enforces per-brick non-empty LOC ceilings (Rule L5) across `components/*/src`."
  [files]
  (let [by-comp (reduce (fn [acc f]
                          (if-let [[_ comp] (re-find #"(?:^|/)components/([^/]+)/src/" (str/replace (str f) "\\" "/"))]
                            (update acc comp (fnil conj []) f)
                            acc))
                        {}
                        files)
        over (for [[comp fs] (sort-by key by-comp)
                   :let [loc (count-non-empty-loc fs)
                         cap (get brick-loc-baselines comp brick-loc-limit)]
                   :when (> loc cap)]
               (str "brick-loc (L5): component `" comp "` has " loc " non-empty LOC (limit " cap ")"))
        stale (for [[comp cap] (sort-by key brick-loc-baselines)
                    :let [fs (get by-comp comp)]
                    :when (and (seq fs) (<= (count-non-empty-loc fs) brick-loc-limit))]
                (str "brick-loc (L5): component `" comp "` is now <= " brick-loc-limit " LOC; remove stale baseline " cap))]
    (concat over stale)))

(defn- has-requiring-resolve-call?
  "True when `forms` contains a call form `(requiring-resolve ...)`."
  [forms]
  (boolean
   (some (fn [f]
           (and (seq? f)
                (symbol? (first f))
                (contains? #{'requiring-resolve 'clojure.core/requiring-resolve} (first f))))
         (tree-seq coll? seq forms))))

(def sync-owner
  "The one ops namespace that may call `incremental-sync-primitives`."
  "kimun.runtime.plugins")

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
        crossing-set (set crossings)
        non-ifaces (when module
                     (for [req (sort used)
                           :when (and (not (crossing-set req))
                                      (not (pending req))
                                      (non-interface-require? ns-name req))]
                       req))
        bad-externals (when module
                        (for [req (sort used) :when (external-violation? module req)] req))
        stale-crossings (sort (remove used pending))
        kernel? (= :kernel (first module))
        ports? (= module [:kernel "ports"])
        cond-in-kernel (when (and kernel? (not ports?) (not (contains? #{"kimun.kernel.base.err" "kimun.base.err" "kimun.base.interface.err"} ns-name)))
                         (when (str/includes? (slurp (str file)) "#?") ["reader conditional in kernel"]))
        mutable-in-kernel (when (and kernel? (not ports?)) (global-mutable-defs forms))
        sync-calls (when (and (#{:ops :face} (first module)) (not= ns-name sync-owner))
                     (sync-primitive-calls forms))
        bad-resolve? (and (has-requiring-resolve-call? forms)
                          (not (contains? requiring-resolve-allowlist ns-name)))]
    (concat
     (when-not module [(str ns-name ": namespace outside every module")])
     (map #(str ns-name ": forbidden require " %) crossings)
     (map #(str ns-name ": non-interface require " % " (must go through kimun." (second (str/split % #"\.")) ".interface)") non-ifaces)
     (map #(str ns-name ": forbidden library " %) bad-externals)
     (map #(str ns-name ": pending crossing no longer needed, remove it from the lint: " %) stale-crossings)
     (map #(str ns-name ": " %) cond-in-kernel)
     (map #(str ns-name ": " %) mutable-in-kernel)
     (map #(str ns-name ": incremental sync primitive " % " outside " sync-owner "/apply-incremental-files!") sync-calls)
     (when bad-resolve? [(str ns-name ": unlisted requiring-resolve call (Rule L6)")])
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
    (when (and (some #(str/includes? % "/src") (map str (map fs/absolutize files)))
               ;; a scan of src/ alone cannot judge edges used only by a
               ;; component under components/ (e.g. yaml -> code)
               (or (some #(str/includes? % "/components/") (map str (map fs/absolutize files)))
                   (not (fs/exists? "components"))))
      (for [[from tos] (sort lib-deps) to (sort tos)
            :when (not (used [from to]))]
        (str "lib-deps " from " -> " to " is no longer used, remove it from the lint")))))

(defn- lib-cycles
  "A violation per lib that reaches itself through `lib-deps`: the lib graph must
   stay a DAG (2026-12-09), so a new edge may not close a cycle."
  [deps]
  (let [reaches (fn [from]
                  (loop [seen #{} todo (vec (get deps from))]
                    (if-let [x (peek todo)]
                      (if (contains? seen x)
                        (recur seen (pop todo))
                        (recur (conj seen x) (into (pop todo) (get deps x))))
                      seen)))]
    (for [lib (sort (keys deps))
          :when (contains? (reaches lib) lib)]
      (str "lib-deps " lib " reaches itself: the lib graph must be a DAG"))))

(defn check-mixed-interfaces
  "Enforces D2: no Polylith component may mix a flat `interface.cljc` with an
   `interface/` directory of sub-interfaces."
  [comp-dirs]
  (for [d comp-dirs
        :let [comp-name (str (fs/file-name d))
              ns-dir (fs/path d "src" "kimun" (str/replace comp-name "-" "_"))
              flat (fs/path ns-dir "interface.cljc")
              sub (fs/path ns-dir "interface")]
        :when (and (fs/exists? flat) (fs/directory? sub))]
    (str "interface (D2): component `" comp-name "` mixes flat interface.cljc and interface/")))

(defn check-bricks
  "Validates `brick.edn` manifests across `components/`, `bases/`, `pods/`, and
   `adapters/` (Rule L2 completeness + ring monotonicity, Rule L4 optional isolation,
   and D2 mixed-interface prohibition)."
  []
  (let [comp-dirs (vec (sort (filter fs/directory? (when (fs/exists? "components") (fs/list-dir "components")))))
        base-dirs (vec (sort (filter fs/directory? (when (fs/exists? "bases") (fs/list-dir "bases")))))
        missing (for [d (concat comp-dirs base-dirs)
                      :let [m (fs/path d "brick.edn")]
                      :when (not (fs/exists? m))]
                  (str "brick (L2): missing brick.edn in " (str d)))
        all-dirs (concat comp-dirs
                         base-dirs
                         (when (fs/exists? "pods") (filter fs/directory? (fs/list-dir "pods")))
                         (when (fs/exists? "adapters") (filter fs/directory? (fs/list-dir "adapters"))))
        loaded (keep (fn [d]
                       (let [p (fs/path d "brick.edn")]
                         (when (fs/exists? p)
                           (try {:path (str p) :manifest (edn/read-string (slurp (str p)))}
                                (catch Exception ex {:path (str p) :error (.getMessage ex)})))))
                     all-dirs)
        parse-errs (for [{:keys [path error]} loaded :when error]
                     (str "brick (L2): failed to parse " path " (" error ")"))
        valid-bricks (filter :manifest loaded)
        by-id (into {} (map (fn [{:keys [manifest]}] [(:id manifest) manifest]) valid-bricks))
        iso-errs (for [{:keys [path manifest]} valid-bricks
                       dep (:requires manifest)
                       :let [dep-id (if (symbol? dep) dep (symbol "kimun" (str dep)))
                             dep-m (get by-id dep-id)]
                       :when dep-m
                       msg (cond-> []
                             (> (:ring dep-m) (:ring manifest))
                             (conj (str "brick (L2): " path " ring " (:ring manifest)
                                        " cannot require " dep-id " (ring " (:ring dep-m) ")"))
                             (and (= 0 (:ring manifest))
                                  (false? (:optional? manifest))
                                  (true? (:optional? dep-m)))
                             (conj (str "brick (L4): " path " core brick cannot require optional " dep-id)))]
                   msg)
        mixed (check-mixed-interfaces comp-dirs)]
    (vec (concat missing parse-errs iso-errs mixed))))

(defn check-ontology-terms
  "Validates Rule L3 over `pkg.edn` manifests: every term listed under `:uses-terms`
   must be published in `:provides` of a required package (or the package itself)."
  [manifests]
  (let [by-id (into {} (keep (fn [m] (when (:id m) [(:id m) m])) manifests))
        provided-of (fn [m]
                      (into #{} (mapcat (fn [[_ xs]] (when (coll? xs) xs)) (:provides m))))]
    (vec
     (for [m manifests
           :let [req-ids (keys (:requires m))
                 allowed (into (provided-of m)
                               (mapcat #(provided-of (get by-id %)) req-ids))]
           term (:uses-terms m)
           :when (not (contains? allowed term))]
       (str "pkg (L3): " (:id m) " uses term " (pr-str term) " not published in :provides of any required package")))))

(defn -main [& roots]
  (let [cljc-roots (if (seq roots) roots
                       (concat (map str (fs/glob "components" "*/src"))
                               (map str (fs/glob "bases" "*/src"))))
        cljc-roots (vec (filter fs/exists? cljc-roots))
        pkg-roots (if (seq roots)
                    roots
                    ["resources/kimun/vocab/packages" "kimun/packages"])
        files (sort (mapcat (fn [root] (map str (fs/glob root "**/*.cljc"))) cljc-roots))
        {pkg-files :files pkg-problems :problems} (check-packages pkg-roots)
        pkg-manifests (keep (fn [f] (try (edn/read-string (slurp (str f))) (catch Exception _ nil))) pkg-files)
        brick-problems (when (empty? roots) (check-bricks))
        l3-problems (when (empty? roots) (check-ontology-terms pkg-manifests))
        cljc-problems (concat (mapcat check-file files)
                              (stale-lib-deps files)
                              (lib-cycles lib-deps)
                              (map #(str/replace % "lib-deps" "ops-deps") (lib-cycles ops-deps))
                              (when (empty? roots) (check-brick-loc files))
                              brick-problems
                              l3-problems)]
    (if (or (seq cljc-problems) (seq pkg-problems))
      (do (doseq [p cljc-problems] (println "RING/DOC:" p))
          (doseq [p pkg-problems] (println "RING/PKG:" p))
          (println (+ (count cljc-problems) (count pkg-problems))
                   "violation(s) in" (count files) "files and" (count pkg-files) "packages")
          (System/exit 1))
      (println "rings and docstrings ok:" (count files) "files," (count pkg-files) "packages"))))

(when (= *file* (System/getProperty "babashka.file")) (apply -main *command-line-args*))
