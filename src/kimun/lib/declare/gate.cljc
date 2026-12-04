(ns kimun.lib.declare.gate
  "Shared Ring 1 constants, vocabulary loading, canonical scanning, and SHACL shape
   key helpers unified across `kimun.lib.declare.declare` and `kimun.lib.session.session`."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.kernel.base.err :as err]
            [kimun.kernel.graph.literal :as literal]
            [sci.core :as sci]))

(def denied-symbols
  "Host-escaping symbols denied in SCI declaration and session contexts."
  '[slurp spit load-file load-string require use import])

(def vocabulary-symbols
  "DSL symbols bound in every declaration/session context and never exported as helpers."
  #{'relation 'def-relation 'assert-prop 'at 'files 'generated 'reading
    'store-namespace 'store-link 'shape-violations
    'def-type 'type-of 'def-plugin 'def-command 'def-view 'def-projection 'def-hook 'views 'projections
    'projection-rules 'projection-report 'write-projection! 'pkg-check 'pkg-new!
    'q 'd-q 'd-pull 'd-schema 'd-backend 'd-transact!
    'about 'about-path 'terms 'typed 'types 'plugins 'commands
    'relations 'summary 'help})

(def no-local-macro-syms
  "DSL definition heads and Clojure special forms that must not be shadowed by a
   local relation macro."
  #{'relation 'def-relation 'assert-prop 'store-namespace 'store-link 'def-projection
    'def 'do 'if 'let 'fn 'quote 'var 'recur 'loop 'throw 'try 'catch 'finally 'new '. 'set! 'defmacro 'defn 'let* 'fn* 'loop* 'ns})

(def builtin-relations
  "Kernel built-in relations accepted without local or imported declaration."
  #{"isa" "action/accepted" "action/dismissed" "vocab.rdf/type" "vocab.rdfs/subClassOf"})

(def canonical-relations
  "Canonical relation local names exposed directly by `vocab.canon`."
  #{"creator" "contributor" "publisher" "title" "description" "created"
    "modified" "identifier" "subject" "license" "label" "comment"})

(def canonical-classes
  "Canonical class local names exposed directly by `vocab.canon`."
  #{"Person" "Organization" "Agent" "Document"})

(def canonical-names
  "All 16 canonical names in `vocab.canon` usable unqualified in declarations."
  (into canonical-relations canonical-classes))

(def fixed-reserved-store-namespaces
  "Built-in `ref` and canonical prefixes reserved against `store-namespace`/`store-link`,
   plus `st` and `se`, the heads of the two address spaces of sldb's grammar
   (`kimun.kernel.base.ref/address-spaces`): a store named `st` would make
   `st:st/Model` read as two different things."
  #{"term" "at" "doc" "files" "generated" "prop" "rel" "view" "canon" "st" "se"})

(defn vocab-context?
  "True when context symbol `ctx-sym` belongs to the compiled vocabulary namespace `vocab.*`."
  [ctx-sym]
  (str/starts-with? (str ctx-sym) "vocab."))

(defn load-vocab-source
  "Reads a compiled `vocab.<p>` file from classpath resources `kimun/vocab/<p>.clj`, or nil."
  [ctx-sym]
  (when (vocab-context? ctx-sym)
    (let [prefix (subs (str ctx-sym) 6)
          path (str "kimun/vocab/" prefix ".clj")]
      (when-let [url (io/resource path)]
        {:file (str "resources/" path) :text (slurp url)}))))

(defn vocab-prefixes-set
  "Set of compiled vocabulary prefix strings loaded from `kimun/vocab/sources.edn`."
  []
  (if-let [u (io/resource "kimun/vocab/sources.edn")]
    (into #{} (map name) (keys (edn/read-string (slurp u))))
    #{}))

(defn check-store-ns-args
  "Validates `(store-namespace prefix {:iri iri})` and `(store-link prefix {:iri iri})`."
  [line prefix opts]
  (let [p (cond (symbol? prefix) (when (nil? (namespace prefix)) (str prefix))
                (string? prefix) prefix
                :else nil)
        iri (when (map? opts) (:iri opts))]
    (when-not (and (string? p) (re-matches #"^[a-z][a-z0-9-]*$" p))
      (err/raise :declare/bad-arg
                 (str "store namespace prefix must match ^[a-z][a-z0-9-]*$, got " (pr-str prefix))
                 {:prefix (pr-str prefix) :line line}))
    (when (or (contains? fixed-reserved-store-namespaces p)
              (contains? (vocab-prefixes-set) p))
      (err/raise :declare/reserved-namespace
                 (str "store namespace prefix `" p "` is reserved")
                 {:prefix p :line line}))
    (when-not (and (map? opts)
                   (string? iri)
                   (not (str/blank? iri))
                   (re-matches #"^[A-Za-z][A-Za-z0-9+.-]*:[^\s]+$" iri))
      (err/raise :declare/bad-arg
                 (str "store namespace `" p "` requires {:iri \"<absolute IRI>\"}, got " (pr-str opts))
                 {:prefix p :opts (pr-str opts) :line line}))
    [p iri]))

(defn scan-canon-usage
  "Scans non-ns forms of `text` for local `relation`/`def-type` declarations
   (reporting `:shadowed` canonical names) and unqualified uses of canonical
   names (`:uses-canon?` and `:active-canon`)."
  [text]
  (let [scan-ctx (sci/init {:readers literal/tag-reader})
        rdr (sci/reader (str text))
        eof (Object.)
        forms (loop [out []]
                (let [f (try (sci/parse-next scan-ctx rdr {:eof eof})
                             (catch Exception _ eof))]
                  (if (identical? f eof) out (recur (conj out f)))))
        body (remove #(and (seq? %) (= 'ns (first %))) forms)
        local-decls (into #{}
                          (for [f body
                                :when (and (seq? f)
                                           (contains? #{'relation 'def-relation 'def-type} (first f))
                                           (symbol? (second f))
                                           (nil? (namespace (second f))))]
                            (name (second f))))
        local-defs (into local-decls
                         (for [f body
                               :when (and (seq? f)
                                          (contains? #{'def 'defn 'defmacro} (first f))
                                          (symbol? (second f))
                                          (nil? (namespace (second f))))]
                           (name (second f))))
        shadowed (vec (sort (filter canonical-names local-decls)))
        active-canon (into #{} (remove local-defs) canonical-names)
        strip-head (fn [f]
                     (if (and (seq? f) (contains? #{'relation 'def-relation 'def-type 'def 'defn 'defmacro 'store-namespace 'store-link} (first f)))
                       (drop 2 f)
                       f))
        bare-syms (into #{}
                        (for [form body
                              x (tree-seq coll? seq (strip-head form))
                              :when (and (symbol? x) (nil? (namespace x)))]
                          (name x)))]
    {:shadowed shadowed
     :active-canon active-canon
     :uses-canon? (boolean (some active-canon bare-syms))}))

(defn sha256-hex20
  "First 20 lowercase hex chars of SHA-256 of UTF-8 string `s`."
  [s]
  (let [md (java.security.MessageDigest/getInstance "SHA-256")
        bs (.digest md (.getBytes (str s) "UTF-8"))]
    (apply str (map #(format "%02x" (bit-and % 0xff)) (take 10 bs)))))

(defn expand-shape-key
  "Resolves a key in `(sh/NodeShape S spec-map)` to a SHACL relation name string."
  [aliases k]
  (cond
    (keyword? k) (str (or (when-let [ns (namespace k)] (or (get aliases ns) ns)) "vocab.sh") "/" (name k))
    (symbol? k) (let [ns (namespace k)]
                  (if ns
                    (str (or (get aliases ns) ns) "/" (name k))
                    (str "vocab.sh/" (name k))))
    :else (str k)))
