(ns kimun.session.session
  "Stateful Ring 2 live Kernel REPL session powered by `sci.core` and
   `kimun.kernel.graph.db`. Evaluates S-expressions inside a namespace-pinned,
   sandboxed `sci` context with full Clojure (`defn`, `def`, `let`, `for`,
   `map`, `filter`) plus live DB/REPL forms (`def-relation`, `relation`,
   `assert-prop`, `def-type`, `type-of`, `def-plugin`, `def-command`,
   `def-hook`, `at`,
   `files`, `q`, `about`, `about-path`, `terms`, `typed`, `types`, `plugins`,
   `commands`, `relations`, `summary`, `help`), loads governed sources, and
   dispatches dynamic plugin commands."
  (:require [kimun.host.interface :as host]
            [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.host.interface :as host-default]
            [kimun.declaration.interface :as declare]
            [kimun.graph-query.interface :as graph-query]
            [kimun.graph-store.interface :as graph-store]
            [kimun.query.interface.datalog :as datalog]
            [kimun.action.interface.hooks :as hooks]
            [kimun.graph.interface.db :as db]
            [kimun.graph.interface.hierarchy :as hierarchy]
            [kimun.graph.interface.literal :as literal]
            [kimun.base.interface.err :as err]
            [kimun.name-resolution.interface.gate :as gate]
            [kimun.name-resolution.interface.resolve :as resolve]
            [kimun.typed-document.interface :as typed-document]
            [kimun.scxml.interface :as scxml]
            [kimun.session.sdk :as sdk]
            [kimun.graph.interface.shape-form :as shape-form]
            [kimun.graph.interface.types :as types]
            [sci.core :as sci]))

(def ^:dynamic *shape-violations-fn*
  "Dynamic callback bound by the SDK hook executor to evaluate
   `(shape-violations ctx shape-name)` against the pending write."
  nil)

(defn with-shape-violations-fn
  "Calls `thunk` with `*shape-violations-fn*` bound to `shape-fn`: the only way
   for a caller outside this component to bind the dynamic var (through the
   interface, never by requiring the impl namespace)."
  [shape-fn thunk]
  (binding [*shape-violations-fn* shape-fn]
    (thunk)))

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

(defn- session-resolve-opts
  "Builds option map passed to `kimun.name-resolution.resolve/{arg-form,name-arg-form,expand-shape-val}`."
  [target-ns referred-helpers reserved-syms active-scope active-aliases active-canon active-shape-aliases db resolve-scope?]
  (let [ctx-str (str target-ns)
        scope (or @active-scope
                  (let [rels (:relations db)
                        local-dyn (into #{}
                                        (for [[k _] rels
                                              :let [i (.indexOf ^String k "/")]
                                              :when (and (not (neg? i))
                                                         (= (subs k 0 i) ctx-str))]
                                          (subs k (inc i))))
                        local-types (into #{} (map str) (keys (:types db)))]
                    (resolve/build-scope {:context target-ns
                                          :local local-dyn
                                          :local-types local-types
                                          :aliases @active-aliases
                                          :active-canon @active-canon})))]
    {:context-sym target-ns
     :referred-helpers referred-helpers
     :reserved-syms reserved-syms
     :aliases (or @active-shape-aliases @active-aliases)
     :scope scope
     :resolve-scope? resolve-scope?}))

(defn- split-cmd
  "Splits `plugin/cmd` string, defaulting plugin to `default-plugin` when unqualified."
  [default-plugin s]
  (if-let [idx (str/index-of s "/")]
    [(subs s 0 idx) (subs s (inc idx))]
    [(str default-plugin) s]))

(defn- view-of
  "The view the Datalog of `state` answers over, brought up to its db. A state has
   none until something queries it."
  [state]
  (let [{:keys [view db]} (swap! state #(if (:view %) % (assoc % :view (graph-query/open))))]
    (graph-query/refresh! view db)
    view))

(defn- state-query
  "The function `[query & inputs]` that answers Datalog over the db of `state`."
  [state]
  (fn [query & inputs]
    (apply graph-query/q (view-of state) query inputs)))

(defn- backend
  "Where the db of `state` is kept: `:database` or `:memory`."
  [state]
  (if (:store @state) :database :memory))

(defn- session-write!
  "Applies `step` (db → db) to the live db of `state` as something said in the
   session only, which is never published: `:file-db` keeps the db the project
   files say, and `:session-steps` what to say again over its next version. A state
   being built (not `:open?`) just takes the step. Returns the new db."
  [state step]
  (:db (swap! state (fn [s]
                      (if (:open? s)
                        (-> s
                            (assoc :file-db (or (:file-db s) (:db s)))
                            (update :session-steps (fnil conj []) step)
                            (update :db step))
                        (update s :db step))))))

(defn- transact-one!
  "Applies `op` to `:db` inside `state` atom under `host`, for this session only."
  [state host op]
  (session-write! state #(db/transact % host [op])))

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

(defn- form-note
  "The provenance note in the metadata of `form`: the present keys among
   `:by :reason :replaces :probability` (`^{:by \"jp\" :reason \"why\"} (r a b)`),
   so a declared proposition keeps its :reason/:replaces in the session as
   written (K5). `:by`/`:reason`/`:replaces` must be strings when present;
   anything else raises `:session/invalid-arg`."
  [form]
  (let [m (select-keys (meta form) [:by :reason :replaces :probability])]
    (doseq [k [:by :reason :replaces]]
      (when-not (or (nil? (get m k)) (string? (get m k)))
        (err/raise :session/invalid-arg (str "the " k " of a declaration must be a string, got " (pr-str (get m k)))
                   {k (pr-str (get m k)) :line (:line (meta form))})))
    m))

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
   and dynamic `*ctx*`, `*at*`, `*aliases*`, `*ns-meta*`, `*canon*`, and `*scope*` atoms.
   `state` may be an atom or a zero-arg thunk returning the active state atom."
  ([state host active-ctx active-at qualify-rel? extra-syms allow-writes?]
   (session-impl-fns state host active-ctx active-at (atom {}) (atom {}) (atom #{}) (atom nil) (atom nil) qualify-rel? extra-syms allow-writes?))
  ([state host active-ctx active-at active-aliases active-ns-meta active-canon active-scope active-shape-aliases qualify-rel? extra-syms allow-writes?]
   (let [get-state (if (fn? state) state (constantly state))
         reserved-syms (into gate/vocabulary-symbols extra-syms)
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
           (let [cur-st (get-state)
                 r-raw (name-str r "relation")
                 ctx-str (ctx-now)
                 r-str (if (and qualify-rel? ctx-str (not (str/includes? r-raw "/")))
                         (let [q (str ctx-str "/" r-raw)]
                           (if (contains? (db/relations (:db @cur-st)) q) q r-raw))
                         r-raw)
                 a' (node-of a)
                 b' (node-of b)
                 prev-n (count (:propositions (:db @cur-st)))
                 note (when (map? by) by)
                 db' (transact-one! cur-st host
                                    (cond-> {:op :assert :r r-str :a a' :b b'
                                             :context ctx-str :at (at-now line) :how (ns-how) :by (ns-by (if note (:by note) by))}
                                      (:reason note) (assoc :reason (:reason note))
                                      (:replaces note) (assoc :replaces (:replaces note))
                                      (some? (:probability note)) (assoc :probability (:probability note))))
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
                 db' (transact-one! (get-state) host
                                    {:op :def-relation :relation r-str :doc doc :kind kind
                                     :context rel-ctx :at (at-now line) :how (ns-how) :by (ns-by by)})]
             (when (and qualify-rel? @active-scope)
               (swap! active-scope update :local (fnil conj #{}) r-str))
             (get-in db' [:relations qname])))
         def-type-fn
         (fn [line nm spec & [by]]
           (ensure-writable!)
           (let [k (name-str nm "type name")
                 db' (transact-one! (get-state) host
                                    {:op :def-type :name k :spec spec
                                     :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})]
             (when @active-scope
               (swap! active-scope update :local-types (fnil conj #{}) k))
             (get-in db' [:types k])))
         type-of-fn
         (fn [line target type-nm & [by]]
           (ensure-writable!)
           (let [cur-st (get-state)
                 t-node (node-of target)
                 type-str (name-str type-nm "type name")
                 ctx-str (ctx-now)
                 prev-n (count (:propositions (:db @cur-st)))
                 db' (transact-one! cur-st host
                                    {:op :bind-type :target t-node :type type-str
                                     :context ctx-str :at (at-now line) :how (ns-how) :by (ns-by by)})
                 p (last-prop-of db' prev-n "isa" t-node {:term type-str} ctx-str)]
             (with-meta p {::proposition true})))
         def-view-fn
         (fn [line nm doc spec & [by]]
           (ensure-writable!)
           (let [k (name-str nm "view name")
                 db' (transact-one! (get-state) host
                                    {:op :def-view :name k :doc doc :spec spec
                                     :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})]
             (get-in db' [:views k])))
         def-proj-fn
         (fn [line nm doc spec & [by]]
           (ensure-writable!)
           (let [k (name-str nm "projection name")
                 db' (transact-one! (get-state) host
                                    {:op :def-projection :name k :doc doc :spec spec
                                     :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})]
             (get-in db' [:projections k])))
         def-plugin-fn
         (fn [line nm spec & [by]]
           (ensure-writable!)
           (let [k (name-str nm "plugin name")
                 db' (transact-one! (get-state) host
                                    {:op :def-plugin :name k :spec spec
                                     :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})]
             (get-in db' [:plugins k])))
         def-hook-fn
         (fn [line nm doc spec & [by]]
           (ensure-writable!)
           (let [cur-st (get-state)
                 k (name-str nm "hook name")
                 db' (transact-one! cur-st host
                                    {:op :def-hook :name k :doc doc :spec spec
                                     :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})]
             (swap! cur-st assoc-in [:hook-fns k] (:run spec))
             (get-in db' [:hooks k])))
         def-cmd-fn
         (fn [line args & [by]]
           (ensure-writable!)
           (let [cur-st (get-state)
                 ctx-str (or (ctx-now) "default")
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
             (let [db' (transact-one! cur-st host
                                      {:op :def-command :plugin p-str :name c-str
                                       :spec spec :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})
                   cmd-key (str p-str "/" c-str)]
               (when handler
                 (swap! cur-st assoc-in [:handlers cmd-key] handler))
               (get-in db' [:commands cmd-key]))))
         expand-rel
         (fn [ns-sym referred-helpers r form env args resolver]
           (let [line (or (:line (meta form)) 0)
                 opts (session-resolve-opts ns-sym referred-helpers reserved-syms active-scope active-aliases active-canon active-shape-aliases (:db @(get-state)) false)]
             (when-not (= 2 (count args))
               (err/raise :session/arity
                          (str "relation `" r "` takes 2 arguments, got " (count args))
                          {:relation (str r) :arity (count args) :line line}))
             (let [[a b] (map #(resolve/arg-form opts env resolver %) args)]
               (list 'kimun.session.impl/assert line (list 'quote r) a b (form-note form)))))
         expand-rel-as
         (fn [r form env args resolver]
           (let [ns-sym (symbol (or (ctx-now) "kimun.session"))]
             (expand-rel ns-sym #{} r form env args resolver)))
         expand-def-rel
         (fn [ns-sym referred-helpers form env args resolver]
           (let [line (or (:line (meta form)) 0)
                 opts-r (session-resolve-opts ns-sym referred-helpers reserved-syms active-scope active-aliases active-canon active-shape-aliases (:db @(get-state)) false)]
             (when-not (<= 2 (count args) 3)
               (err/raise :session/arity
                          (str "`def-relation` takes 2 or 3 arguments (name, docstring, optional {:kind ...}), got " (count args))
                          {:arity (count args) :line line}))
             (let [[r doc opts] args]
               (if (and (symbol? r) (nil? (namespace r)) (not (contains? env r)))
                 (let [qname (if qualify-rel? (symbol (str ns-sym) (str r)) r)
                       def-call (list 'kimun.session.impl/def-relation line (list 'quote r) doc opts (form-by form))]
                   (if (contains? gate/no-local-macro-syms r)
                     def-call
                     (list 'do
                           (list 'let ['res def-call]
                                 (list 'defmacro r '[& args]
                                       (list 'kimun.session.impl/expand-rel (list 'quote ns-sym) (list 'quote referred-helpers) (list 'quote qname) '&form '&env 'args 'resolve))
                                 'res))))
                 (list 'kimun.session.impl/def-relation
                       line
                       (resolve/arg-form opts-r env resolver r)
                       doc
                       opts
                       (form-by form))))))
         expand-assert
         (fn [ns-sym referred-helpers form env args resolver]
           (let [line (or (:line (meta form)) 0)
                 opts (session-resolve-opts ns-sym referred-helpers reserved-syms active-scope active-aliases active-canon active-shape-aliases (:db @(get-state)) false)]
             (when-not (= 3 (count args))
               (err/raise :session/arity
                          (str "`assert-prop` takes 3 arguments (r a b), got " (count args))
                          {:arity (count args) :line line}))
             (let [[r a b] args
                   r' (cond
                        (and (symbol? r)
                             (not (contains? env r))
                             (or (some? (namespace r))
                                 (let [v (resolver r)] (or (nil? v) (:macro (meta v))))))
                        (list 'quote (symbol (or (resolve/resolve-name (:scope opts) r) (str r))))

                        :else r)]
               (list 'kimun.session.impl/assert
                     line
                     r'
                     (resolve/arg-form opts env resolver a)
                     (resolve/arg-form opts env resolver b)
                     (form-note form)))))
         expand-def-type
         (fn [ns-sym referred-helpers form env args resolver]
           (let [line (or (:line (meta form)) 0)
                 opts (session-resolve-opts ns-sym referred-helpers reserved-syms active-scope active-aliases active-canon active-shape-aliases (:db @(get-state)) false)]
             (when-not (= 2 (count args))
               (err/raise :session/arity "`def-type` takes 2 arguments (name spec)" {:arity (count args) :line line}))
             (list 'kimun.session.impl/def-type
                   line
                   (resolve/name-arg-form opts env resolver (first args))
                   (second args)
                   (form-by form))))
         expand-type-of
         (fn [ns-sym referred-helpers form env args resolver]
           (let [line (or (:line (meta form)) 0)
                 opts (session-resolve-opts ns-sym referred-helpers reserved-syms active-scope active-aliases active-canon active-shape-aliases (:db @(get-state)) true)]
             (when-not (= 2 (count args))
               (err/raise :session/arity "`type-of` takes 2 arguments (target type-name)" {:arity (count args) :line line}))
             (list 'kimun.session.impl/type-of
                   line
                   (resolve/arg-form opts env resolver (first args))
                   (resolve/name-arg-form opts env resolver (second args))
                   (form-by form))))
         store-ns-fn
         (fn [op line prefix opts & [by]]
           (ensure-writable!)
           (let [[p iri] (gate/check-store-ns-args line prefix opts)]
             (transact-one! (get-state) host
                            {:op op :prefix p :iri iri
                             :context (ctx-now) :at (at-now line) :how (ns-how) :by (ns-by by)})))
         node-shape-fn
         (fn [line shape-val kvs & [by]]
           (ensure-writable!)
           (let [s-node (node-of shape-val)
                 root-p (assert-fn line "vocab.rdf/type" s-node {:term "vocab.sh/NodeShape"} by)]
             (doseq [[i pair] (map-indexed vector kvs)
                     [r a b] (shape-form/shape-statements gate/sha256-hex20 s-node (str (:id root-p) "/" i) pair)]
               (assert-fn line r a b by))
             root-p))
         expand-node-shape
         (fn [ns-sym referred-helpers form env args resolver]
           (let [line (or (:line (meta form)) 0)
                 opts (session-resolve-opts ns-sym referred-helpers reserved-syms active-scope active-aliases active-canon active-shape-aliases (:db @(get-state)) false)]
             (when-not (= 2 (count args))
               (err/raise :session/arity (str "`sh/NodeShape` takes 2 arguments (shape spec-map), got " (count args))
                          {:arity (count args) :line line}))
             (let [[s-sym spec] args]
               (when-not (map? spec)
                 (err/raise :session/invalid-arg "`sh/NodeShape` second argument must be a map" {:got (pr-str spec) :line line}))
               (let [s-form (resolve/arg-form opts env resolver s-sym)
                     kvs (mapv (fn [[k v]]
                                 [(gate/expand-shape-key (:aliases opts) k)
                                  (resolve/expand-shape-val opts env resolver v)])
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
          (let [line (or (:line (meta form)) 0)
                opts (session-resolve-opts ns-sym referred-helpers reserved-syms active-scope active-aliases active-canon active-shape-aliases (:db @(get-state)) false)]
            (when-not (= 3 (count args))
              (err/raise :session/arity "`def-view` takes 3 arguments (name doc spec)" {:arity (count args) :line line}))
            (list 'kimun.session.impl/def-view
                  line
                  (resolve/name-arg-form opts env resolver (first args))
                  (second args)
                  (nth args 2)
                  (form-by form))))
        expand-def-projection
        (fn [ns-sym referred-helpers form env args resolver]
          (let [line (or (:line (meta form)) 0)
                opts (session-resolve-opts ns-sym referred-helpers reserved-syms active-scope active-aliases active-canon active-shape-aliases (:db @(get-state)) false)]
            (when-not (= 3 (count args))
              (err/raise :session/arity "`def-projection` takes 3 arguments (name doc spec)" {:arity (count args) :line line}))
            (list 'kimun.session.impl/def-projection
                  line
                  (resolve/name-arg-form opts env resolver (first args))
                  (second args)
                  (resolve/expand-projection-spec opts env resolver (nth args 2))
                  (form-by form))))
        expand-def-plugin
        (fn [ns-sym referred-helpers form env args resolver]
          (let [line (or (:line (meta form)) 0)
                opts (session-resolve-opts ns-sym referred-helpers reserved-syms active-scope active-aliases active-canon active-shape-aliases (:db @(get-state)) false)]
            (when-not (= 2 (count args))
              (err/raise :session/arity "`def-plugin` takes 2 arguments (name spec)" {:arity (count args) :line line}))
            (list 'kimun.session.impl/def-plugin
                  line
                  (resolve/name-arg-form opts env resolver (first args))
                  (second args)
                  (form-by form))))
        expand-def-hook
        (fn [ns-sym referred-helpers form env args resolver]
          (let [line (or (:line (meta form)) 0)
                opts (session-resolve-opts ns-sym referred-helpers reserved-syms active-scope active-aliases active-canon active-shape-aliases (:db @(get-state)) false)]
            (when-not (= 3 (count args))
              (err/raise :session/arity "`def-hook` takes 3 arguments (name doc spec)" {:arity (count args) :line line}))
            (list 'kimun.session.impl/def-hook
                  line
                  (resolve/name-arg-form opts env resolver (first args))
                  (second args)
                  (quote-hook-when (nth args 2))
                  (form-by form))))
        expand-def-cmd
        (fn [ns-sym referred-helpers form env args resolver]
          (let [line (or (:line (meta form)) 0)
                opts (session-resolve-opts ns-sym referred-helpers reserved-syms active-scope active-aliases active-canon active-shape-aliases (:db @(get-state)) false)
                n (count args)]
            (when-not (<= 2 n 4)
              (err/raise :session/arity "`def-command` takes 2 to 4 arguments" {:arity n :line line}))
            (let [qargs (case n
                          2 [(resolve/name-arg-form opts env resolver (first args)) (second args)]
                          3 [(resolve/name-arg-form opts env resolver (first args))
                             (resolve/name-arg-form opts env resolver (second args))
                             (nth args 2)]
                          4 [(resolve/name-arg-form opts env resolver (first args))
                             (resolve/name-arg-form opts env resolver (second args))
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
        quote-q-arg
        (fn [env a]
          (if (map? a)
            (let [qsym (fn [x] (if (and (symbol? x) (not (contains? env x))) (list 'quote x) x))]
              (cond-> a
                (symbol? (:vocab a)) (update :vocab qsym)
                (symbol? (:r a)) (update :r qsym)
                (symbol? (:context a)) (update :context qsym)
                (vector? (:requires a)) (update :requires #(mapv qsym %))))
            (quote-datalog-arg a)))
        expand-q
        (fn [env args]
          (if (empty? args)
            (list 'kimun.session.impl/q)
            (list* 'kimun.session.impl/q (map #(quote-q-arg env %) args))))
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
          ([] (db/q (:db @(get-state)) nil))
          ([pattern & inputs]
           (if (and (vector? pattern) (some #{:find} pattern))
             (apply (state-query (get-state)) pattern inputs)
             (let [db (:db @(get-state))]
               (db/q db (resolve/resolve-query-pattern db @active-scope pattern))))))
        d-q-fn
        (fn [query & inputs]
          (apply (state-query (get-state)) query inputs))
        d-pull-fn
        (fn [pattern eid]
          (graph-query/pull (view-of (get-state)) pattern eid))
        d-schema-fn
        (fn [] datalog/kimun-schema)
        d-backend-fn
        (fn [] (backend (get-state)))
        d-transact-fn
        (fn [tx]
          (ensure-writable!)
          (let [cur-st (get-state)
                items (vec tx)]
            (when-not (and (seq items) (every? #(and (map? %) (contains? % :op)) items))
              (err/raise :session/invalid-arg
                         "in-memory `d-transact!` expects kernel op maps `{:op ...}`"
                         {:tx items}))
            (let [db (session-write! cur-st #(db/transact % host items))]
              {:backend (backend cur-st)
               :propositions (count (:propositions db))})))]
    {'assert            assert-fn
     'def-relation      def-rel-fn
     'def-type          def-type-fn
     'type-of           type-of-fn
     'def-plugin        def-plugin-fn
     'def-view          def-view-fn
     'def-projection    def-proj-fn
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
     'expand-rel-as         expand-rel-as
     'ambiguous-name        (fn [form sym-str cands]
                              (err/raise :declare/ambiguous-name
                                         (str "ambiguous unqualified name `" sym-str "` in context `" (ctx-now) "`: defined in "
                                              (str/join ", " cands) "; qualify with a prefix or set {:vocab ...}")
                                         {:symbol sym-str :context (ctx-now) :candidates cands :line (or (:line (meta form)) 0)}))
     'ambiguous-prefix      (fn [form prefix sym-str cands]
                              (err/raise :declare/ambiguous-prefix
                                         (str "ambiguous prefix `" prefix "` in context `" (ctx-now) "`: matches "
                                              (str/join ", " cands) "; add an explicit `:as` alias")
                                         {:prefix prefix :symbol sym-str :context (ctx-now) :candidates cands :line (or (:line (meta form)) 0)}))
     'expand-def-rel        expand-def-rel
     'expand-assert         expand-assert
     'expand-def-type       expand-def-type
     'expand-type-of        expand-type-of
     'expand-def-plugin     expand-def-plugin
     'expand-def-view       expand-def-view
     'expand-def-projection expand-def-projection
     'expand-def-hook       expand-def-hook
     'expand-def-cmd        expand-def-cmd
     'expand-store-namespace (fn [form args] (expand-store-ns 'kimun.session.impl/store-namespace form args))
     'expand-store-link     (fn [form args] (expand-store-ns 'kimun.session.impl/store-link form args))
     'node-shape            node-shape-fn
     'expand-node-shape     expand-node-shape
     'expand-q              (fn [env args] (expand-q env args))
     'expand-d-q        expand-d-q
     'expand-d-pull     expand-d-pull})))

(defn- query-fns
  "Builds read-only DB query and node constructor functions bound to `state`.
   `state` may be an atom or a zero-arg thunk returning the active state atom.
   `extra-m` are the session's `:extra-fns`: its `validate-shapes`, when there is
   one, judges the SCXML transitions guarded by SHACL."
  [state extra-m]
  (let [get-state (if (fn? state) state (constantly state))
        validate-shapes (get extra-m 'validate-shapes)
        scxml-opts (fn []
                     (cond-> {:query-fn (state-query (get-state))}
                       validate-shapes (assoc :shape-results (fn [] (:results (validate-shapes))))))]
    {'at         (fn [path & locator]
                   (when-not (string? path)
                     (err/raise :session/invalid-arg "`at` needs a string path" {:path path}))
                   {:anchor {:path path :locator (vec locator)}})
     'files      (fn [pattern]
                   (when-not (and (string? pattern) (not (str/blank? pattern)))
                     (err/raise :session/invalid-arg "`files` needs a non-empty string pattern" {:pattern pattern}))
                   {:files pattern})
     'generated  (fn ([path] {:generated {:path (str path)}})
                   ([path _recipe] {:generated {:path (str path)}})
                   ;; generation by members (declare, 2026-12-15): the files node
                   ;; arrives evaluated as {:files pattern}
                   ([files-node _path-fn _recipe] {:generated {:path-pattern (str (:files files-node))}}))
     'reading    (fn [_conjunto _reader] nil)
     'd-schema   (fn [] datalog/kimun-schema)
     'd-backend  (fn [] (backend (get-state)))
     'd-transact! (fn [tx]
                    (throw (ex-info "d-transact! must be invoked through session impl" {:tx tx})))
     'about      (fn ([target] (db/about (:db @(get-state)) (if (symbol? target) (str target) target)))
                   ([target opts] (db/about (:db @(get-state)) (if (symbol? target) (str target) target) opts)))
     'about-path (fn [path] (db/about-path (:db @(get-state)) path match-glob?))
     'terms      (fn [] (db/terms (:db @(get-state))))
     'typed      (fn ([] (db/typed-nodes (:db @(get-state))))
                   ([opts] (db/typed-nodes (:db @(get-state)) opts)))
     'types      (fn [] (db/types (:db @(get-state))))
     'plugins    (fn [] (db/plugins (:db @(get-state))))
     'commands   (fn ([] (db/commands (:db @(get-state))))
                   ([plugin] (db/commands (:db @(get-state)) plugin)))
     'relations  (fn [] (db/relations (:db @(get-state))))
     'views      (fn [] (db/views (:db @(get-state))))
     'projections (fn [] (db/projections (:db @(get-state))))
     'shape-violations (fn ([ctx] (if *shape-violations-fn* (*shape-violations-fn* ctx nil) []))
                         ([ctx shape-name] (if *shape-violations-fn* (*shape-violations-fn* ctx shape-name) [])))
     'declaration-errors (fn [] (vec (or (:declaration-errors @(get-state)) [])))
     'scxml-machines (fn [] (scxml/machines (:db @(get-state))))
     'scxml-current-state (fn [machine subject] (scxml/current-state (:db @(get-state)) machine subject))
     'scxml-transition (fn
                         ([machine subject event] (scxml/transition (:db @(get-state)) machine subject event (scxml-opts)))
                         ([machine subject event opts] (scxml/transition (:db @(get-state)) machine subject event (merge (scxml-opts) opts))))
     'scxml-on-retract (fn [machine subject] (scxml/on-retract (:db @(get-state)) machine subject (scxml-opts)))
     'scxml-undo (fn [machine subject] (scxml/undo (:db @(get-state)) machine subject))
     'scxml-check-change (fn
                           ([] (scxml/check-changes (:db @(get-state))))
                           ([prop-or-id] (scxml/check-change (:db @(get-state)) prop-or-id)))
     'summary    (fn [] (db/summary (:db @(get-state))))
     'help       (fn [] sdk/help-entries)}))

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
    (str "(defmacro def-projection [& args] (kimun.session.impl/expand-def-projection '" ns-sym " '" (pr-str referred-helpers) " &form &env args resolve))")
    (str "(defmacro def-command [& args] (kimun.session.impl/expand-def-cmd '" ns-sym " '" (pr-str referred-helpers) " &form &env args resolve))")
    (str "(defmacro def-hook [& args] (kimun.session.impl/expand-def-hook '" ns-sym " '" (pr-str referred-helpers) " &form &env args resolve))")
    "(defmacro store-namespace [& args] (kimun.session.impl/expand-store-namespace &form args))"
    "(defmacro store-link [& args] (kimun.session.impl/expand-store-link &form args))"
    "(defmacro q [& args] (kimun.session.impl/expand-q &env args))"
    "(defmacro d-q [& args] (kimun.session.impl/expand-d-q args))"
    "(defmacro d-pull [& args] (kimun.session.impl/expand-d-pull args))"]))

(defn- make-sci-session
  "Creates the pinned `sci` context and namespace for interactive `eval!`."
  [state host active-ctx active-at extra-fns allow-writes?]
  (let [ns-sym 'kimun.session
        extra-m (or extra-fns {})
        impl (session-impl-fns state host active-ctx active-at false (set (keys extra-m)) allow-writes?)
        q-fns (merge extra-m (query-fns state extra-m) {'d-transact! (get impl 'd-transact!)})
        ctx (sci/init {:classes {:allow []}
                       :readers literal/tag-reader
                       :deny gate/denied-symbols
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

(clojure.core/declare load-sources!)

(defn- include-file-sources
  "Splits `:include-files` relative to `root` into `{:sources [...] :missing [...]}`
   so existing files are loaded and missing ones become `:include/missing` findings."
  [root include-files]
  (if (and root (seq include-files))
    (reduce (fn [acc f]
              (let [p (if (fs/absolute? f) (fs/path f) (fs/path root f))]
                (if (fs/regular-file? p)
                  (update acc :sources conj {:file (str f) :text (slurp (str p))})
                  (update acc :missing conj {:kind :include/missing
                                             :file (str f)
                                             :line 0
                                             :message (str "included file not found: " f)
                                             :data {:file (str f)}}))))
            {:sources [] :missing []}
            include-files)
    {:sources [] :missing []}))

(defn- populate-state!
  "Populates `target-state` atom with `base-plugins`, `sources`, `include-files`,
   `post-source-ops`, and optional `post-db-fn` under `host`. When `:tolerant?`
   is true, broken/missing files are isolated in `:declaration-errors`."
  [target-state host root extra-m {:keys [base-plugins sources include-files post-source-ops post-db-fn tolerant? live-state eval-cache]}]
  (let [target-session {:state target-state :live-state (or live-state target-state) :host host :extra-fns extra-m :eval-cache eval-cache}
        opts {:tolerant? (boolean tolerant?)}]
    (swap! target-state assoc :declaration-errors [])
    (when (seq base-plugins)
      (load-base-plugins! target-state host base-plugins))
    (when (seq sources)
      (load-sources! target-session sources opts))
    (let [{inc-sources :sources inc-missing :missing} (include-file-sources root include-files)]
      (when (and tolerant? (seq inc-missing))
        (swap! target-state update :declaration-errors (fnil into []) inc-missing))
      (when (and (not tolerant?) (seq inc-missing))
        (let [m (first inc-missing)]
          (err/raise :include/missing (:message m) (:data m))))
      (when (seq inc-sources)
        (load-sources! target-session inc-sources opts)))
    (when (or (seq sources) (seq include-files))
      (when-let [h-ops (seq (hierarchy/calculated-ops (:db @target-state)))]
        (swap! target-state update :db #(db/transact % host h-ops))))
    (when (seq post-source-ops)
      (swap! target-state update :db #(db/transact % host post-source-ops)))
    (when post-db-fn
      (when-let [{:keys [ops state-extra]} (post-db-fn (:db @target-state))]
        (when (seq ops)
          (swap! target-state update :db #(db/transact % host ops)))
        (when (seq state-extra)
          (swap! target-state merge state-extra))))))

(defn publish!
  "Publishes what the files say, the one place a session does: `delta` is `{:db
   :retract-sources :activity :watermark :full-sync?}`, without `:db` when only the
   activity is new (the store builds on what it took before). A session without
   store only keeps the activity; one that is not open takes nothing."
  [{:keys [state]} {:keys [db activity] :as delta}]
  (let [{:keys [open? store]} @state]
    (cond
      (not open?) nil
      store (graph-store/enqueue! store db (dissoc delta :db))
      activity (swap! state update :activities (fnil conj []) activity)))
  nil)

(defn activities
  "The `prov:Activity` records of `session`, sorted by `:at`: the stored ones, or
   without store those of this session."
  [{:keys [state]}]
  (let [{:keys [store] :as s} @state]
    (if store
      (graph-store/activities store)
      (vec (sort-by :at (:activities s))))))

(defn backend-kind
  "`:database` or `:memory`."
  [{:keys [state]}]
  (backend state))

(defn store-warnings
  "Strings saying what the store of `session` could not keep."
  [{:keys [state]}]
  (if-let [e (some-> (:store @state) graph-store/store-error)]
    [(str "not stored in the database: " e)]
    []))

(defn- hydrate-closures!
  "Registers runtime handler and hook closures into `state` from `base-plugins`
   and `sources` without overwriting pre-hydrated `hydrated-db` propositions."
  [state host root extra-m base-plugins sources include-files hydrated-db tolerant? eval-cache]
  (let [base-staging (atom {:db (db/empty-db) :handlers {} :hook-fns {} :declaration-errors []})]
    (when (seq base-plugins)
      (load-base-plugins! base-staging host base-plugins))
    (swap! state update :handlers merge (:handlers @base-staging))
    (let [{inc-missing :missing} (include-file-sources root include-files)
          _ (when (and tolerant? (seq inc-missing))
              (swap! state update :declaration-errors (fnil into []) inc-missing))
          needs-source-fns? (and (seq sources)
                                 (or (seq (:hooks hydrated-db))
                                     (some #(not= "base" (:context (val %))) (:commands hydrated-db))))]
      (when needs-source-fns?
        (let [src-staging (atom {:db (:db @base-staging) :handlers {} :hook-fns {} :declaration-errors []})]
          (load-sources! {:state src-staging :live-state state :host host :extra-fns extra-m :eval-cache eval-cache}
                         sources
                         {:tolerant? (boolean tolerant?)})
          (swap! state (fn [s]
                         (-> s
                             (update :handlers merge (:handlers @src-staging))
                             (update :hook-fns merge (:hook-fns @src-staging))
                             (update :declaration-errors (fnil into []) (:declaration-errors @src-staging))))))))))

(defn open
  "Creates a live stateful Kernel REPL session holding an isolated state atom
   and pinned `sci` context. `opts`: `:host`, `:root`, `:base-plugins`,
   `:sources`, `:include-files`, `:post-source-ops`, `:post-db-fn`, `:extra-fns`
   (symbol->fn map merged into `kimun.session`), `:allow-writes?` (default true),
   `:tolerant?` (default false — isolate broken declarations and missing
   `:include-files` into `:declaration-errors`), `:store` (an open one of
   `kimun.graph-store`, which `close!` releases; none: in memory), `:hydrated-db`,
   `:watermark`, `:eval-cache` (the evaluations of declaration files to share, those
   of the process by default), and `:skip-sync?` (do not publish the db it opens with)."
  ([] (open {}))
  ([{:keys [host root base-plugins sources include-files post-source-ops post-db-fn
            extra-fns allow-writes? hydrated-db watermark skip-sync? state-extra tolerant? store eval-cache]
     :or {allow-writes? true tolerant? false}}]
   (let [h (or host host-default/host)
         extra-m (or extra-fns {})
         state (atom (cond-> {:db (or hydrated-db (db/empty-db))
                              :handlers {}
                              :hook-fns {}
                              :declaration-errors []
                              :tolerant? (boolean tolerant?)}
                       (seq state-extra) (merge state-extra)))
         active-ctx (atom "kimun.session")
         active-at (atom nil)
         {:keys [ctx eval-ns ns-sym]} (make-sci-session state h active-ctx active-at extra-m (boolean allow-writes?))
         session {:state state
                  :host h
                  :root root
                  :base-plugins (vec base-plugins)
                  :extra-fns extra-m
                  :eval-cache eval-cache
                  :ctx ctx
                  :eval-ns eval-ns
                  :ns-sym ns-sym
                  :active-ctx active-ctx
                  :active-at active-at}]
     (if hydrated-db
       (hydrate-closures! state h root extra-m base-plugins sources include-files hydrated-db (boolean tolerant?) eval-cache)
       (populate-state! state h root extra-m
                        {:base-plugins base-plugins
                         :sources sources
                         :include-files include-files
                         :post-source-ops post-source-ops
                         :post-db-fn post-db-fn
                         :eval-cache eval-cache
                         :tolerant? (boolean tolerant?)}))
     (swap! state assoc :open? true :store store)
     (when-not skip-sync?
       (publish! session (cond-> {:db (:db @state) :full-sync? true}
                           watermark (assoc :watermark watermark))))
     session)))

(defn reload!
  "Rebuilds the kernel DB and handlers of live `session` from its stored
   `:base-plugins` plus new `:sources`, `:include-files`, `:post-source-ops`, and
   `:post-db-fn`, publishing it and keeping interactive session vars intact."
  ([session] (reload! session {}))
  ([{:keys [state host root base-plugins extra-fns eval-cache] :as session} opts]
   (let [tol? (if (contains? opts :tolerant?) (boolean (:tolerant? opts)) (boolean (:tolerant? @state)))
         staging (atom {:db (db/empty-db) :handlers {} :hook-fns {} :declaration-errors [] :tolerant? tol?})]
     (populate-state! staging host root extra-fns
                      (assoc opts :base-plugins base-plugins :tolerant? tol? :live-state state :eval-cache eval-cache))
     (let [{:keys [db]}
           (swap! state (fn [s]
                          (-> s
                              (dissoc :file-db :session-steps)
                              (assoc :db (:db @staging)
                                     :handlers (:handlers @staging)
                                     :hook-fns (:hook-fns @staging)
                                     :declaration-errors (:declaration-errors @staging)
                                     :projection-report (:projection-report @staging)))))]
       (publish! session {:db db :full-sync? true})
       (db/summary db)))))

(defn query-fn
  "The function `[query & inputs]` that answers Datalog over the db `session` sees,
   for what evaluates queries outside its `sci` context (hooks, views, machines)."
  [{:keys [state]}]
  (state-query state))

(defn close!
  "Closes the query view and releases the store of `session`; a query after this
   raises."
  [{:keys [state]}]
  (let [view (or (:view @state) (graph-query/open))]
    (graph-query/close! view)
    (swap! state assoc :view view))
  (let [[{:keys [store]} _] (swap-vals! state dissoc :store :open?)]
    (some-> store graph-store/release-store!))
  nil)

(defn snapshot
  "Returns a pure immutable snapshot `{:db db :handlers #{cmd-keys}
   :declaration-errors [...]}` of `session`."
  [session]
  (let [{:keys [db handlers declaration-errors]} @(:state session)]
    {:db db
     :handlers (into #{} (keys handlers))
     :declaration-errors (vec (or declaration-errors []))}))

(defn- unwrap-error
  "Re-throws domain `:db/*`, `:repl/*`, `:session/*`, `:datalog/*`, `:database/*`,
   `:eval/*`, `:path/*`, `:file/*`, `:author/*`, `:authoring/*`, `:declare/*`, `:cli/*`,
   `:types/*`, `:plugins/*`, `:ref/*`, `:view/*`, `:notation/*`, `:export/*`, `:support/*`, `:action/*`, `:graph/*`, `:semantic/*` or `:edit/*` ex-info if present in cause chain, otherwise
   raises `:session/eval` or `:session/syntax`."
  [e]
  (let [domain (loop [x e]
                 (cond
                   (nil? x) nil
                   (some-> (ex-data x) :type namespace
                           (#{"db" "repl" "session" "datalog" "database"
                              "eval" "path" "file" "author" "authoring" "declare"
                              "cli" "types" "plugins" "ref" "view" "projection" "notation" "export" "support"
                              "action" "graph" "semantic" "edit" "persist"})) x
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

(defn- unwrap-domain
  "Returns the domain `ex-info` wrapped inside `e` without throwing."
  [e]
  (try
    (unwrap-error e)
    (catch Throwable u u)))

(defn- keep-functions
  "`s` with the handlers and the hook functions that `ops` carry: the graph keeps the data of
   a command and of a hook, the session what runs."
  [s ops]
  (reduce (fn [s {:keys [op plugin name handler spec]}]
            (cond
              (and (= :def-command op) handler) (assoc-in s [:handlers (str plugin "/" name)] handler)
              (= :def-hook op) (assoc-in s [:hook-fns name] (:run spec))
              :else s))
          s ops))

(defn- queries-for
  "What a declaration file may call once loaded, answered by the session of `state`."
  [state host extra-fns]
  (let [impl (session-impl-fns state host (atom nil) (atom nil) false (set (keys extra-fns)) true)]
    (-> (merge extra-fns
               (query-fns state extra-fns)
               (select-keys impl ['q 'd-q 'd-pull 'd-transact!]))
        (dissoc 'at 'files 'generated 'reading))))

(defn- read-sources
  "What `sources` declare (`kimun.declaration/read-sources`). Their handlers and hooks query
   the session of `live`, and what they declare when they run is said in it."
  [live host extra-fns eval-cache sources tolerant?]
  (declare/read-sources host sources
                        {:tolerant? tolerant?
                         :eval-cache (or eval-cache declare/eval-cache*)
                         :query-fns (queries-for live host extra-fns)
                         :after-load (fn [op]
                                       (session-write! live #(db/transact % host [op]))
                                       (swap! live keep-functions [op]))}))

(defn- say-results
  "Says over `db` what the file `results` declare, leaving out the vocabularies it already has.
   The relations of every vocabulary go first, because they use each other's. Returns `{:db
   :ops :errors}`; with `tolerant?` a file whose ops do not hold is left out whole and named in
   `:errors`, else its error is raised."
  [db host results tolerant?]
  (let [known (into #{} (map :context) (vals (:relations db)))
        vocab? #(gate/vocab-context? (symbol (:context %)))
        vocab-ops (into [] (comp (filter vocab?) (remove #(contains? known (:context %))) (mapcat declare/ops)) results)
        names? #(contains? #{:def-context :def-relation} (:op %))]
    (reduce (fn [acc [file ops]]
              (try
                (-> acc
                    (update :db db/transact host ops)
                    (update :ops into ops))
                (catch clojure.lang.ExceptionInfo e
                  (when-not tolerant? (throw e))
                  (update acc :errors conj (gate/ex->decl-error file e)))))
            {:db db :ops [] :errors []}
            (cons [nil (into (filterv names? vocab-ops) (remove names?) vocab-ops)]
                  (map (juxt :file declare/ops) (remove vocab? results))))))

(defn load-sources!
  "Reads the governed source declarations `[{:file :text}]` and says them into `session`, all
   or nothing: assertions, definitions, handlers and hooks. Pass `{:tolerant? true}` to isolate
   broken files and record structured `:declaration-errors` instead of aborting."
  ([session sources] (load-sources! session sources {}))
  ([{:keys [state live-state host extra-fns eval-cache]} sources {:keys [tolerant?]}]
   (let [{:keys [results errors]} (read-sources (or live-state state) host extra-fns eval-cache sources tolerant?)
         {:keys [db ops] :as said} (say-results (:db @state) host results tolerant?)
         ;; One contribution policy or none: two :decide hooks would leave nobody
         ;; knowing who decided (action/ambiguous-policy, and nothing is committed).
         refused (into [] (keep (fn [check!]
                                  (try (check! db) nil
                                       (catch Throwable e
                                         (when-not tolerant? (throw e))
                                         (gate/ex->decl-error nil (unwrap-domain e))))))
                       [hooks/check-policy! typed-document/validate-projections!])
         errs (-> (vec errors) (into (:errors said)) (into refused))]
     (swap! state (fn [s]
                    (cond-> (-> s (assoc :db db) (keep-functions ops))
                      tolerant? (update :declaration-errors (fnil into []) errs)
                      (:open? s) (-> (assoc :file-db (or (:file-db s) (:db s)))
                                     (update :session-steps (fnil conj [])
                                             #(:db (say-results % host results tolerant?)))))))
     (cond-> {:files (mapv :file sources)
              :summary (db/summary (:db @state))}
       tolerant? (assoc :declaration-errors errs)))))

(defn ensure-vocab!
  "Says the compiled vocabulary `vocab.<prefix>` (including `vocab.canon`), and those it
   requires, into live `session` if not yet present. Returns true when loaded, false if
   already loaded or unknown."
  [{:keys [state host]} prefix]
  (let [c-sym (symbol (if (str/starts-with? (str prefix) "vocab.")
                        (str prefix)
                        (str "vocab." prefix)))
        source (when-not (contains? (db/contexts (:db @state)) (str c-sym))
                 (gate/load-vocab-source c-sym))]
    (when source
      (let [{:keys [results]} (declare/read-sources host [source] {:eval-cache true})]
        (session-write! state #(:db (say-results % host results false)))))
    (some? source)))

(defn hook-fn
  "The `:run` function of the hook named `hook-name` declared in `session`, or
   nil (the database keeps the hook without it, as it keeps commands without
   their handlers)."
  [session hook-name]
  (get-in @(:state session) [:hook-fns hook-name]))

(defn file-db
  "The db the project files say: `(:db (snapshot session))` without what was
   transacted or loaded in the session only."
  [{:keys [state]}]
  (let [s @state]
    (or (:file-db s) (:db s))))

(defn transact!
  "Applies kernel `ops` (`{:op :assert ...}` maps, e.g. the `:calculated`
   propositions of a hook) to the live db of `session`; returns the new db. Nothing
   is written to disk or published, and a `reload!` drops them."
  [{:keys [state host]} ops]
  (session-write! state #(db/transact % host ops)))

(defn apply-incremental!
  "Takes `db-after`, the `file-db` of `session` brought up to date by an
   incremental source-file update, as what the files say: publishes it with
   `delta` (`{:retract-sources :activity :watermark}`), without reloading
   declarations, and says again over it what was said in the session. Returns the
   new live db."
  [{:keys [state] :as session} db-after delta]
  (let [{:keys [db]}
        (swap! state (fn [{:keys [session-steps] :as s}]
                       (cond-> (assoc s :db (reduce (fn [d step] (step d)) db-after session-steps))
                         session-steps (assoc :file-db db-after))))]
    (publish! session (assoc delta :db db-after))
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

(defn box-db
  "The live db of the session held in the atom `session-box`."
  [session-box]
  (:db (snapshot @session-box)))
