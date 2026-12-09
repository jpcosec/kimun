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
    'list-files 'read-file 'write-file! 'save-blocks! 'save-many! 'declare-add! 'decompose-doc 'fire-hook!
    'q 'd-q 'd-pull 'd-schema 'd-backend 'd-transact!
    'about 'about-path 'terms 'typed 'types 'plugins 'commands 'declaration-errors
    'scxml-machines 'scxml-current-state 'scxml-transition 'scxml-on-retract
    'scxml-undo 'scxml-check-change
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
  "Built-in `ref` and canonical prefixes reserved against `store-namespace`/`store-link`."
  #{"term" "at" "doc" "files" "generated" "prop" "rel" "view" "canon"})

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

(defn ex->decl-error
  "Normalizes exception `t` thrown while scanning/evaluating `file` into a
   structured finding `{:kind :file :line :message :data}`."
  [file ^Throwable t]
  (let [d (ex-data t)
        cause-d (when-let [c (.getCause t)] (ex-data c))
        eff-d (cond
                (and (:type d) (not= :sci/error (:type d))) d
                (:type cause-d) cause-d
                :else d)]
    {:kind (or (:type eff-d) :declare/error)
     :file (or (:file eff-d) file)
     :line (or (:line eff-d) (:line d) 0)
     :message (or (ex-message t) (str t))
     :data (or eff-d {})}))

(defn- cycle-member?
  "True when user context `start-c` is on a cycle in `deps-of`."
  [deps-of start-c]
  (loop [q (vec (get deps-of start-c))
         seen #{}]
    (when (seq q)
      (let [cur (peek q)
            q' (pop q)]
        (cond
          (= cur start-c) true
          (contains? seen cur) (recur q' seen)
          :else (recur (into q' (get deps-of cur)) (conj seen cur)))))))

(defn plan-tolerant-sources
  "Scans/parses `sources` (`[{:file :text}]`) using `(parse-fn text file)`,
   resolves `vocab.*` dependencies, isolates broken/duplicate/missing/cyclic
   entries without aborting healthy ones, and returns `{:scanned-ok :by-ctx
   :vocab :ordered-user :errors :broken-files}`."
  [sources parse-fn]
  (let [raw (reduce
             (fn [{:keys [scanned errs broken]} {:keys [file text] :as src}]
               (try
                 {:scanned (conj scanned (assoc src :info (parse-fn text file)))
                  :errs errs
                  :broken broken}
                 (catch Throwable t
                   {:scanned scanned
                    :errs (conj errs (ex->decl-error file t))
                    :broken (conj broken file)})))
             {:scanned [] :errs [] :broken #{}}
             sources)
        idx-by-file (into {} (map-indexed (fn [i s] [(:file s) i])) sources)
        dedup (reduce
               (fn [{:keys [by-ctx kept errs broken]} {:keys [file info] :as entry}]
                 (let [c (:context info)]
                   (if-let [other (get by-ctx c)]
                     {:by-ctx by-ctx
                      :kept kept
                      :errs (conj errs {:kind :declare/duplicate-context
                                        :file file
                                        :line (or (:line info) 0)
                                        :message (str file ":" (:line info) ": context `" c "` is also defined in " (:file other))
                                        :data {:file file :other (:file other) :context (str c)}})
                      :broken (conj broken file)}
                     {:by-ctx (assoc by-ctx c entry)
                      :kept (conj kept entry)
                      :errs errs
                      :broken broken})))
               {:by-ctx {} :kept [] :errs (:errs raw) :broken (:broken raw)}
               (:scanned raw))
        canon-needed? (some (fn [{:keys [text info]}]
                              (when-not (vocab-context? (:context info))
                                (:uses-canon? (scan-canon-usage text))))
                            (:kept dedup))
        seed-reqs (cond-> (into [] (mapcat #(map :context (get-in % [:info :requires]))) (:kept dedup))
                    canon-needed? (conj 'vocab.canon))
        vocab-loaded (loop [m (:by-ctx dedup)
                            q seed-reqs
                            errs (:errs dedup)
                            broken-ctx #{}]
                       (if (empty? q)
                         {:by-ctx m :errs errs :broken-ctx broken-ctx}
                         (let [req (peek q)
                               q' (pop q)]
                           (if (or (contains? m req) (contains? broken-ctx req))
                             (recur m q' errs broken-ctx)
                             (if-let [{:keys [file text]} (load-vocab-source req)]
                               (let [parsed (try {:ok (parse-fn text file)}
                                                 (catch Throwable t {:err (ex->decl-error file t)}))]
                                 (if-let [info (:ok parsed)]
                                   (recur (assoc m req {:file file :text text :info info})
                                          (into q' (map :context (:requires info)))
                                          errs
                                          broken-ctx)
                                   (recur m q' (conj errs (:err parsed)) (conj broken-ctx req))))
                               (recur m q' errs broken-ctx))))))
        all-by-ctx (:by-ctx vocab-loaded)
        vocab-by-ctx (into {} (filter #(vocab-context? (key %))) all-by-ctx)
        user-kept (vec (remove #(vocab-context? (get-in % [:info :context])) (:kept dedup)))
        init-user (into {} (map (fn [e] [(get-in e [:info :context]) e])) user-kept)
        isolated (loop [active init-user
                        broken-ctx (:broken-ctx vocab-loaded)
                        errs (:errs vocab-loaded)
                        broken-files (:broken dedup)]
                   (let [bad (keep (fn [[c {:keys [file info]}]]
                                     (when-let [{req-c :context :keys [line]}
                                                (first (remove #(or (contains? active (:context %))
                                                                    (contains? vocab-by-ctx (:context %)))
                                                               (:requires info)))]
                                       (let [dep-broken? (contains? broken-ctx req-c)]
                                         {:ctx c
                                          :file file
                                          :err (cond-> {:kind (if dep-broken?
                                                                :declare/blocked-by-dependency
                                                                :declare/unknown-context)
                                                        :file file
                                                        :line (or line 0)
                                                        :message (if dep-broken?
                                                                   (str file ":" line ": skipped because required context `" req-c "` failed to load")
                                                                   (str file ":" line ": required context `" req-c "` is not defined by any declaration file of this set"))
                                                        :data {:file file :context (str req-c)}}
                                                 dep-broken? (assoc :blocked-by (str req-c)))})))
                                   (sort-by #(get idx-by-file (:file (val %)) Integer/MAX_VALUE) active))]
                     (if (empty? bad)
                       {:active active :broken-ctx broken-ctx :errs errs :broken-files broken-files}
                       (recur (apply dissoc active (map :ctx bad))
                              (into broken-ctx (map :ctx) bad)
                              (into errs (map :err) bad)
                              (into broken-files (map :file) bad)))))
        active (:active isolated)
        deps-of (into {}
                      (for [[c {:keys [info]}] active]
                        [c (into #{}
                                 (comp (map :context) (filter #(contains? active %)))
                                 (:requires info))]))
        dependents (reduce (fn [m [c deps]]
                             (reduce (fn [acc dep] (update acc dep (fnil conj []) c)) m deps))
                           {}
                           deps-of)
        order-fn (fn [c] (get idx-by-file (get-in active [c :file]) Integer/MAX_VALUE))
        init-deg (into {} (for [[c deps] deps-of] [c (count deps)]))
        init-ready (vec (sort-by order-fn (for [[c deg] init-deg :when (zero? deg)] c)))
        ordered-ctxs (loop [q init-ready
                            deg init-deg
                            out []]
                       (if (empty? q)
                         out
                         (let [cur (first q)
                               rest-q (subvec q 1)
                               [deg' added] (reduce
                                             (fn [[d a] dep-c]
                                               (let [nd (dec (get d dep-c))]
                                                 [(assoc d dep-c nd) (if (zero? nd) (conj a dep-c) a)]))
                                             [deg []]
                                             (get dependents cur))]
                           (recur (vec (sort-by order-fn (concat rest-q added)))
                                  deg'
                                  (conj out cur)))))
        ordered-set (set ordered-ctxs)
        cycle-leftovers (->> (keys active)
                             (remove ordered-set)
                             (sort-by order-fn))
        cycle-errs (mapv (fn [c]
                           (let [{:keys [file info]} (get active c)
                                 cy? (cycle-member? deps-of c)]
                             (cond-> {:kind (if cy? :declare/require-cycle :declare/blocked-by-dependency)
                                      :file file
                                      :line (or (:line info) 0)
                                      :message (if cy?
                                                 (str file ":" (:line info) ": contexts require each other in a cycle involving `" c "`")
                                                 (str file ":" (:line info) ": skipped because dependency cycle blocks `" c "`"))
                                      :data {:file file :context (str c)}}
                               (not cy?) (assoc :blocked-by (str (first (get deps-of c)))))))
                         cycle-leftovers)
        final-active (apply dissoc active cycle-leftovers)
        healthy-user (mapv #(get final-active %) ordered-ctxs)
        vocab-vec (->> (vals vocab-by-ctx) (sort-by #(str (get-in % [:info :context]))) vec)]
    {:scanned-ok healthy-user
     :by-ctx (merge vocab-by-ctx final-active)
     :vocab vocab-vec
     :ordered-user healthy-user
     :errors (into (:errs isolated) cycle-errs)
     :broken-files (into (:broken-files isolated) (map #(get-in active [% :file])) cycle-leftovers)}))
