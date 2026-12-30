;; What `bb lint` checks in the code and `poly check` does not (docs/v2/03-estandares-de-codigo.md):
;; docstrings, cited names that exist, declared libraries, state in pure bricks, brick size, dynamic requires, quoted
;; symbols of other bricks (which `poly` does not see), and the pkg.edn manifests of the data packages. Which brick uses which, only through interfaces and
;; without cycles, is `clojure -M:poly check`.
;;   bb scripts/check_code.clj [ROOT…]     default: the bricks of this repo; exit 1 on any problem
(ns check-code
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.tools.reader :as r]
            [clojure.tools.reader.reader-types :as rt]))

(def pure-bricks
  "Bricks that keep no state and do not depend on the host: no global mutable def and no
   reader conditional (`kimun.kernel.err` aside, whose `catch` needs one)."
  #{"base" "graph" "query" "trees" "anchoring" "projection" "support" "action" "specir-core"})

(def library-of
  "Namespace prefix -> the coordinate a brick's deps.edn must declare to require it."
  {"babashka.fs" 'babashka/fs
   "babashka.process" 'babashka/process
   "babashka.pods" 'babashka/babashka.pods
   "babashka.cli" 'org.babashka/cli
   "babashka.http-client" 'org.babashka/http-client
   "cheshire." 'cheshire/cheshire
   "clj-yaml." 'clj-commons/clj-yaml
   "clojure.test.check" 'org.clojure/test.check
   "clojure.tools.reader" 'org.clojure/tools.reader
   "datomic." 'com.datomic/local
   "org.httpkit." 'http-kit/http-kit
   "rewrite-clj." 'rewrite-clj/rewrite-clj
   "sci." 'org.babashka/sci})

(def mutable-constructors
  "Heads of a `def` value form that create mutable state; forbidden in `pure-bricks`."
  '#{atom ref agent volatile!})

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
    (str "global mutable def in a pure brick: (def " (second f) " (" (first v) " …))")))

(def incremental-sync-primitives
  "Primitives of the incremental file sync. Only `sync-owner` and the bricks that define them
   (`sync-bricks`) call them: one incremental sync, so nobody drifts from it (2026-12-09)."
  #{"retract-source-files" "apply-incremental!"})

(def brick-loc-limit
  "Non-empty LOC ceiling for any Polylith component's `src/` tree."
  2500)

(def requiring-resolve-allowlist
  "Namespaces permitted to invoke `(requiring-resolve ...)`."
  #{"kimun.command.code-eval"
    "kimun.command.core"
    "kimun.command.interface"
    ;; Datomic Local does not load in Babashka: it is resolved on first use
    "kimun.database.core"
    "kimun.mcp.mcp"
    "kimun.service.boot"
    "kimun.service.core"})

(defn- count-non-empty-loc
  "Counts non-blank lines across `files`."
  [files]
  (reduce (fn [acc f]
            (+ acc (count (remove str/blank? (str/split-lines (slurp (str f)))))))
          0
          files))

(defn check-brick-loc
  "Enforces the per-brick non-empty LOC ceiling across `components/*/src`."
  [files]
  (let [by-comp (reduce (fn [acc f]
                          (if-let [[_ comp] (re-find #"(?:^|/)components/([^/]+)/src/" (str/replace (str f) "\\" "/"))]
                            (update acc comp (fnil conj []) f)
                            acc))
                        {}
                        files)]
    (for [[comp fs] (sort-by key by-comp)
          :let [loc (count-non-empty-loc fs)]
          :when (> loc brick-loc-limit)]
      (str "brick size: component `" comp "` has " loc " non-empty LOC (limit " brick-loc-limit ")"))))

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
  "kimun.project-session.core")

(defn- sync-primitive-calls
  "Qualified calls to `incremental-sync-primitives` inside `forms`."
  [forms]
  (distinct
   (for [f (tree-seq coll? seq forms)
         :when (and (symbol? f) (namespace f) (contains? incremental-sync-primitives (name f)))]
     (str f))))

(def sync-bricks
  "Bricks that define or build on `incremental-sync-primitives`."
  #{"graph" "graph-store" "session"})

(defn- brick-of
  "The brick a namespace belongs to: the second segment of `kimun.<brick>.…`, or nil."
  [ns-name]
  (second (re-find #"^kimun\.([a-z0-9\-]+)\." (str ns-name))))

(def interpreter-namespaces
  "Names like the repo's that are no brick: the namespaces and contexts the interpreters give
   the code they run, and the system property of the temp root of the tests."
  #{"kimun.declare" "kimun.declare.impl" "kimun.session" "kimun.session.impl" "kimun.code"
    "kimun.reasoned" "kimun.test.tmp"})

(defn- quoted-symbols
  "Every symbol inside a quoted form of `forms`."
  [forms]
  (for [f (tree-seq coll? seq forms)
        :when (and (seq? f) (= 'quote (first f)))
        s (tree-seq coll? seq (second f))
        :when (symbol? s)]
    s))

(defn- foreign-quoted
  "The quoted symbols of `forms`, in a namespace of brick `brick`, that name another brick of
   the repo other than through its interface: `poly` does not see such a use."
  [brick forms]
  (distinct
   (for [s (quoted-symbols forms)
         :let [target (or (namespace s) (name s))
               other (brick-of target)]
         :when (and other
                    (not= other brick)
                    (not (interpreter-namespaces target))
                    (not (re-find #"^kimun\.[a-z0-9\-]+\.interface(\.|$)" target)))]
     (str s))))

(defn- defined-names
  "The vars the `forms` of one namespace define, protocol methods included."
  [forms]
  (for [f (tree-seq coll? seq forms)
        :when (and (seq? f) (symbol? (first f)) (str/starts-with? (name (first f)) "def"))
        :let [protocol? (= "defprotocol" (name (first f)))]
        n (cons (second f) (when protocol? (map #(when (seq? %) (first %)) (drop 2 f))))
        :when (symbol? n)]
    (name n)))

(def cited-name
  "A `kimun.…` namespace, with or without `/var`, cited between backticks."
  #"`\(?(kimun(?:\.[a-z0-9\-]+)+)(?:/([^\s`()\[\]{}\"]+))?(?=[\s`()])")

(defn check-cited-names
  "Every `kimun.…` name a docstring or comment of `files` cites must exist: a namespace of
   `files` or `test-files`, or one of those and a var it defines."
  [files test-files]
  (let [known (into (zipmap interpreter-namespaces (repeat nil))
                    (for [file (concat files test-files)
                          :let [forms (read-forms file)
                                ns-form (first (filter #(and (seq? %) (= 'ns (first %))) forms))]
                          :when ns-form]
                      [(str (second ns-form)) (set (defined-names forms))]))]
    (distinct
     (for [file files
           [_ target v] (re-seq cited-name (slurp (str file)))
           :let [vars (get known target)]
           :when (not (re-find #"\.(edn|jar|clj)$" target))
           :when (or (not (contains? known target))
                     (and v vars (not (vars v))))]
       (str (str/replace (str file) "\\" "/") ": cites `" target (when v (str "/" v))
            "`, which does not exist")))))

(defn- brick-dir
  "The brick directory of `file` (`…/components/<x>` or `…/bases/<x>`), or nil."
  [file]
  (second (re-find #"^(.*?(?:components|bases)/[^/]+)/src/" (str/replace (str file) "\\" "/"))))

(defn- undeclared-libraries
  "Coordinates `requires` needs that the `:deps` of the brick at `dir` do not declare."
  [dir requires]
  (let [deps-file (fs/path dir "deps.edn")
        declared (if (fs/exists? deps-file)
                   (set (keys (:deps (edn/read-string (slurp (str deps-file))))))
                   #{})]
    (sort (distinct
           (for [req requires
                 [prefix coord] library-of
                 :when (and (or (= req prefix)
                                (str/starts-with? req (if (str/ends-with? prefix ".") prefix (str prefix "."))))
                            (not (declared coord)))]
             coord)))))

(defn check-file
  "Problems of one source file."
  [file]
  (let [forms (read-forms file)
        ns-form (first (filter #(and (seq? %) (= 'ns (first %))) forms))
        ns-name (str (second ns-form))
        brick (brick-of ns-name)
        pure? (contains? pure-bricks brick)
        dir (brick-dir file)
        problem (fn [& parts] (str ns-name ": " (apply str parts)))]
    (concat
     (when-not (string? (nth ns-form 2 nil)) [(problem "ns without docstring")])
     (map #(problem "missing docstring on " %) (public-vars-without-doc forms))
     (map #(problem "missing docstring on " %) (protocol-methods-without-doc forms))
     (when dir
       (map #(problem "uses " % ", which " dir "/deps.edn does not declare")
            (undeclared-libraries dir (requires-of ns-form))))
     (when pure? (map problem (global-mutable-defs forms)))
     (when (and pure?
                (not (#{"kimun.kernel.err" "kimun.kernel.interface.err"} ns-name))
                (str/includes? (slurp (str file)) "#?"))
       [(problem "reader conditional in a pure brick")])
     (when-not (or (= ns-name sync-owner) (contains? sync-bricks brick))
       (map #(problem "incremental sync primitive " % " outside " sync-owner "/apply-incremental-files!")
            (sync-primitive-calls forms)))
     (map #(problem "quoted symbol " % " of another brick: only its interface may be named")
          (foreign-quoted brick forms))
     (when (and (has-requiring-resolve-call? forms) (not (requiring-resolve-allowlist ns-name)))
       [(problem "requiring-resolve outside the allowlist")]))))

(defn check-classpath
  "Bricks whose `src` the `:paths` of bb.edn leave out: Babashka reads that list, not the projects."
  []
  (let [paths (set (:paths (edn/read-string (slurp "bb.edn"))))]
    (for [root ["components" "bases"]
          d (sort (map str (filter fs/directory? (fs/list-dir root))))
          :when (not (paths (str d "/src")))]
      (str "bb.edn: :paths lacks " d "/src"))))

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

(defn check-mixed-interfaces
  "No Polylith component may mix a flat `interface.cljc` with an
   `interface/` directory of sub-interfaces."
  [comp-dirs]
  (for [d comp-dirs
        :let [comp-name (str (fs/file-name d))
              ns-dir (fs/path d "src" "kimun" (str/replace comp-name "-" "_"))
              flat (fs/path ns-dir "interface.cljc")
              sub (fs/path ns-dir "interface")]
        :when (and (fs/exists? flat) (fs/directory? sub))]
    (str "interface: component `" comp-name "` mixes flat interface.cljc and interface/")))

(defn check-ontology-terms
  "Checks `pkg.edn` manifests: every term listed under `:uses-terms`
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
       (str "pkg: " (:id m) " uses term " (pr-str term) " not published in :provides of any required package")))))

(defn -main [& roots]
  (let [repo? (empty? roots)
        src-roots (if repo?
                    (mapcat #(map str (fs/glob % "*/src")) ["components" "bases"])
                    roots)
        files (sort (mapcat #(map str (fs/glob % "**/*.cljc")) (filter fs/exists? src-roots)))
        test-files (when repo?
                     (mapcat #(map str (fs/glob % "**/*.cljc"))
                             (mapcat #(fs/glob % "*/test") ["components" "bases"])))
        {pkg-files :files pkg-problems :problems}
        (check-packages (if repo? ["resources/kimun/vocab/packages" "kimun/packages"] roots))
        problems (concat (mapcat check-file files)
                         (check-cited-names files test-files)
                         pkg-problems
                         (when repo?
                           (concat (check-brick-loc files)
                                   (check-mixed-interfaces (filter fs/directory? (fs/list-dir "components")))
                                   (check-classpath)
                                   (check-ontology-terms (keep :manifest (map read-pkg-manifest pkg-files))))))]
    (doseq [p problems] (println "CODE:" p))
    (if (seq problems)
      (do (println (count problems) "problem(s) in" (count files) "files and" (count pkg-files) "packages")
          (System/exit 1))
      (println "code ok:" (count files) "files," (count pkg-files) "packages"))))

(when (= *file* (System/getProperty "babashka.file")) (apply -main *command-line-args*))
