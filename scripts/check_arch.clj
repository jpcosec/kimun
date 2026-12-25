#!/usr/bin/env bb
;; Self-indexes and validates Kimun's architecture via `kimun/architecture.clj`
;; (rule L7, standalone `bb arch` gate separate from fast `bb lint`).
;; Requires the tree-sitter pod (exits 7 when unavailable).
(ns check-arch
  (:require [babashka.fs :as fs]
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

(def interface-exceptions
  "Interface definitions that stay without a use outside their brick, each with its reason."
  {"kimun.capabilities.interface/what-if" "único enlace a `ontology-bridge`, aún sin conectar: sin él `poly check` da el brick por sobrante"
   "kimun.scxml.interface/machine" "lo usa legos (otro repo): lee una máquina para decir qué eventos acepta un estado"
   "kimun.scxml.interface/check-machine" "lo usa legos (otro repo): comprueba la estructura de su máquina de turnos"
   "kimun.semantic-engine.interface.semantic-engine/close" "lo usa legos (otro repo): detiene el motor que abrió al terminar un turno"})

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
     (for [n (sort (keys exceptions))
           :when (not (names n))]
       (str "interface exception " n " excuses nothing: remove it")))))

(defn -main
  "Evaluates `kimun/architecture.clj` over all productive namespaces and checks that no
   interface has surplus definitions; exits 0 on clean architecture, 1 on any violation, or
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
  (let [arch-file "kimun/architecture.clj"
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
            layers (ev "(graph-order {:relation \"kimun.architecture/requires-ns\"})")
            problems (cond-> (vec (interface-problems "." interface-exceptions))
                       (seq errors) (into (map #(str "read error: " (pr-str %)) errors))
                       (not= (count files) (count brick-rows))
                       (conj (str "classification mismatch: " (count files) " files vs " (count brick-rows) " in-brick entries"))
                       (not (and (vector? layers) (seq layers)))
                       (conj (str "requires-ns graph is cyclic or empty: " (pr-str layers))))]
        (if (seq problems)
          (do
            (doseq [p problems] (println "ARCH:" p))
            (println (count problems) "architecture violation(s)")
            (System/exit 1))
          (println (str "arch ok: " (count files) " files, 0 cycles"))))
      (finally
        (session/close! sess)))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
