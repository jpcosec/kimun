#!/usr/bin/env bb
;; Self-indexes and validates Kimun's architecture via `kimun/architecture.clj`
;; (rule L7, standalone `bb arch` gate separate from fast `bb lint`), and compares it with the
;; base branch: internal interface exceptions only shrink, and a package that changes its
;; `:sha256` raises its `:version`. Checks the repo in the current directory.
;; Requires the tree-sitter pod (exits 7 when unavailable).
(ns check-arch
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [edamame.core :as edamame]
            [kimun.declaration.interface :as declare]
            [kimun.source-reading.interface.reading :as reading]
            [kimun.service.sdk :as service-sdk]
            [kimun.host.interface :as host]
            [kimun.tree-sitter.interface :as ts]
            [kimun.session.interface.session :as session]))

(defn- source-files
  "All productive Clojure/CLJC source files under `components/*/src` and `bases/*/src`."
  []
  (->> (concat (fs/glob "components" "*/src/**/*.cljc")
               (fs/glob "components" "*/src/*.cljc")
               (fs/glob "bases" "*/src/**/*.cljc")
               (fs/glob "bases" "*/src/*.cljc"))
       (map str)
       distinct
       sort
       vec))

;; --- interfaces -----------------------------------------------------------
;; An interface is the contract of its brick: a public definition nothing outside the brick
;; names is surplus. "Outside" is the src and test of other bricks, the bases, projects,
;; scripts, resources, packages and the code written inside strings (generated packages,
;; code the interpreters run). The brick's own tests call its implementation.

(def exceptions-file
  "The interface definitions accepted without a use outside their brick. Data, so the list of
   the base branch is read without running its code."
  "scripts/arch_exceptions.edn")

(def ^:private sources-glob
  "Where code that can name an interface lives, as `[dir glob]` under the repo root."
  [["components" "*/{src,test,resources}/**"]
   ["bases" "*/{src,test,resources}/**"]
   ["projects" "**"]
   ["development" "**"]
   ["scripts" "**"]
   ["resources" "**"]
   ["kimun" "**"]
   ["." "*.{edn,clj}"]])

(defn- scanned-files [root]
  (distinct
   (for [[dir pattern] sources-glob
         :let [base (fs/path root dir)]
         :when (fs/directory? base)
         file (fs/glob base pattern)
         :when (and (fs/regular-file? file)
                    (re-find #"\.(cljc|clj|cljs|bb|edn)$" (str file)))]
     (str/replace (str (fs/normalize (fs/relativize (fs/normalize root) (fs/normalize file)))) "\\" "/"))))

(defn- parse [text]
  (try (edamame/parse-string-all text {:all true
                                       :read-cond :allow
                                       :features #{:clj :bb}
                                       :syntax-quote {:resolve-symbol identity}
                                       :auto-resolve (fn [a] (if (= :current a) 'user a))
                                       :readers (fn [_] identity)})
       (catch Exception _ nil)))

(defn- libspecs
  "Every `[kimun.… :as a :refer […]]` vector anywhere in `forms`."
  [forms]
  (for [f (tree-seq coll? seq forms)
        :when (and (vector? f) (symbol? (first f)) (str/starts-with? (str (first f)) "kimun."))]
    (let [opts (apply hash-map (let [more (rest f)] (if (even? (count more)) more (butlast more))))]
      {:ns (str (first f)) :as (:as opts) :refer (:refer opts)})))

(defn- named-in-strings
  "What the code written inside the strings of `forms` names. The strings are read as one
   text, since generated code is assembled from pieces: full names that are called or
   quoted, and `alias/name` for every alias some piece requires."
  [forms]
  (let [text (str/join "\n" (filter string? (tree-seq coll? seq forms)))]
    (when (str/includes? text "kimun.")
      (concat
       (map second (re-seq #"[(']\s*(kimun\.[\w.\-]+/[\w.\-?!*<>=+']+)" text))
       (for [[_ ns-name a] (re-seq #"\[(kimun\.[\w.\-]+)\s+:as\s+([\w.\-]+)" text)
             [_ n] (re-seq (re-pattern (str "(?<![\\w.\\-/])" (java.util.regex.Pattern/quote a)
                                            "/([\\w.\\-?!*<>=+']+)"))
                           text)]
         (str ns-name "/" n))))))

(defn- named-in
  "`{:named #{\"ns/name\"} :whole #{ns}}`: the qualified names `forms` use, aliases and
   referred names resolved, and the namespaces referred whole."
  [forms]
  (let [specs (libspecs forms)
        aliases (into {} (keep (fn [{a :as n :ns}] (when a [(str a) n]))) specs)
        referred (into {} (for [{:keys [ns refer]} specs
                                :when (sequential? refer)
                                r refer]
                            [(str r) (str ns "/" r)]))]
    {:whole (set (keep #(when (= :all (:refer %)) (:ns %)) specs))
     :quoted (set (for [f (tree-seq coll? seq forms)
                        :when (and (seq? f) (= 'quote (first f)) (symbol? (second f)) (namespace (second f)))]
                    (str (second f))))
     :named (into (set (for [s (tree-seq coll? seq forms)
                             :when (symbol? s)
                             :let [n (namespace s)]
                             named (if n
                                     [(str (get aliases n n) "/" (name s))]
                                     (keep referred [(name s)]))]
                         named))
                  (named-in-strings forms))}))

(defn- interface-definitions
  "`{:brick :ns :name :file}` of every public definition of the interfaces among `files`."
  [root files]
  (for [file files
        :let [[_ brick] (re-find #"^components/([^/]+)/src/kimun/[^/]+/interface(?:\.cljc$|/)" file)]
        :when brick
        :let [forms (parse (slurp (str (fs/path root file))))
              ns-name (some (fn [f] (when (and (seq? f) (= 'ns (first f))) (str (second f)))) forms)]
        f forms
        :when (and (seq? f) (contains? '#{def defn defmacro defmulti defonce defprotocol defrecord} (first f)))
        :let [nm (second f)]
        :when (not (:private (meta nm)))
        ;; a protocol is used when any of its methods is
        :let [also (when (= 'defprotocol (first f))
                     (map #(str ns-name "/" (first %)) (filter seq? (drop 2 f))))]]
    {:brick brick :ns ns-name :name (str ns-name "/" nm) :file file :also also}))

(defn unused-interface-definitions
  "The interface definitions under `root` that nothing outside their brick names."
  [root]
  (let [files (scanned-files root)
        uses (for [file files
                   :let [text (slurp (str (fs/path root file)))]
                   :when (str/includes? text "kimun.")
                   :let [forms (or (parse text)
                                   (throw (ex-info (str "arch: cannot read " file) {})))]]
               (assoc (named-in forms)
                      :brick (second (re-find #"^components/([^/]+)/" file))
                      ;; code inside a string is another program, and a quoted name is handed
                      ;; to whoever resolves it: both count from any brick
                      :anywhere (into (set (named-in-strings forms)) (:quoted (named-in forms)))))
        uses (vec uses)]
    (for [{:keys [brick ns also] n :name :as d} (interface-definitions root files)
          :let [wanted (cons n also)]
          :when (not (some (fn [u]
                             (or (some (:anywhere u) wanted)
                                 (and (not= brick (:brick u))
                                      (or (some (:named u) wanted) (contains? (:whole u) ns)))))
                           uses))]
      (dissoc d :also))))

(defn interface-problems
  "What the interfaces under `root` break: surplus definitions, and `exceptions` that no
   longer excuse anything."
  [root exceptions]
  (let [unused (unused-interface-definitions root)
        names (set (map :name unused))]
    (concat
     (for [{:keys [brick] n :name} (sort-by :name unused)
           :when (not (exceptions n))]
       (str "brick `" brick "`: interface definition " n " is used by nothing outside the brick"))
     (for [n (sort exceptions)
           :when (not (names n))]
       (str "interface exception " n " excuses nothing: remove it")))))

;; --- against the base branch -----------------------------------------------

(defn- git
  "The output of `git args…`, or nil when it fails or git is not installed."
  [& args]
  (try (let [{:keys [exit out]} (apply p/shell {:out :string :err :string :continue true} "git" args)]
         (when (zero? exit) out))
       (catch java.io.IOException _ nil)))

(defn- commit
  "The id of revision `rev`, or nil."
  [rev]
  (some-> (git "rev-parse" "--verify" "--quiet" (str rev "^{commit}")) str/trim))

(defn base-commit
  "`{:base id}`, the commit this tree is compared with: the merge base of HEAD and origin/main,
   or, when HEAD is already in origin/main, the commit KIMUN_ARCH_BASE names (CI: main before
   the push, which may bring several commits), else the first parent of HEAD. `{:error text}`
   says why there is none and which command fixes it."
  []
  (cond
    (not (git "rev-parse" "--git-dir"))
    {:error "not a git repository: run it in a clone of the repo (`git clone <url>`)"}
    (not (commit "origin/main"))
    {:error "there is no origin/main: `git fetch origin +refs/heads/main:refs/remotes/origin/main`"}
    :else
    (let [head (commit "HEAD")
          merge-base (some-> (git "merge-base" "HEAD" "origin/main") str/trim)
          pushed-over (some-> (System/getenv "KIMUN_ARCH_BASE") not-empty commit)
          base (if (= merge-base head) (or pushed-over (commit "HEAD^")) merge-base)]
      (if base
        {:base base}
        {:error "the history does not reach the base commit: `git fetch --unshallow origin`"}))))

(defn- at-base
  "The text of `path` in commit `base`, or nil when the commit does not have it."
  [base path]
  (when (seq (git "ls-tree" "--name-only" base "--" path))
    (or (git "show" (str base ":./" path))
        (throw (ex-info (str "arch: cannot read " path " of " base) {})))))

(defn exception-problems
  "What the exception lists break: an entry without its reason (or its consumer), and an
   internal one that `base`, the lists of the base commit (nil when it had none), does not have."
  [{:keys [internal external]} base]
  (let [blank? (fn [x] (not (and (string? x) (not (str/blank? x)))))]
    (concat
     (for [[n reason] (sort internal)
           :when (blank? reason)]
       (str "internal exception " n " has no reason"))
     (for [[n {:keys [consumer reason]}] (sort-by key external)
           [k v] [["consumer" consumer] ["reason" reason]]
           :when (blank? v)]
       (str "external exception " n " has no " k))
     (when base
       (for [n (sort (remove (set (keys (:internal base))) (keys internal)))]
         (str "internal exception " n " is new: the internal list only shrinks. Use the definition"
              " or remove it; if a consumer outside this repo uses it, list it under :external"))))))

;; --- package versions ------------------------------------------------------

(def package-roots
  "Where the data packages of the repo live."
  ["resources/kimun/vocab/packages" "kimun/packages"])

(defn- semver
  "A sortable key of semantic version `v`, or nil when it is not one."
  [v]
  (when-let [[_ major minor patch pre]
             (re-matches #"(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z.\-]+))?(?:\+[0-9A-Za-z.\-]+)?" (str v))]
    [(mapv parse-long [major minor patch])
     ;; a release sorts after its pre-releases, and numeric identifiers before the others
     (if pre 0 1)
     (vec (for [id (some-> pre (str/split #"\."))]
            (if-let [n (parse-long id)] [0 n ""] [1 0 id])))]))

(defn- newer?
  "True when version `a` has higher precedence than `b`."
  [a b]
  (let [[core-a release-a pre-a] (semver a)
        [core-b release-b pre-b] (semver b)
        ;; `compare` orders vectors by length first: identifiers are compared one by one
        by-ids (or (first (remove zero? (map compare pre-a pre-b)))
                   (compare (count pre-a) (count pre-b)))]
    (boolean (and core-a core-b
                  (pos? (first (concat (remove zero? [(compare core-a core-b)
                                                      (compare release-a release-b)
                                                      by-ids])
                                       [0])))))))

(defn package-problems
  "The packages of the current tree whose `:sha256` is not the one they have in commit `base`
   while their `:version` is not higher. Packages are matched by `:id`; a new one passes."
  [base]
  (let [before (into {}
                     (for [path (str/split-lines
                                 (or (apply git "ls-tree" "-r" "--name-only" base "--" package-roots) ""))
                           :when (str/ends-with? path "/pkg.edn")
                           :let [m (edn/read-string (at-base base path))]]
                       [(:id m) m]))]
    (for [path (sort (for [root package-roots
                           :when (fs/directory? root)
                           file (fs/glob root "**/pkg.edn")]
                       (str file)))
          :let [{:keys [id sha256 version]} (edn/read-string (slurp path))
                old (before id)]
          :when (and old
                     (not= sha256 (:sha256 old))
                     (not (newer? version (:version old))))]
      (str "package " id ": :sha256 changed and :version " (pr-str version)
           " is not a higher semantic version than " (pr-str (:version old)) " of the base"))))

(defn- comparison
  "`{:base id :first-cut? bool :problems […]}`: the exception lists and the package versions of
   this tree against the base commit."
  [exceptions]
  (let [{:keys [base error]} (base-commit)
        before (some-> base (at-base exceptions-file) edn/read-string)]
    {:base base
     :first-cut? (boolean (and base (not before)))
     :problems (concat (when error [(str "cannot compare with the base branch: " error)])
                       (exception-problems exceptions before)
                       (when base (package-problems base)))}))

(defn -main
  "Evaluates `kimun/architecture.clj` over all productive namespaces, checks that no interface
   has surplus definitions and compares exceptions and packages with the base branch; exits 0 on clean architecture, 1 on any violation, or
   7 when the tree-sitter pod is absent. `interfaces ROOT` only checks the interfaces under
   ROOT."
  [& [command root]]
  (when (= "interfaces" command)
    (let [problems (interface-problems root {})]
      (doseq [p problems] (println "ARCH:" p))
      (println (count problems) "architecture violation(s)")
      (System/exit (if (seq problems) 1 0))))
  (when-not (ts/available?)
    (binding [*out* *err*]
      (println "arch: tree-sitter pod unavailable; run `bb pod` or set KIMUN_POD"))
    (System/exit 7))
  (let [exceptions (edn/read-string (slurp exceptions-file))
        {:keys [base first-cut?] :as against} (comparison exceptions)
        arch-file "kimun/architecture.clj"
        src {:file arch-file :text (slurp arch-file)}
        decl-res (declare/read-project host/host [src])
        readers (declare/readers decl-res)
        files (source-files)
        {:keys [emitted errors]} (reading/run readers files {:read-now #(slurp %)})
        ops (mapv #(assoc % :op :assert) emitted)
        box (atom nil)
        sess (session/open {:sources [src]
                            :post-source-ops ops
                            :extra-fns (service-sdk/fns {:root "." :session-box box :allow-writes? false})})]
    (reset! box sess)
    (try
      (let [ev (fn [code] (:value (session/eval! sess code)))
            brick-rows (ev "(q {:r \"kimun.architecture/in-brick\"})")
            ;; a cycle is thrown, naming it
            layers (try (ev "(graph-order {:relation \"kimun.architecture/requires-ns\"})")
                        (catch clojure.lang.ExceptionInfo e (ex-message e)))
            excused (set (mapcat (comp keys exceptions) [:internal :external]))
            problems (cond-> (vec (concat (:problems against) (interface-problems "." excused)))
                       (seq errors) (into (map #(str "read error: " (pr-str %)) errors))
                       (not= (count files) (count brick-rows))
                       (conj (str "classification mismatch: " (count files) " files vs " (count brick-rows) " in-brick entries"))
                       (not (and (vector? layers) (seq layers)))
                       (conj (str "requires-ns graph is cyclic or empty: " (pr-str layers))))]
        (when first-cut?
          (println (str "arch: the base " base " has no " exceptions-file
                        ": the current lists are the starting cut")))
        (if (seq problems)
          (do
            (doseq [p problems] (println "ARCH:" p))
            (println (count problems) "architecture violation(s)")
            (System/exit 1))
          (println (str "arch ok: " (count files) " files, 0 cycles, compared with " (subs base 0 8)))))
      (finally
        (session/close! sess)))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
