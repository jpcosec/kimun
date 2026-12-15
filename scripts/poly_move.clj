#!/usr/bin/env bb
;; Moves one module (e.g. src/kimun/kernel/graph) into a real Polylith
;; component (components/graph), deterministically and idempotently.
;;
;; Usage: bb scripts/poly_move.clj <module-path> [component-name]
;;   module-path   e.g. src/kimun/kernel/graph
;;   component-name  defaults to the last path segment; on collision with an
;;                   existing component owned by another module, the layer is
;;                   prefixed (kernel-graph, ops-models, ...).
;;
;; What it does:
;; * git-mv's the module's namespaces to components/<name>/src/kimun/<name>/...
;;   (impl keeps its relative sub-ns names) and its tests to
;;   components/<name>/test/kimun/<name>/... (test support namespaces such as
;;   test-util move the same way and stay directly requirable by other tests).
;; * creates interface sub-namespaces kimun.<name>.interface.<sub> for every
;;   impl ns referenced from OUTSIDE the component, holding delegating
;;   wrappers for the externally used vars only. Functions (and protocol
;;   methods, record factories) become (defn f [& args] (apply impl/f args))
;;   so with-redefs on the impl var still works. Macros become delegating
;;   macros (reported, never fn-wrapped). Plain def values, protocol maps,
;;   record classes and multimethods become alias defs (reported: an alias
;;   snapshots the value, so with-redefs on the impl var is not seen through
;;   it, unlike fn wrappers). Dynamic vars are reported the same way.
;; * rewrites references outside strings and comments (CODE ONLY): ns
;;   :require/:refer forms, fully-qualified symbols and quoted symbols
;;   (requiring-resolve / resolve / lazy-call args) in src/, components/,
;;   bases/, test/, scripts/ and bb.edn. Inside string literals only
;;   require-vector forms ("[kimun.kernel...") are rewritten, because those
;;   strings are code templates (scaffold sources, release smoke checks);
;;   every other string is data and is never touched. Comments/docstrings
;;   keep the old names.
;; * updates bb.edn :paths and jar classpath, deps.edn dev/test paths,
;;   scripts/check_rings.clj (the component ns keeps its original layer rule
;;   via kernel-component-prefixes; the old kimun.kernel.* prefixes stay
;;   recognised), scripts/check_coverage.clj ring mapping and any hard-coded
;;   src path in scripts/versions.clj.
;;
;; Re-running on an already-moved module is a no-op (exit 0). The script
;; prints one EDN summary map with per-interface wrapped vars, macros,
;; dynamic vars and rewrite counts.
(ns poly-move
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.string :as str]
            [clojure.tools.reader :as r]
            [clojure.tools.reader.reader-types :as rt]))

;; ---------------------------------------------------------------- utilities

(defn slurp-safe [f] (try (slurp (str f)) (catch Exception _ nil)))

(defn read-forms [file]
  (let [text (slurp-safe file)]
    (if-not text []
      (let [rdr (rt/indexing-push-back-reader text)
            eof (Object.)]
        (loop [forms []]
          (let [f (try (r/read {:read-cond :allow :features #{:clj} :eof eof} rdr)
                       (catch Exception _ eof))]
            (if (identical? f eof) forms (recur (conj forms f)))))))))

(defn ns-form-of [forms]
  (first (filter #(and (seq? %) (= 'ns (first %))) forms)))

(defn requires-of
  "alias -> ns, and referred var -> ns, from the ns form."
  [ns-form]
  (let [specs (for [clause (rest ns-form)
                    :when (and (seq? clause) (= :require (first clause)))
                    spec (rest clause)]
                spec)
        alias->ns (into {}
                        (for [spec specs
                              :when (vector? spec)
                              :let [opts (apply hash-map (drop 1 spec))]
                              :when (:as opts)]
                          [(str (:as opts)) (str (first spec))]))
        refer->ns (into {}
                        (for [spec specs
                              :when (vector? spec)
                              :let [opts (apply hash-map (drop 1 spec))]
                              :when (vector? (:refer opts))
                              v (:refer opts)]
                          [(str v) (str (first spec))]))]
    {:alias->ns alias->ns :refer->ns refer->ns}))

(defn all-symbols [forms]
  (distinct (for [f forms node (tree-seq coll? seq f) :when (symbol? node)] node)))

(defn collect-symbols
  "Returns {:plain #{syms} :quoted-fq-candidates #{syms}} walking forms without
   descending into (quote ...) forms. Quoted alias-qualified symbols (data
   identifiers such as Datalog predicate names) are ignored by the caller;
   quoted fully-qualified symbols are kept as candidates."
  [forms]
  (letfn [(walk [node acc]
            (cond
              (and (seq? node) (= 'quote (first node)))
              (if (symbol? (second node))
                (update acc :quoted conj (second node))
                acc)
              (coll? node) (reduce (fn [a n] (walk n a)) acc node)
              (symbol? node) (update acc :plain conj node)
              :else acc))]
    (reduce (fn [a n] (walk n a)) {:plain #{} :quoted #{}} forms)))

(defn- path->ns [rel]
  (-> rel
      (str/replace #"\.cljc$" "")
      (str/replace #"\.clj$" "")
      (str/replace "_" "-")
      (str/replace "/" ".")))

(defn- under? [path dir]
  (let [p (str/replace (str path) "\\" "/") d (str/replace (str dir) "\\" "/")]
    (or (= p d) (str/starts-with? p (str d "/")))))

(def excluded-files
  "Files handled by dedicated config updates or generated, never by the
   generic code rewrite."
  #{"scripts/poly_move.clj" "scripts/check_rings.clj"
    "scripts/check_coverage.clj" "scripts/versions.clj"})

;; ------------------------------------------------------------ var inventory

(defn classify-vars
  "ns-name -> {var-name -> kind} for public vars, plus {:dynamic #{...}}.
   kind: :fn :macro :value :protocol :record-class :multimethod"
  [forms]
  (let [pub (fn [sym] (and (symbol? sym)
                           (not (:private (meta sym)))
                           (not (str/starts-with? (name sym) "-"))))
        dyn? (fn [sym] (boolean (:dynamic (meta sym))))]
    (reduce
     (fn [acc f]
       (if-not (and (seq? f) (symbol? (first f))) acc
         (let [head (name (first f)) nm (second f)]
           (case head
             "defn" (if (pub nm) (assoc-in acc [(name nm)] (if (dyn? nm) :dynamic :fn)) acc)
             "defmacro" (if (pub nm) (assoc-in acc [(name nm)] :macro) acc)
             "defmulti" (if (pub nm) (assoc-in acc [(name nm)] :multimethod) acc)
             "defrecord"
             (if (pub nm)
               (-> acc
                   (assoc-in [(name nm)] :record-class)
                   (assoc-in [(str "->" (name nm))] :fn)
                   (assoc-in [(str "map->" (name nm))] :fn))
               acc)
             "defprotocol"
             (if (pub nm)
               (reduce (fn [a m]
                         (if (and (seq? m) (symbol? (first m)))
                           (assoc-in a [(name (first m))] :fn) a))
                       (assoc-in acc [(name nm)] :protocol)
                       (drop 2 f))
               acc)
             "def"
             (if (pub nm)
               (assoc-in acc [(name nm)] (if (dyn? nm) :dynamic :value))
               acc)
             "defonce" acc
             acc))))
     {}
     forms)))

;; ------------------------------------------------------------- usage scan

(defn usage-in-file
  "Externally used vars per old impl ns, or nil when the file cannot be
   parsed as forms (bb.edn fallback: textual alias scan)."
  [file old->kind]
  (let [forms (read-forms file)
        nsf (ns-form-of forms)
        {:keys [alias->ns refer->ns]} (requires-of nsf)
        text (slurp-safe file)]
    (if (and (nil? nsf) (str/ends-with? (str file) "bb.edn"))
      ;; bb.edn: no ns form; find `:as` aliases textually, then alias/var tokens.
      (let [alias->ns (into {}
                            (for [[oldns alias] (re-seq #"\[?(kimun\.[a-z0-9\-\.]+)\s+:as\s+([a-zA-Z0-9_\-]+)" (or text ""))]
                              (when (contains? old->kind oldns) [alias oldns])))
            used (loop [acc {} [oldns alias] (seq alias->ns)]
                   (if-not alias acc
                     (let [vs (set (map second (re-seq (re-pattern (str "\\b" alias "/([A-Za-z0-9_.*+!?\\-><]+)")) (or text ""))))]
                       (recur (if (seq vs) (update acc oldns (fnil into #{}) vs) acc)
                              (next alias->ns)))))]
        used)
      (let [referred (reduce (fn [acc [v lib]]
                               (if (contains? old->kind lib) (update acc lib (fnil conj #{}) v) acc))
                             {} refer->ns)
            aliased (reduce (fn [acc [alias lib]]
                              (if (contains? old->kind lib) (assoc acc alias lib) acc))
                            {} alias->ns)
            {:keys [plain quoted]} (collect-symbols forms)
            apply-sym (fn [acc sym fq-only?]
                        (let [q (namespace sym) n (name sym)]
                          (cond
                            (and q (contains? old->kind q))
                            (update acc q (fnil conj #{}) n)
                            (and (not fq-only?) q (contains? aliased q))
                            (update acc (get aliased q) (fnil conj #{}) n)
                            (and (not fq-only?) (nil? q) (contains? refer->ns n) (contains? old->kind (get refer->ns n)))
                            (update acc (get refer->ns n) (fnil conj #{}) n)
                            :else acc)))]
        (reduce (fn [acc sym] (apply-sym acc sym false))
                (reduce (fn [acc sym] (apply-sym acc sym true)) referred quoted)
                plain)))))

;; ------------------------------------------------------------- code rewrite

(def sym-continue
  "Characters that continue a symbol/namespace token."
  (set "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_.$-*+!?<>="))

(def ^:dynamic *inside-flag* false)

(defn rewrite-text
  "Rewrites old ns tokens outside strings/comments. mappings: seq of
   [old-ns inside-ns outside-ns] sorted longest-first. In strings, only
   `[old-ns` require-vector forms are rewritten (to the outside ns).
   Returns [new-text code-rewrites string-code-rewrites]."
  [text mappings]
  (let [n (count text)
        sb (StringBuilder. n)]
    (loop [i 0 state :code code-rw 0 str-rw 0]
      (if (>= i n)
        [(str sb) code-rw str-rw]
        (let [c (.charAt text i)]
          (case state
            :comment (do (.append sb c)
                         (recur (inc i) (if (= c \newline) :code :comment) code-rw str-rw))
            :string
            (cond
              (= c \\) (do (.append sb c)
                           (when (< (inc i) n) (.append sb (.charAt text (inc i))))
                           (recur (min n (+ i 2)) :string code-rw str-rw))
              (= c \") (do (.append sb c) (recur (inc i) :code code-rw str-rw))
              :else
              (let [hit (some (fn [[old _in out]]
                                (let [pat (str "[" old)]
                                  (when (and (<= (+ i (count pat)) n)
                                             (= pat (subs text i (+ i (count pat)))))
                                    [pat out]))) mappings)]
                (if hit
                  (do (.append sb (str "[" (second hit)))
                       (recur (+ i (count (first hit))) :string code-rw (inc str-rw)))
                  (do (.append sb c) (recur (inc i) :string code-rw str-rw)))))
            ;; :code
            (cond
              (= c \") (do (.append sb c) (recur (inc i) :string code-rw str-rw))
              (= c \;) (do (.append sb c) (recur (inc i) :comment code-rw str-rw))
              (= c \\) (do (.append sb c)
                           ;; char literal: copy the literal token verbatim
                           (let [j (loop [j (inc i)]
                                     (if (and (< j n) (contains? sym-continue (.charAt text j)))
                                       (recur (inc j)) j))]
                             (when (> j (inc i)) (.append sb (subs text (inc i) j)))
                             (recur j :code code-rw str-rw)))
              :else
              (let [prev (when (pos? (.length sb)) (.charAt sb (dec (.length sb))))
                    boundary (not (and prev (contains? sym-continue prev)))]
                (if-not boundary
                  (do (.append sb c) (recur (inc i) :code code-rw str-rw))
                  (let [hit (some (fn [[old in out]]
                                    (when (and (<= (+ i (count old)) n)
                                               (= old (subs text i (+ i (count old)))))
                                      (let [j (+ i (count old))]
                                        (cond
                                          ;; fully-qualified old/var
                                          (and (< j n) (= \/ (.charAt text j))
                                               (< (inc j) n) (contains? sym-continue (.charAt text (inc j))))
                                          (let [k (loop [k (inc j)]
                                                    (if (and (< k n) (contains? sym-continue (.charAt text k)))
                                                      (recur (inc k)) k))]
                                            {:len (- k i) :repl (str (if *inside-flag* in out) (subs text j k))})
                                          ;; bare ns token
                                          (not (and (< j n) (contains? sym-continue (.charAt text j))))
                                          {:len (count old) :repl (if *inside-flag* in out)}
                                          :else nil)))) mappings)]
                    (if hit
                      (do (.append sb (:repl hit))
                          (recur (+ i (:len hit)) :code (inc code-rw) str-rw))
                      (do (.append sb c) (recur (inc i) :code code-rw str-rw)))))))))))))


;; ------------------------------------------------------------- file moving

(defn git-move! [src dst]
  (fs/create-dirs (fs/parent dst))
  (let [r (p/shell {:out :string :err :string :continue true} "git" "mv" (str src) (str dst))]
    (when (not= 0 (:exit r))
      (fs/move src dst {:replace-existing true}))))

;; ------------------------------------------------------------ config edits

(defn edit-file [file f]
  (let [old (slurp-safe file)]
    (when old
      (let [new (f old)]
        (when (not= old new) (spit (str file) new) true)))))

(defn ensure-contains [text needle insertion]
  (if (str/includes? text needle) text (str/replace text needle (str needle insertion))))

(defn update-bb-edn [comp]
  (edit-file "bb.edn"
    (fn [t]
      (let [t (if (str/includes? t (str "\"components/" comp "/src\""))
                t
                (str/replace t #"\{:paths \[([^\]]*)\]"
                             (fn [[_ inner]]
                               (str "{:paths [" inner " \"components/" comp "/src\" \"components/" comp "/test\"]"))))
            comps (->> (concat (fs/glob "components" "*/src") (fs/glob "bases" "*/src")) (map str) sort)
            cp (str/join ":" (cons "resources" comps))]
        (str/replace t #"\"resources:[^\"]*\"" (str \" cp \"))))))

(defn update-deps-edn [comp]
  (edit-file "deps.edn"
    (fn [t]
      (let [t (if (str/includes? t (str "\"components/" comp "/src\"")) t
                (str/replace t #"\{:dev \{:extra-paths \[([^\]]*)\]\}"
                             (fn [[_ inner]] (str "{:dev {:extra-paths [" inner " \"components/" comp "/src\"]}"))))]
        (if (str/includes? t (str "\"components/" comp "/test\"")) t
            (str/replace t #":test \{:extra-paths \[([^\]]*)\]"
                         (fn [[_ inner]] (str ":test {:extra-paths [" inner " \"components/" comp "/test\"]"))))))))

(defn update-check-rings [layer mod comp old-prefix]
  (edit-file "scripts/check_rings.clj"
    (fn [t]
      (let [new-prefix (str "kimun." comp ".")
            ;; external-libs entry copied from the old kernel entry
            t (if (or (str/includes? t (str "\n   \"" new-prefix "\""))
                      (str/includes? t (str "{\"" new-prefix "\""))) t
                (let [line (some (fn [l] (when (str/includes? l (str "\"" old-prefix "\"")) l))
                                 (str/split-lines t))]
                  (if line
                    (let [idx (.indexOf line (str "\"" old-prefix "\""))
                          suffix (subs line (+ idx (count (str "\"" old-prefix "\""))))]
                      (str/replace t line (str line "\n   \"" new-prefix "\"" suffix)))
                    t)))
            ;; lib components register in component-prefixes; module-of
            ;; fallback via the libs set already maps their top segment.
            t (if (and (= layer "lib")
                       (not (str/includes? t (str "\"" mod "\" \"" new-prefix "\""))))
                (str/replace t "{\"yaml\"" (str "{\"" mod "\" \"" new-prefix "\" \"yaml\""))
                t)
            ;; kernel-component-prefixes def
            t (if (or (= layer "lib") (str/includes? t "(def kernel-component-prefixes"))
                t
                (str/replace t "(def component-prefixes"
                             (str "(def kernel-component-prefixes\n"
                                  "  \"kernel module name -> namespace prefix of its Polylith component\"\n"
                                  "  {\"" mod "\" \"" new-prefix "\"})\n\n"
                                  "(def component-prefixes")))
            t (if (and (not= layer "lib") (str/includes? t "(def kernel-component-prefixes")
                       (not (str/includes? t (str "\"" mod "\" \"" new-prefix "\""))))
                (str/replace t "(def kernel-component-prefixes\n  \"kernel module name -> namespace prefix of its Polylith component\"\n  {"
                             (str "(def kernel-component-prefixes\n  \"kernel module name -> namespace prefix of its Polylith component\"\n  {\"" mod "\" \"" new-prefix "\" "))
                t)
            ;; module-of fallback
            t (if (str/includes? t "(when (contains? kernel-component-prefixes top)")
                t
                (str/replace t "(when (contains? libs top) [:lib top])"
                             "(or (when (contains? libs top) [:lib top])\n          (when (contains? kernel-component-prefixes top) [:kernel top]))"))
            ;; module-prefix kernel branch
            t (str/replace t ":kernel (str \"kimun.kernel.\" name \".\")"
                           ":kernel (or (get kernel-component-prefixes name) (str \"kimun.kernel.\" name \".\"))")
            ;; face-kernel-allowed + reader-conditional exemption for base
            t (if (= mod "base")
                (-> t
                    (str/replace "#{\"kimun.kernel.base.err\"}"
                                 (str "#{\"kimun.kernel.base.err\" \"kimun." comp ".interface.err\"}"))
                    (str/replace "(not= ns-name \"kimun.kernel.base.err\")"
                                 (str "(not (contains? #{\"kimun.kernel.base.err\" \"kimun." comp ".err\" \"kimun." comp ".interface.err\"} ns-name))")))
                t)]
        t))))

(defn update-check-coverage [layer mod comp]
  (edit-file "scripts/check_coverage.clj"
    (fn [t]
      (let [t (if (str/includes? t "kernel-components")
                t
                (str/replace t "(if-let [[_ component] (re-find #\"^kimun\\.yaml\\.\" ns-name)]\n          (str \"lib.\" component)\n          \"other\"))"
                             (str "(if-let [[_ component] (re-find #\"^kimun\\.([a-z0-9\\-]+)\\.\" ns-name)]\n"
                                  "          (cond (contains? kernel-components component) (str \"kernel.\" component)\n"
                                  "                (= component \"yaml\") (str \"lib.\" component)\n"
                                  "                :else \"other\")\n"
                                  "          \"other\"))")))
            t (if (and (= layer "lib")
                       (str/includes? t "(def lib-components")
                       (not (str/includes? t (str "\"" mod "\""))))
                (str/replace t "(def lib-components #{" (str "(def lib-components #{\"" mod "\" "))
                t)
            t (if (or (= layer "lib") (str/includes? t "(def kernel-components"))
                (let [entry (str "\"" mod "\"")]
                  (if (str/includes? t entry) t
                      (str/replace t "(def kernel-components #{" (str "(def kernel-components #{" entry " "))))
                (str/replace t "(defn- ring-of"
                             (str "(def kernel-components #{\"" mod "\"})\n\n(defn- ring-of")))]
        (when (and t (not (str/includes? t "kernel-components")))
          (println "WARNING check_coverage ring-of pattern not found"))
        t))))

(defn update-versions-clj [layer mod comp]
  (edit-file "scripts/versions.clj"
    (fn [t]
      (str/replace t (str "\"src/kimun/" layer "/" mod "/")
                   (str "\"components/" comp "/src/kimun/" comp "/")))))

;; ------------------------------------------------------------------- main

(defn files-under
  "All .ext files under dir, including directly under it (babashka **/ needs
   at least one directory level)."
  [dir ext]
  (sort (distinct (concat (map str (try (fs/glob dir (str "*." ext)) (catch Exception _ [])))
                          (map str (try (fs/glob dir (str "**/*." ext)) (catch Exception _ [])))))))


(defn interface-ns [comp sub] (str "kimun." comp ".interface." sub))
(defn impl-ns [comp sub] (str "kimun." comp "." sub))

(defn wrapper-form [kind impl-ns-str var]
  (let [doc (str "Delegates to `" impl-ns-str "/" var "`; see the component interface.")]
    (case kind
      :macro (str "(defmacro " var " \"" doc "\" [& args] `(impl/" var " ~@args))")
      :fn (str "(defn " var " \"" doc "\" [& args] (apply impl/" var " args))")
      ;; :value :protocol :record-class :multimethod :dynamic -> alias def
      (str "(def " var " \"" doc "\" impl/" var ")"))))

(declare generate-interfaces rewrite-file-text)

(defn module-rel
  "Path of file f relative to its module dir; a sibling file
   (<module>.cljc, e.g. kimun.lib.languages next to languages/) keeps
   its basename, so its sub-ns is the module name itself."
  [module-path f]
  (let [f (str/replace (str f) "\\" "/")]
    (if (str/starts-with? f (str module-path "/"))
      (subs f (inc (count module-path)))
      (str (last (str/split module-path #"/")) (subs f (count module-path))))))

(defn -main [& args]
  (let [module-path (first args)
        _ (when-not module-path (println "usage: bb scripts/poly_move.clj <module-path> [component-name]") (System/exit 2))
        segments (vec (str/split module-path #"/"))
        layer (nth segments (- (count segments) 2))
        default-comp (last segments)
        comp (or (second args) default-comp)
        ;; collision rule (explicit comp skips adjustment only when free)
        comp (if (and (fs/exists? (str "components/" comp))
                      (fs/exists? module-path))
               (if (fs/exists? (str "components/" comp "/src/kimun/" comp))
                 comp
                 (str layer "-" comp))
               comp)
        old-prefix (str/join "." (map #(str/replace % "_" "-") (if (= "src" (first segments)) (rest segments) segments)))
        test-module-path (str/replace module-path #"^src/" "test/")
        src-files (sort (distinct (concat (files-under module-path "cljc")
                                          (filter fs/exists? [(str module-path ".cljc")]))))
        test-files (sort (filter fs/exists?
                                 (concat (files-under test-module-path "cljc") (files-under test-module-path "clj")
                                         [(str test-module-path ".cljc") (str test-module-path ".clj")])))
        target-src (str "components/" comp "/src/kimun/" comp)
        target-test (str "components/" comp "/test/kimun/" comp)]
    (if (and (empty? src-files) (fs/exists? target-src))
      (do (println {:already-moved true :component comp :module module-path})
          ;; still run idempotent config updates
          (update-bb-edn comp) (update-deps-edn comp)
          (update-check-rings layer (last segments) comp (str old-prefix "."))
          (update-check-coverage layer (last segments) comp)
          (update-versions-clj layer (last segments) comp))
      (let [;; impl inventory: old-ns -> {:sub :kind :vars {var kind} :test? bool}
            inventory (into {}
                            (concat
                             (for [f src-files]
                               (let [rel (module-rel module-path f)
                                     sub (path->ns rel)
                                     forms (read-forms f)
                                     nsf (ns-form-of forms)]
                                 [(str (second nsf)) {:sub sub :vars (classify-vars forms) :test? false :file f}]))
                             (for [f test-files
                                   :let [forms (read-forms f) nsf (ns-form-of forms)]
                                   :when nsf
                                   :let [rel (module-rel test-module-path f)
                                         sub (path->ns rel)]]
                               [(str (second nsf)) {:sub sub :vars (classify-vars forms) :test? true :file f}])))
            old-ns-set (set (keys inventory))
            ;; usage scan over every candidate file (pre-move paths)
            candidates (sort (distinct
                              (concat (files-under "src" "cljc")
                                      (files-under "test" "cljc")
                                      (files-under "components" "cljc")
                                      (files-under "bases" "cljc")
                                      (files-under "scripts" "clj")
                                      (files-under "test/fixtures" "clj")
                                      (files-under "kimun/packages" "cljc")
                                      ["bb.edn"])))
            inside-paths [module-path test-module-path]
            external-use (reduce
                          (fn [acc f]
                            (if (or (contains? excluded-files f)
                                    (some #(under? f %) inside-paths))
                              acc
                              (let [used (usage-in-file f old-ns-set)]
                                (reduce (fn [a [oldns vars]]
                                          (update a oldns (fnil into #{}) vars))
                                        acc used))))
                          {} candidates)
            ;; ---- move files
            _ (doseq [f src-files]
                (let [rel (module-rel module-path f)]
                  (git-move! f (str target-src "/" rel))))
            _ (doseq [f test-files]
                (let [rel (module-rel test-module-path f)]
                  (git-move! f (str target-test "/" rel))))
            _ (do (fs/create-dirs (str "components/" comp "/resources"))
                  (let [keep (str "components/" comp "/resources/.keep")]
                    (when-not (fs/exists? keep) (spit keep "")))
                  (let [deps (str "components/" comp "/deps.edn")]
                    (when-not (fs/exists? deps)
                      (spit deps "{:paths [\"src\"]\n :deps {}\n :aliases {:test {:extra-paths [\"test\"]\n                   :extra-deps {}}}}\n"))))]
        (let [iface-result (generate-interfaces comp inventory external-use)
              mappings (sort-by (fn [[old _ _]] (- (count old)))
                                (for [[oldns info] inventory
                                      :let [in-ns (impl-ns comp (:sub info))
                                            out-ns (if (or (:test? info)
                                                           (not (contains? external-use oldns)))
                                                     in-ns
                                                     (interface-ns comp (:sub info)))]]
                                  [oldns in-ns out-ns]))
              ;; ---- rewrite all candidates (post-move paths)
              post-candidates (sort (distinct
                                     (concat (files-under "src" "cljc")
                                             (files-under "test" "cljc")
                                             (files-under "components" "cljc")
                                             (files-under "bases" "cljc")
                                             (files-under "scripts" "clj")
                                      (files-under "test/fixtures" "clj")
                                      (files-under "kimun/packages" "cljc")
                                             ["bb.edn"])))
              rewrite-stats (reduce
                             (fn [acc f]
                               (if (or (contains? excluded-files f)
                                       (str/includes? f "/interface/"))
                                 acc
                                 (let [inside (or (under? f (str "components/" comp))
                                                  (under? f target-src))
                                       text (slurp-safe f)]
                                   (if-not text acc
                                     (let [[new-text c s] (rewrite-file-text text mappings inside)]
                                       (when (not= text new-text) (spit f new-text))
                                       {:code (+ (:code acc) c) :string (+ (:string acc) s)
                                        :files (if (not= text new-text) (conj (:files acc) f) (:files acc))})))))
                             {:code 0 :string 0 :files []}
                             post-candidates)]
          ;; ---- config updates
          (update-bb-edn comp)
          (update-deps-edn comp)
          (update-check-rings layer (last segments) comp (str old-prefix "."))
          (update-check-coverage layer (last segments) comp)
          (update-versions-clj layer (last segments) comp)
          (println {:component comp
                    :module module-path
                    :moved-src (vec src-files)
                    :moved-test (vec test-files)
                    :interfaces (:summary iface-result)
                    :macros (:macros iface-result)
                    :dynamic-vars (:dynamic iface-result)
                    :value-aliases (:values iface-result)
                    :rewrites (:code rewrite-stats)
                    :code-string-rewrites (:string rewrite-stats)
                    :rewritten-files (:files rewrite-stats)}))))))

(defn generate-interfaces [comp inventory external-use]
  (let [summary (atom (sorted-map))
        macros (atom [])
        dynamics (atom [])
        values (atom [])]
    (doseq [[oldns vars] (sort-by key external-use)
            :let [info (get inventory oldns)]
            :when (and info (not (:test? info)))]
      (let [sub (:sub info)
            impl (impl-ns comp sub)
            ifns (interface-ns comp sub)
            path (str "components/" comp "/src/kimun/" comp "/interface/"
                      (str/replace (str/replace sub "-" "_") "." "/") ".cljc")
            classified (for [v (sort vars)
                             :when (contains? (:vars info) v)]
                         [v (get (:vars info) v)])
            unknown (for [v (sort vars) :when (not (contains? (:vars info) v))] v)]
        (when (seq unknown)
          (println "WARNING skipped phantom external vars for" oldns (pr-str (vec unknown)) "- quoted data identifiers, not impl vars"))
        (doseq [[v k] classified]
          (when (= k :macro) (swap! macros conj (str impl "/" v)))
          (when (= k :dynamic) (swap! dynamics conj (str impl "/" v)))
          (when (#{:value :protocol :record-class :multimethod} k)
            (swap! values conj (str impl "/" v ":" k))))
        (fs/create-dirs (fs/parent path))
        (spit path
              (str "(ns " ifns "\n"
                   "  \"Public interface of the `" comp "` component sub-namespace `" sub "`: delegating wrappers over `" impl "` for the vars used outside the component; callers require only this namespace.\"\n"
                   "  (:require [" impl " :as impl]))\n\n"
                   (str/join "\n\n"
                             (for [[v k] classified]
                               (wrapper-form k impl v)))
                   "\n"))
        (swap! summary assoc ifns (vec (for [[v k] classified] (str v ":" (name k)))))))
    {:summary @summary :macros (vec @macros) :dynamic (vec @dynamics) :values (vec @values)}))

(defn rewrite-file-text [text mappings inside?]
  (binding [*inside-flag* inside?]
    (rewrite-text text mappings)))


(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
