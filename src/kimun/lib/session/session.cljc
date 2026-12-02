(ns kimun.lib.session.session
  "Stateful Ring 2 live Kernel REPL session powered by `sci.core` and
   `kimun.kernel.graph.db`. Evaluates S-expressions inside a namespace-pinned,
   sandboxed `sci` context with full Clojure (`defn`, `def`, `let`, `for`,
   `map`, `filter`) plus live DB/REPL forms (`def-relation`, `relation`,
   `assert-prop`, `def-type`, `type-of`, `def-plugin`, `def-command`,
   `def-hook`, `at`,
   `files`, `q`, `about`, `about-path`, `terms`, `typed`, `types`, `plugins`,
   `commands`, `relations`, `summary`, `help`), loads governed sources, and
   dispatches dynamic plugin commands."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.kernel.ports.datalevin :as datalevin]
            [kimun.kernel.ports.default :as host-default]
            [kimun.kernel.query.datalog :as datalog]
            [kimun.kernel.action.hooks :as hooks]
            [kimun.kernel.graph.db :as db]
            [kimun.kernel.graph.hierarchy :as hierarchy]
            [kimun.kernel.graph.literal :as literal]
            [kimun.kernel.base.err :as err]
            [kimun.lib.session.repl :as repl]
            [kimun.kernel.graph.types :as types]
            [sci.core :as sci]))

(def ^:private denied-symbols
  "Host-escaping symbols denied in session SCI contexts."
  '[slurp spit load-file load-string require use import])

(def ^:private vocab-symbols
  "Session DSL symbols excluded when exporting helper functions between sources."
  #{'def-relation 'relation 'assert-prop 'at 'files 'generated 'reading
    'store-namespace 'store-link 'shape-violations
    'def-type 'type-of 'def-plugin 'def-command 'def-view 'def-hook 'views
    'q 'd-q 'd-pull 'd-schema 'd-backend 'd-transact!
    'about 'about-path 'terms 'typed 'types 'plugins 'commands
    'relations 'summary 'help})

(def ^:dynamic *shape-violations-fn*
  "Dynamic callback bound by the SDK hook executor to evaluate
   `(shape-violations ctx shape-name)` against the pending write."
  nil)

(def ^:private canonical-relations
  "Canonical relation local names exposed directly by `vocab.canon`."
  #{"creator" "contributor" "publisher" "title" "description" "created"
    "modified" "identifier" "subject" "license" "label" "comment"})

(def ^:private canonical-classes
  "Canonical class local names exposed directly by `vocab.canon`."
  #{"Person" "Organization" "Agent" "Document"})

(def ^:private canonical-names
  "All 16 canonical names in `vocab.canon` usable unqualified in declarations."
  (into canonical-relations canonical-classes))

(def ^:private fixed-reserved-store-namespaces
  "Built-in `ref` and canonical prefixes reserved against `store-namespace`/`store-link`."
  #{"term" "at" "doc" "files" "generated" "prop" "rel" "view" "canon"})

(defn- vocab-prefixes-set
  "Set of compiled vocabulary prefix strings loaded from `kimun/vocab/sources.edn`."
  []
  (if-let [u (io/resource "kimun/vocab/sources.edn")]
    (into #{} (map name) (keys (edn/read-string (slurp u))))
    #{}))

(defn- check-store-ns-args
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

(defn- regex-escape
  "Escapes regex metacharacter `c`."
  [c]
  (if (contains? #{\\ \. \[ \] \{ \} \( \) \* \+ \? \^ \$ \|} c)
    (str "\\" c)
    (str c)))

(defn- clean-path
  "Normalizes path `p` by replacing backslashes and stripping leading `./`."
  [p]
  (-> (str p)
      (str/replace "\\" "/")
      (str/replace #"^(\./)+" "")))

(defn- match-glob?
  "Matches normalized file path `path` against glob `pattern` (`*`, `**`, `?`)."
  [pattern path]
  (let [pat (clean-path pattern)
        p (clean-path path)
        cs (vec pat)
        n (count cs)
        rx (loop [i 0 out []]
             (if (>= i n)
               (re-pattern (str "\\A" (apply str out) "\\z"))
               (let [c (nth cs i)]
                 (cond
                   (and (= c \*) (< (inc i) n) (= \* (nth cs (inc i))))
                   (if (and (< (+ i 2) n) (= \/ (nth cs (+ i 2))))
                     (recur (+ i 3) (conj out "(?:.*/)?"))
                     (recur (+ i 2) (conj out ".*")))

                   (= c \*)
                   (recur (inc i) (conj out "[^/]*"))

                   (= c \?)
                   (recur (inc i) (conj out "[^/]"))

                   :else
                   (recur (inc i) (conj out (regex-escape c)))))))]
    (boolean (re-matches rx p))))

(defn- name-str
  "Converts string, symbol, or keyword `x` into a non-blank string."
  [x label]
  (let [s (cond
            (string? x)  x
            (symbol? x)  (str x)
            (keyword? x) (if-let [ns-part (namespace x)]
                           (str ns-part "/" (name x))
                           (name x))
            :else        nil)]
    (when-not (and (string? s) (not (str/blank? s)))
      (err/raise :session/invalid-arg
                 (str label " must be a non-blank name, got " (pr-str x))
                 {:label label :value x}))
    s))

(def ^:private no-local-macro-syms
  "DSL definition heads and Clojure special forms that must not be shadowed by a
   local relation macro (other SDK/user names like `anchors` still get their macro)."
  #{'relation 'def-relation 'assert-prop
    'def 'do 'if 'let 'fn 'quote 'var 'recur 'loop 'throw 'try 'catch 'finally 'new '. 'set! 'defmacro 'defn 'let* 'fn* 'loop* 'ns})

(defn- node-of
  "Converts evaluated argument `v` into a canonical DB node, raising
   `:session/bad-node` if invalid."
  [v]
  (let [v' (if (map? v) (with-meta v nil) v)]
    (cond
      (symbol? v') (let [s (str v')]
                     (if (and (nil? (namespace v')) (str/starts-with? s "prop:") (< 5 (count s)))
                       {:proposition (subs s 5)}
                       {:term s}))
      (and (map? v') (string? (:id v')) (contains? v' :r) (contains? v' :a) (contains? v' :b))
      {:proposition (:id v')}
      (vector? v') (mapv node-of v')
      (not= :unknown (types/node-kind v')) v'
      :else
      (err/raise :session/bad-node
                 (str "argument must be a term, tagged node, vector of nodes, proposition, or scalar literal; got " (pr-str v))
                 {:value v}))))

(defn- arg-form
  "Quotes bare symbols unless bound in `&env` or as a non-macro var in `target-ns`,
   resolves `:as` context aliases, local relation macros, and active
   `vocab.canon` names, and walks vectors recursively."
  ([target-ns referred-helpers reserved-syms env resolver arg]
   (arg-form target-ns referred-helpers reserved-syms {} #{} nil env resolver arg))
  ([target-ns referred-helpers reserved-syms aliases env resolver arg]
   (arg-form target-ns referred-helpers reserved-syms aliases #{} nil env resolver arg))
  ([target-ns referred-helpers reserved-syms aliases active-canon env resolver arg]
   (arg-form target-ns referred-helpers reserved-syms aliases active-canon nil env resolver arg))
  ([target-ns referred-helpers reserved-syms aliases active-canon db-rels env resolver arg]
   (cond
     (vector? arg)
     (mapv #(arg-form target-ns referred-helpers reserved-syms aliases active-canon db-rels env resolver %) arg)

     (symbol? arg)
     (if-let [target-ctx (some-> (namespace arg) aliases)]
       (list 'quote (symbol (str target-ctx) (name arg)))
       (let [v (when-not (contains? env arg) (resolver arg))
             user-var? (and v
                            (not (:macro (meta v)))
                            (not (contains? reserved-syms arg))
                            (or (= target-ns (some-> v meta :ns str symbol))
                                (contains? referred-helpers arg)))
             rel-ctx (when (and (nil? (namespace arg))
                                (not (contains? env arg))
                                (not (contains? reserved-syms arg))
                                db-rels)
                       (or (let [vns (some-> v meta :ns str)]
                             (when (and v (:macro (meta v)) vns
                                        (get db-rels (str vns "/" (name arg))))
                               vns))
                           (when (get db-rels (str target-ns "/" (name arg)))
                             (str target-ns))))]
         (cond
           (or (contains? env arg) user-var?) arg
           rel-ctx (list 'quote (symbol rel-ctx (name arg)))
           (and (nil? (namespace arg)) (contains? active-canon (name arg)))
           (list 'quote (symbol "vocab.canon" (name arg)))
           :else (list 'quote arg))))

     :else arg)))

(defn- sha256-hex20
  "First 20 lowercase hex chars of UTF-8 string `s`."
  [s]
  (let [md (java.security.MessageDigest/getInstance "SHA-256")
        bs (.digest md (.getBytes (str s) "UTF-8"))]
    (apply str (map #(format "%02x" (bit-and % 0xff)) (take 10 bs)))))

(defn- expand-shape-key
  "Resolves a key in `(sh/NodeShape S spec-map)` to a SHACL relation name."
  [aliases k]
  (cond
    (keyword? k) (str (or (when-let [ns (namespace k)] (or (get aliases ns) ns)) "vocab.sh") "/" (name k))
    (symbol? k) (let [ns (namespace k)]
                  (if ns
                    (str (or (get aliases ns) ns) "/" (name k))
                    (str "vocab.sh/" (name k))))
    :else (str k)))

(defn- expand-shape-val
  "Macro-expands one value inside `(sh/NodeShape ...)` recursively."
  [target-ns referred-helpers reserved-syms aliases active-canon db-rels env resolver v]
  (cond
    (map? v)
    {:kimun/shape-map
     (mapv (fn [[mk mv]]
             [(expand-shape-key aliases mk)
              (expand-shape-val target-ns referred-helpers reserved-syms aliases active-canon db-rels env resolver mv)])
           v)}

    (and (vector? v) (seq v) (every? map? v))
    (mapv #(expand-shape-val target-ns referred-helpers reserved-syms aliases active-canon db-rels env resolver %) v)

    (vector? v)
    (mapv #(expand-shape-val target-ns referred-helpers reserved-syms aliases active-canon db-rels env resolver %) v)

    (symbol? v)
    (if (contains? #{"kimun" "vocab.kimun"} (namespace v))
      (list 'quote {:term (str "urn:kimun:vocab:" (name v)) :iri true})
      (arg-form target-ns referred-helpers reserved-syms aliases active-canon db-rels env resolver v))

    :else v))

(defn- name-arg-form
  "Like `arg-form`, but for vocabulary name positions so a `defn` with the
   same symbol name does not evaluate to a function object instead of the name.
   Resolves active `vocab.canon` names when `resolve-canon?` is true."
  ([target-ns referred-helpers reserved-syms env resolver arg]
   (name-arg-form target-ns referred-helpers reserved-syms {} #{} false env resolver arg))
  ([target-ns referred-helpers reserved-syms aliases env resolver arg]
   (name-arg-form target-ns referred-helpers reserved-syms aliases #{} false env resolver arg))
  ([target-ns referred-helpers reserved-syms aliases active-canon resolve-canon? env resolver arg]
   (if (symbol? arg)
     (if-let [target-ctx (some-> (namespace arg) aliases)]
       (list 'quote (symbol (str target-ctx) (name arg)))
       (let [v (when-not (contains? env arg) (resolver arg))
             non-fn-user-var? (and v
                                   (not (:macro (meta v)))
                                   (not (contains? reserved-syms arg))
                                   (not (fn? @v))
                                   (or (= target-ns (some-> v meta :ns str symbol))
                                       (contains? referred-helpers arg)))]
         (cond
           (or (contains? env arg) non-fn-user-var?) arg
           (and resolve-canon? (nil? (namespace arg)) (contains? active-canon (name arg)))
           (list 'quote (symbol "vocab.canon" (name arg)))
           :else (list 'quote arg))))
     arg)))

(defn- split-cmd
  "Splits `plugin/cmd` string, defaulting plugin to `default-plugin` when unqualified."
  [default-plugin s]
  (if-let [idx (str/index-of s "/")]
    [(subs s 0 idx) (subs s (inc idx))]
    [(str default-plugin) s]))

(defn- sync-datalevin!
  "Translates kernel `db` into Datomic tx-data under `host` and transacts it into
   Datalevin `conn`; returns the number of tx items."
  [host conn db]
  (let [tx (datalog/db->tx-data host db)]
    (datalevin/transact! conn tx)
    (count tx)))

(defn- transact-one!
  "Applies `op` to `:db` inside `state` atom under `host`, syncing attached
   Datalevin connection when present."
  [state host op]
  (let [{:keys [db datalevin-conn]} (swap! state update :db #(db/transact % host [op]))]
    (when datalevin-conn
      (sync-datalevin! host datalevin-conn db))
    db))

(defn- last-prop-of
  "Fetches the proposition just asserted or deduplicated in `db`."
  [db prev-count r a b ctx]
  (if (> (count (:propositions db)) prev-count)
    (peek (:propositions db))
    (first (filter #(and (= (:r %) r)
                         (= (:a %) a)
                         (= (:b %) b)
                         (= (:context %) ctx))
                   (:propositions db)))))

(defn- form-by
  "The author `:by` in the metadata of `form` (`^{:by \"jp\"} (r a b)`): a string or
   nil; anything else raises `:session/invalid-arg`."
  [form]
  (let [by (:by (meta form))]
    (when-not (or (nil? by) (string? by))
      (err/raise :session/invalid-arg (str "the :by of a declaration must be a string, got " (pr-str by))
                 {:by (pr-str by) :line (:line (meta form))}))
    by))

(defn- quote-hook-when
  "The spec form of a `def-hook` with its `:when` quoted when it is a literal
   Datalog vector or map, so `?vars` are not evaluated; any other form as is."
  [spec-form]
  (if (and (map? spec-form)
           (or (vector? (:when spec-form)) (map? (:when spec-form))))
    (assoc spec-form :when (list 'quote (:when spec-form)))
    spec-form))

(defn- session-impl-fns
  "Builds the `kimun.session.impl` runtime functions bound to `state`, `host`,
   and dynamic `*ctx*`, `*at*`, `*aliases*`, `*ns-meta*`, and `*canon*` atoms."
  ([state host active-ctx active-at qualify-rel? extra-syms allow-writes?]
   (session-impl-fns state host active-ctx active-at (atom {}) (atom {}) (atom #{}) qualify-rel? extra-syms allow-writes?))
  ([state host active-ctx active-at active-aliases active-ns-meta active-canon qualify-rel? extra-syms allow-writes?]
   (let [reserved-syms (into vocab-symbols extra-syms)
         ensure-writable! (fn []
                            (when-not allow-writes?
                              (err/raise :eval/read-only
                                         "expression attempted to mutate the DB in --read-only mode"
                                         {})))
         ctx-now (fn [] @active-ctx)
         ns-how (fn [] (or (:how @active-ns-meta) :declared))
         ns-by (fn [by] (or by (:by @active-ns-meta)))
         at-now (fn [line]
                  (let [base @active-at]
                    (cond
                      (and base (pos-int? line)) (assoc base :line line)
                      base base
                      :else nil)))
         assert-fn
         (fn [line r a b & [by]]
           (ensure-writable!)
           (let [r-raw (name-str r "relation")
                 ctx-str (ctx-now)
                 r-str (if (and qualify-rel? ctx-str (not (str/includes? r-raw "/")))
                         (let [q (str ctx-str "/" r-raw)]
                           (if (contains? (db/relations (:db @state)) q) q r-raw))
                         r-raw)
                 a' (node-of a)
                 b' (node-of b)
                 prev-n (count (:propositions (:db @state)))
                 db' (transact-one! state host
                                    {:op :assert :r r-str :a a' :b b'
                                     :context ctx-str :at (at-now line) :how (ns-how) :by (ns-by by)})
                 p (last-prop-of db' prev-n r-str a' b' ctx-str)]
             (with-meta p {::proposition true})))
         def-rel-fn
         (fn [line r doc & [opts by]]
           (ensure-writable!)
           (let [r-str (name-str r "relation")
                 ctx-str (ctx-now)
                 rel-ctx (when qualify-rel? ctx-str)
                 qname (if (and rel-ctx (not (str/includes? r-str "/")))
                         (str rel-ctx "/" r-str)
                         r-str)
                 _ (when (and (some? opts) (not (map? opts)))
                     (err/raise :session/invalid-arg
                                (str "the options of relation `" r-str "` must be a map, got " (pr-str opts))
                                {:relation r-str :line line}))
                 kind (or (:kind opts) :property)
                 db' (transact-one! state host
                                    {:op :def-relation :relation r-str :doc doc :kind kind
                                     :context rel-ctx :at (at-now line) :how (ns-how) :by (ns-by by)})]
             (get-in db' [:relations qname])))
         def-type-fn
         (fn [line nm spec & [by]]
           (ensure-writable!)
           (let [k (name-str nm "type name")
                 db' (transact-one! state host
                                    {:op :def-type :name k :spec spec
                                     :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})]
             (get-in db' [:types k])))
         type-of-fn
         (fn [line target type-nm & [by]]
           (ensure-writable!)
           (let [t-node (node-of target)
                 type-str (name-str type-nm "type name")
                 ctx-str (ctx-now)
                 prev-n (count (:propositions (:db @state)))
                 db' (transact-one! state host
                                    {:op :bind-type :target t-node :type type-str
                                     :context ctx-str :at (at-now line) :how (ns-how) :by (ns-by by)})
                 p (last-prop-of db' prev-n "isa" t-node {:term type-str} ctx-str)]
             (with-meta p {::proposition true})))
         def-view-fn
         (fn [line nm doc spec & [by]]
           (ensure-writable!)
           (let [k (name-str nm "view name")
                 db' (transact-one! state host
                                    {:op :def-view :name k :doc doc :spec spec
                                     :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})]
             (get-in db' [:views k])))
         def-plugin-fn
         (fn [line nm spec & [by]]
           (ensure-writable!)
           (let [k (name-str nm "plugin name")
                 db' (transact-one! state host
                                    {:op :def-plugin :name k :spec spec
                                     :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})]
             (get-in db' [:plugins k])))
         def-hook-fn
         (fn [line nm doc spec & [by]]
           (ensure-writable!)
           (let [k (name-str nm "hook name")
                 db' (transact-one! state host
                                    {:op :def-hook :name k :doc doc :spec spec
                                     :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})]
             (swap! state assoc-in [:hook-fns k] (:run spec))
             (get-in db' [:hooks k])))
         def-cmd-fn
         (fn [line args & [by]]
           (ensure-writable!)
           (let [ctx-str (or (ctx-now) "default")
                 [p-str c-str spec handler]
                 (case (count args)
                   2 (let [[t sp] args
                           t-str (name-str t "command name")
                           [p c] (split-cmd ctx-str t-str)]
                       [p c sp (:handler sp)])
                   3 (let [[a b c] args]
                       (if (map? b)
                         (let [t-str (name-str a "command name")
                               [p cmd] (split-cmd ctx-str t-str)]
                           [p cmd b (or c (:handler b))])
                         [(name-str a "plugin name")
                          (name-str b "command name")
                          c
                          (:handler c)]))
                   4 (let [[p c sp h] args]
                       [(name-str p "plugin name")
                        (name-str c "command name")
                        sp
                        (or h (:handler sp))])
                   (err/raise :session/arity
                              (str "`def-command` takes 2 to 4 arguments, got " (count args))
                              {:arity (count args)}))]
             (when (and (some? handler) (not (fn? handler)))
               (err/raise :session/invalid-arg
                          (str "`def-command` handler must be a function, got " (pr-str handler))
                          {:plugin p-str :name c-str}))
             (let [db' (transact-one! state host
                                      {:op :def-command :plugin p-str :name c-str
                                       :spec spec :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})
                   cmd-key (str p-str "/" c-str)]
               (when handler
                 (swap! state assoc-in [:handlers cmd-key] handler))
               (get-in db' [:commands cmd-key]))))
         expand-rel
         (fn [ns-sym referred-helpers r form env args resolver]
           (let [line (or (:line (meta form)) 0)
                 rels (:relations (:db @state))]
             (when-not (= 2 (count args))
               (err/raise :session/arity
                          (str "relation `" r "` takes 2 arguments, got " (count args))
                          {:relation (str r) :arity (count args) :line line}))
             (let [[a b] (map #(arg-form ns-sym referred-helpers reserved-syms @active-aliases @active-canon rels env resolver %) args)]
               (list 'kimun.session.impl/assert line (list 'quote r) a b (form-by form)))))
         expand-def-rel
         (fn [ns-sym referred-helpers form env args resolver]
           (let [line (or (:line (meta form)) 0)]
             (when-not (<= 2 (count args) 3)
               (err/raise :session/arity
                          (str "`def-relation` takes 2 or 3 arguments (name, docstring, optional {:kind ...}), got " (count args))
                          {:arity (count args) :line line}))
             (let [[r doc opts] args]
               (if (and (symbol? r) (nil? (namespace r)) (not (contains? env r)))
                 (let [qname (if qualify-rel? (symbol (str ns-sym) (str r)) r)
                       def-call (list 'kimun.session.impl/def-relation line (list 'quote r) doc opts (form-by form))]
                   (if (contains? no-local-macro-syms r)
                     def-call
                     (list 'do
                           (list 'let ['res def-call]
                                 (list 'defmacro r '[& args]
                                       (list 'kimun.session.impl/expand-rel (list 'quote ns-sym) (list 'quote referred-helpers) (list 'quote qname) '&form '&env 'args 'resolve))
                                 'res))))
                 (list 'kimun.session.impl/def-relation
                       line
                       (arg-form ns-sym referred-helpers reserved-syms @active-aliases env resolver r)
                       doc
                       opts
                       (form-by form))))))
         expand-assert
         (fn [ns-sym referred-helpers form env args resolver]
           (let [line (or (:line (meta form)) 0)]
             (when-not (= 3 (count args))
               (err/raise :session/arity
                          (str "`assert-prop` takes 3 arguments (r a b), got " (count args))
                          {:arity (count args) :line line}))
             (let [[r a b] args
                   r' (cond
                        (and (symbol? r) (namespace r) (get @active-aliases (namespace r)))
                        (list 'quote (symbol (str (get @active-aliases (namespace r))) (name r)))

                        (and (symbol? r)
                             (not (contains? env r))
                             (let [v (resolver r)]
                               (or (nil? v) (:macro (meta v)))))
                        (list 'quote r)

                        :else r)]
               (list 'kimun.session.impl/assert
                     line
                     r'
                     (arg-form ns-sym referred-helpers reserved-syms @active-aliases @active-canon (:relations (:db @state)) env resolver a)
                     (arg-form ns-sym referred-helpers reserved-syms @active-aliases @active-canon (:relations (:db @state)) env resolver b)
                     (form-by form)))))
         expand-def-type
         (fn [ns-sym referred-helpers form env args resolver]
           (let [line (or (:line (meta form)) 0)]
             (when-not (= 2 (count args))
               (err/raise :session/arity "`def-type` takes 2 arguments (name spec)" {:arity (count args) :line line}))
             (list 'kimun.session.impl/def-type
                   line
                   (name-arg-form ns-sym referred-helpers reserved-syms @active-aliases env resolver (first args))
                   (second args)
                   (form-by form))))
         expand-type-of
         (fn [ns-sym referred-helpers form env args resolver]
           (let [line (or (:line (meta form)) 0)]
             (when-not (= 2 (count args))
               (err/raise :session/arity "`type-of` takes 2 arguments (target type-name)" {:arity (count args) :line line}))
             (list 'kimun.session.impl/type-of
                   line
                   (arg-form ns-sym referred-helpers reserved-syms @active-aliases @active-canon (:relations (:db @state)) env resolver (first args))
                   (name-arg-form ns-sym referred-helpers reserved-syms @active-aliases @active-canon true env resolver (second args))
                   (form-by form))))
         store-ns-fn
         (fn [op line prefix opts & [by]]
           (ensure-writable!)
           (let [[p iri] (check-store-ns-args line prefix opts)]
             (transact-one! state host
                            {:op op :prefix p :iri iri
                             :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})))
         emit-shape-kv!
         (fn emit-shape-kv! [line by subj salt [pred-str v]]
           (cond
             (and (map? v) (contains? v :kimun/shape-map))
             (let [b {:term (str "_" (sha256-hex20 (str salt "\n" pred-str "\n" (pr-str v))))}]
               (assert-fn line pred-str subj b by)
               (doseq [[i pair] (map-indexed vector (:kimun/shape-map v))]
                 (emit-shape-kv! line by b (str salt "/" i) pair)))

             (and (vector? v) (seq v) (every? #(and (map? %) (contains? % :kimun/shape-map)) v))
             (doseq [[i m] (map-indexed vector v)
                     :let [b {:term (str "_" (sha256-hex20 (str salt "\n" pred-str "\n" i "\n" (pr-str m))))}]]
               (assert-fn line pred-str subj b by)
               (doseq [[j pair] (map-indexed vector (:kimun/shape-map m))]
                 (emit-shape-kv! line by b (str salt "/" i "/" j) pair)))

             :else
             (assert-fn line pred-str subj v by)))
         node-shape-fn
         (fn [line shape-val kvs & [by]]
           (ensure-writable!)
           (let [s-node (node-of shape-val)
                 root-p (assert-fn line "vocab.rdf/type" s-node {:term "vocab.sh/NodeShape"} by)]
             (doseq [[i pair] (map-indexed vector kvs)]
               (emit-shape-kv! line by s-node (str (:id root-p) "/" i) pair))
             root-p))
         expand-node-shape
         (fn [ns-sym referred-helpers form env args resolver]
           (let [line (or (:line (meta form)) 0)
                 rels (:relations (:db @state))]
             (when-not (= 2 (count args))
               (err/raise :session/arity (str "`sh/NodeShape` takes 2 arguments (shape spec-map), got " (count args))
                          {:arity (count args) :line line}))
             (let [[s-sym spec] args]
               (when-not (map? spec)
                 (err/raise :session/invalid-arg "`sh/NodeShape` second argument must be a map" {:got (pr-str spec) :line line}))
               (let [s-form (arg-form ns-sym referred-helpers reserved-syms @active-aliases @active-canon rels env resolver s-sym)
                     kvs (mapv (fn [[k v]]
                                 [(expand-shape-key @active-aliases k)
                                  (expand-shape-val ns-sym referred-helpers reserved-syms @active-aliases @active-canon rels env resolver v)])
                               spec)]
                 (list 'kimun.session.impl/node-shape line s-form kvs (form-by form))))))
         expand-store-ns
         (fn [fn-sym form args]
           (let [line (or (:line (meta form)) 0)]
             (when-not (= 2 (count args))
               (err/raise :session/arity "`store-namespace`/`store-link` takes 2 arguments (prefix {:iri ...})" {:arity (count args) :line line}))
             (let [[p opts] args
                   p-form (if (symbol? p) (list 'quote p) p)]
               (list fn-sym line p-form opts (form-by form)))))
        expand-def-view
        (fn [ns-sym referred-helpers form env args resolver]
          (let [line (or (:line (meta form)) 0)]
            (when-not (= 3 (count args))
              (err/raise :session/arity "`def-view` takes 3 arguments (name doc spec)" {:arity (count args) :line line}))
            (list 'kimun.session.impl/def-view
                  line
                  (name-arg-form ns-sym referred-helpers reserved-syms env resolver (first args))
                  (second args)
                  (nth args 2)
                  (form-by form))))
        expand-def-plugin
        (fn [ns-sym referred-helpers form env args resolver]
          (let [line (or (:line (meta form)) 0)]
            (when-not (= 2 (count args))
              (err/raise :session/arity "`def-plugin` takes 2 arguments (name spec)" {:arity (count args) :line line}))
            (list 'kimun.session.impl/def-plugin
                  line
                  (name-arg-form ns-sym referred-helpers reserved-syms env resolver (first args))
                  (second args)
                  (form-by form))))
        expand-def-hook
        (fn [ns-sym referred-helpers form env args resolver]
          (let [line (or (:line (meta form)) 0)]
            (when-not (= 3 (count args))
              (err/raise :session/arity "`def-hook` takes 3 arguments (name doc spec)" {:arity (count args) :line line}))
            (list 'kimun.session.impl/def-hook
                  line
                  (name-arg-form ns-sym referred-helpers reserved-syms env resolver (first args))
                  (second args)
                  (quote-hook-when (nth args 2))
                  (form-by form))))
        expand-def-cmd
        (fn [ns-sym referred-helpers form env args resolver]
          (let [line (or (:line (meta form)) 0)
                n (count args)]
            (when-not (<= 2 n 4)
              (err/raise :session/arity "`def-command` takes 2 to 4 arguments" {:arity n :line line}))
            (let [qargs (case n
                          2 [(name-arg-form ns-sym referred-helpers reserved-syms env resolver (first args)) (second args)]
                          3 [(name-arg-form ns-sym referred-helpers reserved-syms env resolver (first args))
                             (name-arg-form ns-sym referred-helpers reserved-syms env resolver (second args))
                             (nth args 2)]
                          4 [(name-arg-form ns-sym referred-helpers reserved-syms env resolver (first args))
                             (name-arg-form ns-sym referred-helpers reserved-syms env resolver (second args))
                             (nth args 2)
                             (nth args 3)])]
              (list 'kimun.session.impl/def-command line qargs (form-by form)))))
        quote-datalog-arg
        (fn [a]
          (cond
            (and (vector? a) (some #{:find} a))
            (list 'quote a)

            (and (vector? a) (seq a) (vector? (first a)) (seq? (ffirst a)))
            (list 'quote a)

            :else a))
        expand-q
        (fn [args]
          (if (empty? args)
            (list 'kimun.session.impl/q)
            (list* 'kimun.session.impl/q (map quote-datalog-arg args))))
        expand-d-q
        (fn [args]
          (list* 'kimun.session.impl/d-q (map quote-datalog-arg args)))
        expand-d-pull
        (fn [args]
          (let [[pat eid] args
                qpat (if (and (vector? pat) (some #{'*} pat))
                       (list 'quote pat)
                       pat)]
            (list 'kimun.session.impl/d-pull qpat eid)))
        q-dispatch
        (fn
          ([] (db/q (:db @state) nil))
          ([pattern & inputs]
           (let [{:keys [db datalevin-conn]} @state]
             (if (and (vector? pattern) (some #{:find} pattern))
               (if datalevin-conn
                 (apply datalevin/q pattern datalevin-conn inputs)
                 (apply datalog/datalog-q db pattern inputs))
               (db/q db pattern)))))
        d-q-fn
        (fn [query & inputs]
          (let [{:keys [db datalevin-conn]} @state]
            (if datalevin-conn
              (apply datalevin/q query datalevin-conn inputs)
              (apply datalog/datalog-q db query inputs))))
        d-pull-fn
        (fn [pattern eid]
          (let [{:keys [db datalevin-conn]} @state]
            (if datalevin-conn
              (datalevin/pull datalevin-conn pattern eid)
              (datalog/db-pull db pattern eid))))
        d-schema-fn
        (fn []
          (if-let [conn (:datalevin-conn @state)]
            (datalevin/schema conn)
            datalog/kimun-schema))
        d-backend-fn
        (fn []
          (if (:datalevin-conn @state) :datalevin :memory))
        d-transact-fn
        (fn [tx]
          (ensure-writable!)
          (let [items (vec tx)
                {:keys [datalevin-conn]} @state]
            (if (and (seq items) (every? #(and (map? %) (contains? % :op)) items))
              (let [{:keys [db]} (swap! state update :db #(db/transact % host items))]
                (when datalevin-conn
                  (sync-datalevin! host datalevin-conn db))
                {:backend (if datalevin-conn :datalevin :memory)
                 :propositions (count (:propositions db))})
              (if datalevin-conn
                (do (datalevin/transact! datalevin-conn items)
                    {:backend :datalevin :tx-count (count items)})
                (err/raise :session/invalid-arg
                           "in-memory `d-transact!` expects kernel op maps `{:op ...}`"
                           {:tx tx})))))]
    {'assert            assert-fn
     'def-relation      def-rel-fn
     'def-type          def-type-fn
     'type-of           type-of-fn
     'def-plugin        def-plugin-fn
     'def-view          def-view-fn
     'def-hook          def-hook-fn
     'def-command       def-cmd-fn
     'q                 q-dispatch
     'd-q               d-q-fn
     'd-pull            d-pull-fn
     'store-namespace       (fn [line p opts & [by]] (store-ns-fn :def-store-namespace line p opts by))
     'store-link            (fn [line p opts & [by]] (store-ns-fn :def-store-link line p opts by))
     'd-schema              d-schema-fn
     'd-backend             d-backend-fn
     'd-transact!           d-transact-fn
     'expand-rel            expand-rel
     'expand-def-rel        expand-def-rel
     'expand-assert         expand-assert
     'expand-def-type       expand-def-type
     'expand-type-of        expand-type-of
     'expand-def-plugin     expand-def-plugin
     'expand-def-view       expand-def-view
     'expand-def-hook       expand-def-hook
     'expand-def-cmd        expand-def-cmd
     'expand-store-namespace (fn [form args] (expand-store-ns 'kimun.session.impl/store-namespace form args))
     'expand-store-link     (fn [form args] (expand-store-ns 'kimun.session.impl/store-link form args))
     'node-shape            node-shape-fn
     'expand-node-shape     expand-node-shape
     'expand-q              expand-q
     'expand-d-q        expand-d-q
     'expand-d-pull     expand-d-pull})))

(defn- query-fns
  "Builds read-only DB query and node constructor functions bound to `state`."
  [state]
  {'at         (fn [path & locator]
                 (when-not (string? path)
                   (err/raise :session/invalid-arg "`at` needs a string path" {:path path}))
                 {:anchor {:path path :locator (vec locator)}})
   'files      (fn [pattern]
                 (when-not (and (string? pattern) (not (str/blank? pattern)))
                   (err/raise :session/invalid-arg "`files` needs a non-empty string pattern" {:pattern pattern}))
                 {:files pattern})
   'generated  (fn ([path] {:generated {:path (str path)}})
                 ([path _recipe] {:generated {:path (str path)}}))
   'reading    (fn [_conjunto _reader] nil)
   'd-schema   (fn [] (if-let [conn (:datalevin-conn @state)] (datalevin/schema conn) datalog/kimun-schema))
   'd-backend  (fn [] (if (:datalevin-conn @state) :datalevin :memory))
   'd-transact! (fn [tx]
                  (throw (ex-info "d-transact! must be invoked through session impl" {:tx tx})))
   'about      (fn ([target] (db/about (:db @state) (if (symbol? target) (str target) target)))
                 ([target opts] (db/about (:db @state) (if (symbol? target) (str target) target) opts)))
   'about-path (fn [path] (db/about-path (:db @state) path match-glob?))
   'terms      (fn [] (db/terms (:db @state)))
   'typed      (fn ([] (db/typed-nodes (:db @state)))
                 ([opts] (db/typed-nodes (:db @state) opts)))
   'types      (fn [] (db/types (:db @state)))
   'plugins    (fn [] (db/plugins (:db @state)))
   'commands   (fn ([] (db/commands (:db @state)))
                 ([plugin] (db/commands (:db @state) plugin)))
   'relations  (fn [] (db/relations (:db @state)))
   'views      (fn [] (db/views (:db @state)))
   'shape-violations (fn ([ctx] (if *shape-violations-fn* (*shape-violations-fn* ctx nil) []))
                       ([ctx shape-name] (if *shape-violations-fn* (*shape-violations-fn* ctx shape-name) [])))
   'summary    (fn [] (db/summary (:db @state)))
   'help       (fn [] repl/help-entries)})

(defn- vocab-macros-src
  "SCI source registering DSL macros in `ns-sym`."
  [ns-sym referred-helpers]
  (str/join
   "\n"
   [(str "(defmacro def-relation [& args] (kimun.session.impl/expand-def-rel '" ns-sym " '" (pr-str referred-helpers) " &form &env args resolve))")
    (str "(defmacro relation [& args] (kimun.session.impl/expand-def-rel '" ns-sym " '" (pr-str referred-helpers) " &form &env args resolve))")
    (str "(defmacro assert-prop [& args] (kimun.session.impl/expand-assert '" ns-sym " '" (pr-str referred-helpers) " &form &env args resolve))")
    (str "(defmacro def-type [& args] (kimun.session.impl/expand-def-type '" ns-sym " '" (pr-str referred-helpers) " &form &env args resolve))")
    (str "(defmacro type-of [& args] (kimun.session.impl/expand-type-of '" ns-sym " '" (pr-str referred-helpers) " &form &env args resolve))")
    (str "(defmacro def-plugin [& args] (kimun.session.impl/expand-def-plugin '" ns-sym " '" (pr-str referred-helpers) " &form &env args resolve))")
    (str "(defmacro def-view [& args] (kimun.session.impl/expand-def-view '" ns-sym " '" (pr-str referred-helpers) " &form &env args resolve))")
    (str "(defmacro def-command [& args] (kimun.session.impl/expand-def-cmd '" ns-sym " '" (pr-str referred-helpers) " &form &env args resolve))")
    (str "(defmacro def-hook [& args] (kimun.session.impl/expand-def-hook '" ns-sym " '" (pr-str referred-helpers) " &form &env args resolve))")
    "(defmacro store-namespace [& args] (kimun.session.impl/expand-store-namespace &form args))"
    "(defmacro store-link [& args] (kimun.session.impl/expand-store-link &form args))"
    "(defmacro q [& args] (kimun.session.impl/expand-q args))"
    "(defmacro d-q [& args] (kimun.session.impl/expand-d-q args))"
    "(defmacro d-pull [& args] (kimun.session.impl/expand-d-pull args))"]))

(defn- make-sci-session
  "Creates the pinned `sci` context and namespace for interactive `eval!`."
  [state host active-ctx active-at extra-fns allow-writes?]
  (let [ns-sym 'kimun.session
        extra-m (or extra-fns {})
        impl (session-impl-fns state host active-ctx active-at false (set (keys extra-m)) allow-writes?)
        q-fns (merge extra-m (query-fns state) {'d-transact! (get impl 'd-transact!)})
        ctx (sci/init {:classes {:allow []}
                       :readers literal/tag-reader
                       :deny denied-symbols
                       :namespaces {ns-sym q-fns
                                    'kimun.session.impl impl}})
        eval-ns (sci/create-ns ns-sym nil)]
    (sci/eval-string+ ctx (vocab-macros-src ns-sym #{}) {:ns eval-ns})
    {:ctx ctx :eval-ns eval-ns :ns-sym ns-sym}))

(defn- load-base-plugins!
  "Registers initial `:base-plugins` descriptors and handlers into `state`."
  [state host base-plugins]
  (doseq [p base-plugins]
    (let [p-name (name-str (:name p) "plugin name")
          p-spec (or (:spec p) (dissoc p :name :commands))
          _ (transact-one! state host {:op :def-plugin :name p-name :spec p-spec :context "base" :at nil})
          cmds (if (map? (:commands p))
                 (for [[k v] (:commands p)] (assoc v :name (or (:name v) k)))
                 (:commands p))]
      (doseq [c cmds]
        (let [c-name (name-str (:name c) "command name")
              c-spec (or (:spec c) (dissoc c :name :handler))
              handler (or (:handler c) (:handler c-spec))]
          (transact-one! state host {:op :def-command :plugin p-name :name c-name :spec c-spec :context "base" :at nil})
          (when (fn? handler)
            (swap! state assoc-in [:handlers (str p-name "/" c-name)] handler)))))))

(declare eval! load-sources!)

(defn- include-file-sources
  "Reads existing `:include-files` relative to `root` as `{:file :text}` maps."
  [root include-files]
  (when (and root (seq include-files))
    (vec (for [f include-files
               :let [p (if (fs/absolute? f) (fs/path f) (fs/path root f))]
               :when (fs/regular-file? p)]
           {:file (str f) :text (slurp (str p))}))))

(defn- populate-state!
  "Populates `target-state` atom with `base-plugins`, `sources`, `include-files`,
   and `post-source-ops` under `host`."
  [target-state host root extra-m {:keys [base-plugins sources include-files post-source-ops]}]
  (let [target-session {:state target-state :host host :extra-fns extra-m}]
    (when (seq base-plugins)
      (load-base-plugins! target-state host base-plugins))
    (when (seq sources)
      (load-sources! target-session sources))
    (when-let [inc-sources (seq (include-file-sources root include-files))]
      (load-sources! target-session inc-sources))
    (when (or (seq sources) (seq include-files))
      (when-let [h-ops (seq (hierarchy/calculated-ops (:db @target-state)))]
        (swap! target-state update :db #(db/transact % host h-ops))))
    (when (seq post-source-ops)
      (swap! target-state update :db #(db/transact % host post-source-ops)))))

(defn open
  "Creates a live stateful Kernel REPL session holding an isolated state atom
   and pinned `sci` context. `opts`: `:host`, `:root`, `:base-plugins`,
   `:sources`, `:include-files`, `:post-source-ops`, `:extra-fns` (symbol->fn
   map merged into `kimun.session`), `:allow-writes?` (default true),
   `:datalevin-dir`, `:backend` (`:memory` default, `:datalevin`, or `:auto`
   which uses Datalevin when locally available)."
  ([] (open {}))
  ([{:keys [host root base-plugins sources include-files post-source-ops extra-fns allow-writes? datalevin-dir backend]
     :or {allow-writes? true}}]
   (let [h (or host host-default/host)
         extra-m (or extra-fns {})
         state (atom {:db (db/empty-db) :handlers {} :hook-fns {} :datalevin-conn nil})
         active-ctx (atom "kimun.session")
         active-at (atom nil)
         {:keys [ctx eval-ns ns-sym]} (make-sci-session state h active-ctx active-at extra-m (boolean allow-writes?))
         session {:state state
                  :host h
                  :root root
                  :base-plugins (vec base-plugins)
                  :extra-fns extra-m
                  :ctx ctx
                  :eval-ns eval-ns
                  :ns-sym ns-sym
                  :active-ctx active-ctx
                  :active-at active-at}
         use-dtlv? (or (some? datalevin-dir)
                       (= :datalevin backend)
                       (and (= :auto backend) (datalevin/available?)))]
     (populate-state! state h root extra-m
                      {:base-plugins base-plugins
                       :sources sources
                       :include-files include-files
                       :post-source-ops post-source-ops})
     (when use-dtlv?
       (let [conn (datalevin/open-conn datalevin-dir datalog/kimun-schema)]
         (swap! state assoc :datalevin-conn conn :datalevin-dir (when datalevin-dir (str datalevin-dir)))
         (sync-datalevin! h conn (:db @state))))
     session)))

(defn reload!
  "Rebuilds the kernel DB and handlers of live `session` from its stored
   `:base-plugins` plus new `:sources`, `:include-files`, and `:post-source-ops`,
   syncing Datalevin if attached and keeping interactive session vars intact."
  ([session] (reload! session {}))
  ([{:keys [state host root base-plugins extra-fns]} opts]
   (let [staging (atom {:db (db/empty-db) :handlers {} :hook-fns {} :datalevin-conn nil})]
     (populate-state! staging host root extra-fns
                      (assoc opts :base-plugins base-plugins))
     (let [{:keys [db datalevin-conn]}
           (swap! state assoc :db (:db @staging) :handlers (:handlers @staging) :hook-fns (:hook-fns @staging))]
       (when datalevin-conn
         (sync-datalevin! host datalevin-conn db))
       (db/summary db)))))

(defn close!
  "Closes any attached Datalevin LMDB connection on `session`."
  [session]
  (when-let [conn (:datalevin-conn @(:state session))]
    (datalevin/close-conn conn)
    (swap! (:state session) assoc :datalevin-conn nil))
  nil)

(defn snapshot
  "Returns a pure immutable snapshot `{:db db :handlers #{cmd-keys}}` of `session`."
  [session]
  (let [{:keys [db handlers]} @(:state session)]
    {:db db
     :handlers (into #{} (keys handlers))}))

(defn- unwrap-error
  "Re-throws domain `:db/*`, `:repl/*`, `:session/*`, `:datalog/*`, `:datalevin/*`,
   `:eval/*`, `:path/*`, `:file/*`, `:author/*`, `:authoring/*`, `:declare/*`, `:cli/*`,
   `:types/*`, `:plugins/*`, `:ref/*`, `:view/*`, `:notation/*`, `:export/*`, `:support/*`, `:action/*`, `:graph/*` or `:semantic/*` ex-info if present in cause chain, otherwise
   raises `:session/eval` or `:session/syntax`."
  [e]
  (let [domain (loop [x e]
                 (cond
                   (nil? x) nil
                   (some-> (ex-data x) :type namespace
                           (#{"db" "repl" "session" "datalog" "datalevin"
                              "eval" "path" "file" "author" "authoring" "declare"
                              "cli" "types" "plugins" "ref" "view" "notation" "export" "support"
                              "action" "graph" "semantic"})) x
                   :else (recur (ex-cause x))))]
    (if domain
      (throw domain)
      (let [d (ex-data e)
            parse? (or (= "parse" (:phase d))
                       (= :sci.error/parse (:type d))
                       (= "edamame" (some-> (:type d) namespace)))]
        (err/raise (if parse? :session/syntax :session/eval)
                   (or (ex-message e) (str (class e)))
                   (select-keys (or d {}) [:line :column]))))))

(defn eval!
  "Evaluates Clojure S-expressions `code-or-form` (string or form) in the
   pinned `sci` context of `session`, updating `:db` and `:handlers` on every
   transaction. Returns `{:value v :db db}`."
  ([session code-or-form] (eval! session code-or-form {}))
  ([{:keys [state ctx eval-ns active-ctx active-at]} code-or-form {:keys [context at]}]
   (let [code (if (string? code-or-form) code-or-form (pr-str code-or-form))
         prev-ctx @active-ctx
         prev-at @active-at]
     (try
       (reset! active-ctx (or context "kimun.session"))
       (reset! active-at at)
       (let [res (sci/eval-string+ ctx code {:ns eval-ns})]
         {:value (:val res)
          :db (:db @state)})
       (catch Throwable e
         (unwrap-error e))
       (finally
         (reset! active-ctx prev-ctx)
         (reset! active-at prev-at))))))

(defn- parse-ns-header
  "Parses `(ns ctx (:require ...))` from source `text` for dependency ordering,
   and `:iri`, `:how`, `:by` from its attribute map (or metadata), plus `:as` aliases."
  [file text]
  (let [scan-ctx (sci/init {:readers literal/tag-reader})
        rdr (sci/reader (str text))
        eof (Object.)
        first-form (try (sci/parse-next scan-ctx rdr {:eof eof :location? (fn [_] true)})
                        (catch Exception e
                          (err/raise :session/syntax
                                     (str file ": " (ex-message e))
                                     {:file file :line (:line (ex-data e))})))]
    (when-not (and (not (identical? first-form eof))
                   (seq? first-form)
                   (= 'ns (first first-form))
                   (symbol? (second first-form)))
      (err/raise :session/source-error
                 (str file ": first form must be (ns context.name)")
                 {:file file}))
    (let [ctx-sym (second first-form)
          after (drop 2 first-form)
          attr (first (drop-while string? (take 2 after)))
          attr-map (when (map? attr) attr)
          reqs (for [c after
                     :when (and (seq? c) (= :require (first c)))
                     spec (rest c)]
                 (cond
                   (symbol? spec) {:context spec :refer []}
                   (and (vector? spec) (symbol? (first spec)))
                   (let [opts (apply hash-map (rest spec))]
                     {:context (first spec) :as (:as opts) :refer (vec (or (:refer opts) []))})
                   :else
                   (err/raise :session/source-error
                              (str file ": unsupported :require spec " (pr-str spec))
                              {:file file})))]
      {:context ctx-sym
       :requires (vec reqs)
       :how (:how attr-map)
       :by (:by attr-map)
       ;; the namespace IRI of the context: (ns vocab.prov {:iri "…"}) or ^{:iri "…"} on the name
       :iri (or (:iri attr-map) (:iri (meta ctx-sym)))})))

(defn- vocab-context?
  "True when context symbol `ctx-sym` belongs to `vocab.*`."
  [ctx-sym]
  (str/starts-with? (str ctx-sym) "vocab."))

(defn- load-vocab-source
  "Reads compiled vocabulary `vocab.<p>` from classpath resource `kimun/vocab/<p>.clj`, or nil."
  [ctx-sym]
  (when (vocab-context? ctx-sym)
    (let [prefix (subs (str ctx-sym) 6)
          path (str "kimun/vocab/" prefix ".clj")]
      (when-let [url (io/resource path)]
        {:file (str "resources/" path) :text (slurp url)}))))

(defn- scan-vocab-rel-forms
  "Extracts top-level `(relation r doc opts?)` descriptors from `vocab.*` text."
  [text]
  (let [scan-ctx (sci/init {:readers literal/tag-reader})
        rdr (sci/reader (str text))
        eof (Object.)]
    (loop [out []]
      (let [form (sci/parse-next scan-ctx rdr {:eof eof :location? (fn [_] true)})]
        (if (identical? form eof)
          out
          (if (and (seq? form) (= 'relation (first form)) (symbol? (second form)))
            (let [[_ r doc opts] form
                  m (meta form)]
              (recur (conj out {:relation (str r)
                                :doc doc
                                :kind (if (and (map? opts) (contains? opts :kind)) (:kind opts) :property)
                                :line (or (:line m) 1)
                                :by (:by m)})))
            (recur out)))))))

(defn- scan-canon-usage
  "Scans non-ns forms of `text` for local `relation`/`def-type` declarations
   and unqualified uses of canonical names (`:uses-canon?` and `:active-canon`)."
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
    {:active-canon active-canon
     :uses-canon? (boolean (some active-canon bare-syms))}))

(defn- canon-rel-prelude
  "SCI source defining direct macros for `vocab.canon` relations inside a user ns."
  [canon-rels]
  (str/join
   "\n"
   (map (fn [r]
          (str "(defmacro " r " [& args] (kimun.session.impl/expand-rel 'vocab.canon #{} 'vocab.canon/" r " &form &env args resolve))"))
        (sort canon-rels))))

(defn- resolve-vocab-closure
  "Transitively loads missing `vocab.*` sources starting from seed context symbols `reqs`
   plus pre-loaded `init-by-ctx`. Returns `{:by-ctx :vocab}`."
  [init-by-ctx reqs]
  (let [all-by-ctx (loop [m init-by-ctx
                          q (vec reqs)]
                     (if (empty? q)
                       m
                       (let [req (peek q)
                             q' (pop q)]
                         (if (contains? m req)
                           (recur m q')
                           (if-let [{:keys [file text]} (load-vocab-source req)]
                             (let [info (parse-ns-header file text)
                                   entry {:file file :text text :info info}]
                               (recur (assoc m req entry)
                                      (into q' (map :context (:requires info)))))
                             (recur m q'))))))]
    (doseq [{:keys [file info]} (vals all-by-ctx), {:keys [context]} (:requires info)]
      (when-not (contains? all-by-ctx context)
        (err/raise :session/source-error
                   (str file ": unknown required context `" context "`")
                   {:file file :context (str context)})))
    {:by-ctx all-by-ctx
     :vocab (->> (vals all-by-ctx)
                 (filter #(vocab-context? (get-in % [:info :context])))
                 (sort-by #(str (get-in % [:info :context])))
                 vec)}))

(defn- resolve-source-entries
  "Checks duplicate contexts among `entries`, transitively loads any missing
   `vocab.*` sources (including `vocab.canon` when bare canonical names are used)
   from classpath resources, and validates all `:requires`."
  [entries]
  (let [init-by-ctx (reduce (fn [m {:keys [file info] :as entry}]
                              (let [c (:context info)]
                                (when-let [other (get m c)]
                                  (err/raise :session/source-error
                                             (str file ": duplicate context `" c "` (also in " (:file other) ")")
                                             {:file file :other (:file other) :context (str c)}))
                                (assoc m c entry)))
                            {} entries)
        canon-needed? (some (fn [{:keys [text info]}]
                              (when-not (vocab-context? (:context info))
                                (:uses-canon? (scan-canon-usage text))))
                            entries)
        seed-reqs (cond-> (into [] (mapcat #(map :context (get-in % [:info :requires]))) entries)
                    canon-needed? (conj 'vocab.canon))
        {:keys [by-ctx vocab]} (resolve-vocab-closure init-by-ctx seed-reqs)]
    {:by-ctx by-ctx
     :vocab vocab
     :user (vec (remove #(vocab-context? (get-in % [:info :context])) entries))}))

(defn- topo-order
  "Orders non-vocab source entries by `:requires`, checking cycles while treating
   `vocab.*` contexts as already resolved."
  [by-ctx user-entries]
  (letfn [(visit [{:keys [seen] :as acc} path {:keys [file info] :as entry}]
            (let [c (:context info)]
              (cond
                (vocab-context? c) acc
                (contains? seen c) acc
                (some #{c} path)
                (err/raise :session/source-error
                           (str file ": require cycle on `" c "`")
                           {:file file :cycle (mapv str (conj path c))})
                :else
                (let [acc' (reduce (fn [a {:keys [context]}]
                                     (if (vocab-context? context)
                                       a
                                       (visit a (conj path c) (get by-ctx context))))
                                   acc
                                   (:requires info))]
                  (-> acc' (update :seen conj c) (update :out conj entry))))))]
    (:out (reduce #(visit %1 [] %2) {:seen #{} :out []} user-entries))))

(defn- imported-rel-prelude
  "SCI source defining relation macros (plus `vocab.sh/NodeShape`) for imported context `c`."
  [c rel-names]
  (let [rel-lines (map (fn [r]
                         (str "(defmacro " r " [& args] (kimun.session.impl/expand-rel '" c " #{} '" c "/" r " &form &env args resolve))"))
                       rel-names)
        sh-line (when (= 'vocab.sh c)
                  ["(defmacro NodeShape [& args] (kimun.session.impl/expand-node-shape '" c " #{} &form &env args resolve))"])]
    (str/join "\n" (concat rel-lines sh-line))))

(defn- eval-entries-into!
  "Evaluates `vocab` and ordered `user` entries into `staging` atom under `host`."
  [staging host extra-fns vocab ordered]
  (let [active-ctx (atom nil)
        active-at (atom nil)
        active-aliases (atom {})
        active-ns-meta (atom {})
        active-canon (atom #{})
        extra-m (or extra-fns {})
        extra-syms (set (keys extra-m))
        reserved-syms (into vocab-symbols extra-syms)
        impl (session-impl-fns staging host active-ctx active-at active-aliases active-ns-meta active-canon true extra-syms true)
        q-fns (merge extra-m (query-fns staging) {'d-transact! (get impl 'd-transact!)})
        ctx-exports (atom (into {}
                                (for [[c-str _] (db/contexts (:db @staging))
                                      :when (str/starts-with? c-str "vocab.")]
                                  [(symbol c-str)
                                   {:helpers {}
                                    :relations (into #{}
                                                     (keep (fn [[_ rel]]
                                                             (when (= c-str (:context rel))
                                                               (:name rel))))
                                                     (db/relations (:db @staging)))}])))]
    ;; Phase 1 for vocab.* contexts: register contexts and relation signatures so
    ;; mutually requiring vocabularies (e.g. rdf <-> rdfs) resolve cleanly in Phase 2.
    (doseq [{:keys [file text info]} vocab
            :let [c-sym (:context info)]
            :when (not (contains? (db/contexts (:db @staging)) (str c-sym)))]
      (let [how (or (:how info) :declared)
            by (:by info)
            rel-forms (scan-vocab-rel-forms text)
            rel-ops (for [{:keys [relation doc kind line] rel-by :by} rel-forms]
                      {:op :def-relation
                       :relation relation
                       :doc doc
                       :kind kind
                       :context (str c-sym)
                       :at {:file file :line line}
                       :how how
                       :by (or rel-by by)})
            ops (cond-> (vec rel-ops)
                  (some? (:iri info))
                  (into [{:op :def-context :context (str c-sym) :iri (:iri info)
                          :at {:file file :line 1} :how how :by by}]))]
        (when (seq ops)
          (swap! staging update :db db/transact host ops))
        (swap! ctx-exports assoc c-sym {:helpers {}
                                        :relations (into #{} (map :relation) rel-forms)})))
    (doseq [{:keys [file text info]} ordered]
      (let [c-sym (:context info)
            aliases (into {} (keep (fn [{:keys [context as]}]
                                     (when as [(str as) (str context)])))
                          (:requires info))
            ns-meta {:how (or (:how info) :declared) :by (:by info)}
            canon-info (if (vocab-context? c-sym)
                         {:active-canon #{} :uses-canon? false}
                         (scan-canon-usage text))
            file-canon (if (:uses-canon? canon-info) (:active-canon canon-info) #{})
            file-canon-rels (filterv #(contains? canonical-relations %) file-canon)
            extra-ns (into {}
                           (keep (fn [{req-c :context}]
                                   (when-let [ex (get @ctx-exports req-c)]
                                     [req-c (:helpers ex)])))
                           (:requires info))
            rel-sets (into {}
                           (map (fn [{req-c :context}]
                                  [req-c (get-in @ctx-exports [req-c :relations] #{})]))
                           (:requires info))
            referred-helpers (into #{}
                                   (for [{req-c :context rs :refer} (:requires info)
                                         :let [rels (get rel-sets req-c #{})
                                               hs (get extra-ns req-c {})]
                                         r rs
                                         :when (and (not (contains? rels (str r)))
                                                    (contains? hs r))]
                                     r))
            sci-ctx (sci/init {:classes {:allow []}
                               :readers literal/tag-reader
                               :deny denied-symbols
                               :namespaces (merge extra-ns
                                                  {c-sym q-fns
                                                   'kimun.session.impl impl})})
            eval-ns (sci/create-ns c-sym nil)]
        (try
          (reset! active-ctx (str c-sym))
          (reset! active-at {:file file :line 1})
          (reset! active-aliases aliases)
          (reset! active-ns-meta ns-meta)
          (reset! active-canon file-canon)
          (when (and (not (vocab-context? c-sym)) (some? (:iri info)))
            (swap! staging update :db db/transact host
                   [{:op :def-context :context (str c-sym) :iri (:iri info)
                     :at {:file file :line 1} :how (:how ns-meta) :by (:by ns-meta)}]))
          (doseq [{req-c :context} (:requires info)
                  :let [rels (get rel-sets req-c)]
                  :when (or (seq rels) (= 'vocab.sh req-c))]
            (sci/eval-string+ sci-ctx (imported-rel-prelude req-c rels) {:ns (sci/create-ns req-c nil)}))
          (when (seq file-canon-rels)
            (sci/eval-string+ sci-ctx (canon-rel-prelude file-canon-rels) {:ns eval-ns}))
          (sci/eval-string+ sci-ctx (vocab-macros-src c-sym referred-helpers) {:ns eval-ns})
          (sci/eval-string+ sci-ctx (str text) {:ns eval-ns})
          (let [pubs (:val (sci/eval-string+ sci-ctx (str "(ns-publics '" c-sym ")") {:ns eval-ns}))
                helpers (into {}
                              (keep (fn [[sym v]]
                                      (when (and (not (contains? reserved-syms sym))
                                                 (not (:macro (meta v)))
                                                 (fn? @v))
                                        [sym @v])))
                              pubs)
                own-rels (set (for [[_ rel] (db/relations (:db @staging))
                                    :when (= (str c-sym) (:context rel))]
                                (:name rel)))]
            (swap! ctx-exports assoc c-sym {:helpers helpers :relations own-rels}))
          (catch Throwable e
            (unwrap-error e))
          (finally
            (reset! active-ctx nil)
            (reset! active-at nil)
            (reset! active-aliases {})
            (reset! active-ns-meta {})
            (reset! active-canon #{})))))))

(defn load-sources!
  "Evaluates governed source declarations `[{:file :text}]` in dependency order
   (with on-demand classpath loading of `vocab.*` and `vocab.canon`
   requirements) into `session`, atomically committing new DB assertions, types,
   plugins, commands, and handlers. More than one contribution policy (`:decide`
   hook) raises `:action/ambiguous-policy` and commits nothing."
  [{:keys [state host extra-fns]} sources]
  (let [entries (mapv (fn [{:keys [file text]}]
                        {:file file :text text :info (parse-ns-header file text)})
                      sources)
        {:keys [by-ctx vocab user]} (resolve-source-entries entries)
        ordered (concat vocab (topo-order by-ctx user))
        staging (atom (dissoc @state :datalevin-conn))]
    (eval-entries-into! staging host extra-fns vocab ordered)
    ;; One contribution policy or none: two :decide hooks would leave nobody
    ;; knowing who decided (action/ambiguous-policy, and nothing is committed).
    (hooks/check-policy! (:db @staging))
    (let [{:keys [db datalevin-conn]} (swap! state assoc :db (:db @staging) :handlers (:handlers @staging)
                                             :hook-fns (:hook-fns @staging))]
      (when datalevin-conn
        (sync-datalevin! host datalevin-conn db)))
    {:files (mapv :file entries)
     :summary (db/summary (:db @state))}))

(defn ensure-vocab!
  "Loads compiled vocabulary `vocab.<prefix>` (including `vocab.canon`) and its
   transitive `vocab.*` dependencies on demand from classpath resources into
   live `session` if not yet present. Returns true when loaded, false if
   already loaded or unknown."
  [{:keys [state host extra-fns]} prefix]
  (let [c-sym (symbol (if (str/starts-with? (str prefix) "vocab.")
                        (str prefix)
                        (str "vocab." prefix)))]
    (if (contains? (db/contexts (:db @state)) (str c-sym))
      false
      (if-not (load-vocab-source c-sym)
        false
        (let [already (into {} (for [[c-str _] (db/contexts (:db @state))
                                     :when (str/starts-with? c-str "vocab.")]
                                 [(symbol c-str) :loaded]))
              {:keys [vocab]} (resolve-vocab-closure {} [c-sym])
              missing (vec (remove #(contains? already (get-in % [:info :context])) vocab))
              staging (atom (dissoc @state :datalevin-conn))]
          (when (seq missing)
            (eval-entries-into! staging host extra-fns missing missing)
            (let [{:keys [db datalevin-conn]} (swap! state assoc :db (:db @staging))]
              (when datalevin-conn
                (sync-datalevin! host datalevin-conn db))))
          (boolean (seq missing)))))))

(defn hook-fn
  "The `:run` function of the hook named `hook-name` declared in `session`, or
   nil (the database keeps the hook without it, as it keeps commands without
   their handlers)."
  [session hook-name]
  (get-in @(:state session) [:hook-fns hook-name]))

(defn transact!
  "Applies kernel `ops` (`{:op :assert ...}` maps, e.g. the `:calculated`
   propositions of a hook) to the live db of `session`, syncing an attached
   Datalevin connection; returns the new db. Nothing is written to disk and a
   `reload!` drops them."
  [{:keys [state host]} ops]
  (let [{:keys [db datalevin-conn]} (swap! state update :db #(db/transact % host ops))]
    (when datalevin-conn
      (sync-datalevin! host datalevin-conn db))
    db))

(defn dispatch!
  "Invokes a registered dynamic command handler for `plugin-or-group` and `sub`,
   supporting both `(fn [args opts ctx])` and `(fn [ctx])` handlers."
  [session plugin-or-group sub args opts ctx]
  (let [p-str (name-str plugin-or-group "plugin")
        cmd-key (if (some? sub)
                  (str p-str "/" (name-str sub "command"))
                  p-str)
        {:keys [db handlers]} @(:state session)
        handler (get handlers cmd-key)]
    (when-not handler
      (err/raise :session/unknown-command
                 (str "no handler registered for command `" cmd-key "`")
                 {:command cmd-key :plugin p-str :sub sub}))
    (let [args-v (vec (or args []))
          opts-m (or opts {})
          ctx-m (or ctx {})]
      (try
        (handler args-v opts-m ctx-m)
        (catch clojure.lang.ArityException e
          (if (str/includes? (or (ex-message e) "") "Wrong number of args (3)")
            (handler (merge {:args args-v :opts opts-m :db db} ctx-m))
            (throw e)))))))
