(ns kimun.session.session
  "Stateful Ring 2 live Kernel REPL session powered by `sci.core` and
   `kimun.graph.db`. Evaluates S-expressions inside a namespace-pinned,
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
            [kimun.datom-mapping.interface.datalog :as datalog]
            [kimun.action.interface.hooks :as hooks]
            [kimun.graph.interface.db :as db]
            [kimun.graph.interface.hierarchy :as hierarchy]
            [kimun.graph.interface.names :as names]
            [kimun.kernel.interface.err :as err]
            [kimun.proposition.interface :as props]
            [kimun.name-resolution.interface.gate :as gate]
            [kimun.name-resolution.interface.resolve :as resolve]
            [kimun.typed-document.interface :as typed-document]
            [kimun.scxml.interface :as scxml]
            [kimun.session.sdk :as sdk]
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

(defn- literal-relations
  "The relations a Datalog `query` and its rules write as constants."
  [query inputs]
  (->> (tree-seq coll? seq [query (filter #(and (vector? %) (every? vector? %)) inputs)])
       (keep (fn [c]
               (when (and (vector? c) (= 3 (count c)) (= :prop/r (second c)) (string? (nth c 2)))
                 (nth c 2))))))

(defn- check-relations!
  "Raises `:graph/unknown-relation` for the first of `wanted` that `db` neither declares
   nor uses."
  [db wanted]
  (when (seq wanted)
    (let [known (into (set (map str (concat (keys (:relations db))
                                            hierarchy/subclass-relations
                                            ["isa"])))
                      (map :r)
                      (:propositions db))]
      (when-let [r (first (remove known wanted))]
        (let [similar (names/similar r known)]
          (err/raise :graph/unknown-relation
                     (names/and-similar (str "no relation " (pr-str r) " is declared or used") similar)
                     (cond-> {:relation r} (seq similar) (assoc :similar similar))))))))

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

(defn- recorded
  "What `db` keeps of `op`, just said over `before`: its proposition or its definition."
  [before db host {:keys [op r a b target type context name plugin relation prefix] :as said}]
  (case op
    (:assert :bind-type)
    (if (> (count (:propositions db)) (count (:propositions before)))
      (peek (:propositions db))
      (let [[r a b] (if (= :bind-type op) ["isa" target {:term type}] [r a b])]
        (get-in db [:propositions (get-in db [:prop-index (db/proposition-id host {:r r :a a :b b :context context})])])))
    :def-relation (get-in db [:relations (if context (str context "/" relation) relation)])
    :def-type (get-in db [:types name])
    :def-plugin (get-in db [:plugins name])
    :def-command (get-in db [:commands (str plugin "/" name)])
    :def-view (get-in db [:views name])
    :def-projection (get-in db [:projections name])
    :def-hook (get-in db [:hooks name])
    (:def-store-namespace :def-store-link) (dissoc said :op)))

(defn- say!
  "Says `op` in the session of `state` only, with the function it carries, and returns what its
   db keeps of it."
  [state host op]
  (let [before (:db @state)
        db (session-write! state #(db/transact % host [op]))]
    (swap! state keep-functions [op])
    (recorded before db host op)))

(defn- read-only!
  "Refuses a write in a session opened without them."
  []
  (err/raise :eval/read-only "expression attempted to mutate the DB in --read-only mode" {}))

(defn- datalog?
  "True when `pattern` is a Datalog query rather than a pattern of propositions."
  [pattern]
  (boolean (or (and (vector? pattern) (some #{:find} pattern))
               (and (map? pattern) (:find pattern)))))

;; Standing cache: what stands of a db, keyed by the identity of its `:propositions` vector and
;; by which statements are not in force, at most two entries, the latest first. It keeps the
;; vector of the ones that stand, and the db made with it while the whole db is the same one,
;; so that the query index and the query view, which go by identity, are built once and not on
;; every query.
(defonce ^:private standing-cache (atom []))

(defn- told-out
  "The part of an answer that says what the standing `answer` left out of `props`, also when
   it left none out; `keep?` chooses the statements told (all of them without it)."
  ([props answer] (told-out props answer (constantly true)))
  ([props answer keep?]
   (or (props/left-out props answer keep?)
       {:as-of (:as-of answer) :at (:at answer) :count 0 :rules [] :statements []})))

(defn- standing
  "What stands in `db` at `as-of`: `{:db (only what stands) :answer (what does not, and
   why)}` — the one notion of «en pie» of the session, shared by `q` and `about` with
   `:standing true` and by the views that declare `:standing`. Validity is asked every time,
   because today moves (`statement-validity` keeps its answer a few seconds); what `:replaces`
   takes out is worked out once per graph (the cache above)."
  [state extra-fns db as-of]
  (let [props (:propositions db)
        history (fn [ids]
                  (when-let [store (:store @state)]
                    (graph-store/statement-history store ids)))
        ask (get extra-fns 'statement-validity)
        v (or (when ask (ask (cond-> {} as-of (assoc :as-of as-of))))
              (props/validity props {:as-of as-of :history (when (:store @state) history)}))
        hit (some (fn [e] (when (and (identical? (:props e) props)
                                     (= (:lapsed e) (:statements v)))
                            e))
                  @standing-cache)
        {:keys [out stands]}
        (if (and hit (identical? db (:db hit)))
          hit
          (let [out (if hit (:out hit) (:statements (props/with-replaced props v history)))
                left (if hit (:left hit) (props/in-force props {:statements out}))
                e {:db db :props props :lapsed (:statements v) :out out :left left
                   :stands (assoc db :propositions left)}]
            (swap! standing-cache (fn [c] (vec (cons e (take 1 (remove #(identical? hit %) c))))))
            e))]
    {:db stands
     :answer (assoc v :statements out)}))

(defn- query-fns
  "What an expression or a declaration file, once loaded, may call besides the words that
   declare: the queries over the db of `state`, `d-transact!` and `extra-fns`, whose
   `validate-shapes`, when there is one, judges the SCXML transitions guarded by SHACL.
   With `asked?`, what `q` and `d-q` ask is checked for relations nobody declares or uses;
   the handlers and hooks of the project files may name one that has no use yet."
  [state host extra-fns allow-writes? asked?]
  (let [validate-shapes (get extra-fns 'validate-shapes)
        ;; a statement that is not in force is still answered, and says so: the SDK function
        ;; `statement-validity`, when the session has it, knows which ones and why
        marked (fn [rows as-of]
                 (let [validity (get extra-fns 'statement-validity)
                       out (when validity (:statements (validity (cond-> {} as-of (assoc :as-of as-of)))))
                       mark-prop (fn [p] (if-let [why (get out (:id p))] (assoc p :not-in-force why) p))]
                   (if (empty? out)
                     rows
                     (mapv (fn [row]
                             (if (and (map? row) (contains? row :propositions))
                               (update row :propositions (fn [ps] (mapv mark-prop ps)))
                               (mark-prop row)))
                           rows))))
        ;; `db/q` over only what stands: every row of a join holds with standing statements alone.
        ;; The metadata says under `:not-in-force` which statements of the whole `answer` were
        ;; left out, each with why and what replaces it
        only-standing (fn [db resolved answer as-of]
                        (let [{stands :db out :answer} (standing state extra-fns db as-of)
                              answered (into [] (comp (mapcat #(if (contains? % :propositions) (:propositions %) [%]))
                                                      (distinct))
                                             answer)]
                          (with-meta (db/q stands resolved) {:not-in-force (told-out answered out)})))
        ;; `about` with `:standing true`: only the results that stand, and the answer says under
        ;; `:not-in-force` how many were left out, each with why and what replaces it
        about-fn (fn [target opts]
                   (let [db (:db @state)
                         target (if (symbol? target) (str target) target)
                         opts (if (map? opts) opts {})
                         standing? (boolean (:standing opts))
                         ans (db/about db target (dissoc opts :standing))]
                     (if-not standing?
                       ans
                       (let [merged (:answer (standing state extra-fns db (:as-of opts)))
                             out (:statements merged)
                             shown (cond-> (into [] (comp (map :proposition) (distinct)) (:results ans))
                                     (some? (:proposition-record ans)) (conj (:proposition-record ans)))
                             left (told-out shown merged)]
                         (assoc (update ans :results (fn [rs] (filterv #(not (contains? out (get-in % [:proposition :id]))) rs)))
                                :not-in-force left)))))
        datalog (fn [query & inputs]
                  (when asked?
                    (check-relations! (:db @state) (literal-relations query inputs)))
                  (apply (state-query state) query inputs))
        scxml-opts (fn []
                     (cond-> {:query-fn (state-query state)}
                       validate-shapes (assoc :shape-results (fn [] (:results (validate-shapes))))))]
   (merge
    extra-fns
    {'d-schema   (fn [] datalog/kimun-schema)
     'd-backend  (fn [] (backend state))
     'd-transact! (fn [tx]
                    (when-not allow-writes? (read-only!))
                    (let [items (vec tx)]
                      (when-not (and (seq items) (every? #(and (map? %) (contains? % :op)) items))
                        (err/raise :session/invalid-arg
                                   "in-memory `d-transact!` expects kernel op maps `{:op ...}`"
                                   {:tx items}))
                      (let [db (session-write! state #(db/transact % host items))]
                        {:backend (backend state)
                         :propositions (count (:propositions db))})))
     'q          (fn
                   ([] (marked (db/q (:db @state) nil) nil))
                   ([pattern & inputs]
                    (if (datalog? pattern)
                      (apply datalog pattern inputs)
                      (let [db (:db @state)
                            as-of (if (vector? pattern)
                                    (let [as-ofs (vec (distinct (keep :as-of pattern)))]
                                      (when (> (count as-ofs) 1)
                                        (err/raise :session/invalid-arg
                                                   (str "the patterns of a vector of q disagree on :as-of: "
                                                        (pr-str as-ofs))
                                                   {:as-of as-ofs}))
                                      (first as-ofs))
                                    (when (map? pattern) (:as-of pattern)))
                            standing? (if (vector? pattern)
                                        (let [ss (vec (distinct (keep :standing pattern)))]
                                          (when (> (count ss) 1)
                                            (err/raise :session/invalid-arg
                                                       (str "the patterns of a vector of q disagree on :standing: "
                                                            (pr-str ss))
                                                       {:standing ss}))
                                          (boolean (first ss)))
                                        (boolean (when (map? pattern) (:standing pattern))))
                            strip (fn [pat] (cond-> pat (map? pat) (dissoc :as-of :standing)))
                            resolved (cond
                                       (map? pattern) (resolve/resolve-query-pattern db nil (strip pattern))
                                       (vector? pattern) (mapv #(resolve/resolve-query-pattern db nil (strip %)) pattern)
                                       ;; nil asks for everything; what is no pattern, `db/q` refuses
                                       :else pattern)
                            answer (db/q db resolved)
                            wanted (cond
                                     (map? resolved) [(:r resolved)]
                                     (vector? resolved) (mapv :r resolved))]
                        (when asked?
                          (doseq [r wanted
                                  :when (and r (not (#{:_ '_} r)) (not (db/variable? r)))]
                            (check-relations! db [(if (keyword? r) (subs (str r) 1) (str r))])))
                        (if standing?
                          (only-standing db resolved answer as-of)
                          (marked answer as-of))))))
     'd-q        datalog
     'd-pull     (fn [pattern eid] (graph-query/pull (view-of state) pattern eid))
     'about      (fn
                   ([target] (about-fn target {}))
                   ([target opts] (about-fn target opts)))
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
     'projections (fn [] (db/projections (:db @state)))
     'shape-violations (fn ([ctx] (if *shape-violations-fn* (*shape-violations-fn* ctx nil) []))
                         ([ctx shape-name] (if *shape-violations-fn* (*shape-violations-fn* ctx shape-name) [])))
     'declaration-errors (fn [] (vec (or (:declaration-errors @state) [])))
     'scxml-machines (fn [] (scxml/machines (:db @state)))
     'scxml-current-state (fn [machine subject] (scxml/current-state (:db @state) machine subject))
     'scxml-transition (fn
                         ([machine subject event] (scxml/transition (:db @state) machine subject event (scxml-opts)))
                         ([machine subject event opts] (scxml/transition (:db @state) machine subject event (merge (scxml-opts) opts))))
     'scxml-on-retract (fn [machine subject] (scxml/on-retract (:db @state) machine subject (scxml-opts)))
     'scxml-undo (fn [machine subject] (scxml/undo (:db @state) machine subject))
     'scxml-check-change (fn
                           ([] (scxml/check-changes (:db @state)))
                           ([prop-or-id] (scxml/check-change (:db @state) prop-or-id)))
     'summary    (fn [] (db/summary (:db @state)))
     'help       (fn [] sdk/help-entries)})))

(defn- load-base-plugins!
  "Registers initial `:base-plugins` descriptors and handlers into `state`."
  [state host base-plugins]
  (doseq [p base-plugins]
    (let [p-name (name-str (:name p) "plugin name")
          p-spec (or (:spec p) (dissoc p :name :commands))
          _ (say! state host {:op :def-plugin :name p-name :spec p-spec :context "base" :at nil})
          cmds (if (map? (:commands p))
                 (for [[k v] (:commands p)] (assoc v :name (or (:name v) k)))
                 (:commands p))]
      (doseq [c cmds]
        (let [c-name (name-str (:name c) "command name")
              c-spec (or (:spec c) (dissoc c :name :handler))
              handler (or (:handler c) (:handler c-spec))]
          (say! state host (cond-> {:op :def-command :plugin p-name :name c-name :spec c-spec :context "base" :at nil}
                             (fn? handler) (assoc :handler handler))))))))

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

(defn- marked
  "`delta` with the watermark that goes with its `db`: its own, else the one the session
   keeps. A db whose files are not known is stored without one, never with another's."
  [{:keys [db watermark] :as delta} kept]
  (let [wm (or watermark kept)]
    (cond
      (nil? db) delta
      wm (assoc delta :watermark wm)
      :else (assoc delta :full-sync? true))))

(defn publish!
  "Publishes what the files say, the one place a session does: `delta` is `{:db
   :retract-sources :activity :watermark :full-sync?}`, without `:db` when only the
   activity is new (the store builds on what it took before). A `db` travels with the
   watermark of the files it was read from, in the same publication: the one of
   `delta`, else the session's. A session without store only keeps the activity; one
   that is not open takes nothing."
  [{:keys [state]} {:keys [db activity] :as delta}]
  (let [{:keys [open? store watermark]} @state]
    (cond
      (not open?) nil
      store (graph-store/enqueue! store db (dissoc (marked delta watermark) :db))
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
   `kimun.graph-store.interface`, which `close!` releases; none: in memory), `:hydrated-db`,
   `:watermark` (of the files the db is read from; or a function that answers it once
   they are read), `:eval-cache` (the evaluations of declaration files to share, those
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
         {:keys [ctx eval-ns]} (declare/interactive h {:context 'kimun.session
                                                  :query-fns (query-fns state h extra-m allow-writes? true)
                                                  :after-load (fn [op]
                                                                (when-not allow-writes? (read-only!))
                                                                (say! state h op))})
         session {:state state
                  :host h
                  :root root
                  :base-plugins (vec base-plugins)
                  :extra-fns extra-m
                  :eval-cache eval-cache
                  :ctx ctx
                  :eval-ns eval-ns}]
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
     (let [watermark (if (fn? watermark) (watermark) watermark)]
       (when watermark
         (swap! state assoc :watermark watermark))
       (when-not skip-sync?
         (publish! session {:db (:db @state) :full-sync? true})))
     session)))

(defn reload!
  "Rebuilds the kernel DB and handlers of live `session` from its stored
   `:base-plugins` plus new `:sources`, `:include-files`, `:post-source-ops`, and
   `:post-db-fn`, publishing it and keeping interactive session vars intact.
   `:watermark`, as in `open`, is of the files now read; without it the db is stored
   without one."
  ([session] (reload! session {}))
  ([{:keys [state host root base-plugins extra-fns eval-cache] :as session} opts]
   (let [tol? (if (contains? opts :tolerant?) (boolean (:tolerant? opts)) (boolean (:tolerant? @state)))
         staging (atom {:db (db/empty-db) :handlers {} :hook-fns {} :declaration-errors [] :tolerant? tol?})]
     (populate-state! staging host root extra-fns
                      (assoc opts :base-plugins base-plugins :tolerant? tol? :live-state state :eval-cache eval-cache))
     (let [watermark (if (fn? (:watermark opts)) ((:watermark opts)) (:watermark opts))
           {:keys [db]}
           (swap! state (fn [s]
                          (-> s
                              (dissoc :file-db :session-steps :watermark)
                              (cond-> watermark (assoc :watermark watermark))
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

(defn- standing-query
  "Datalog over `stands`, the part that stands of the db of `state`, through a query view of
   its own that the session keeps and closes: what changes between two selections is what is
   written in it."
  [state stands query inputs]
  (let [{view :standing-view} (swap! state #(if (:standing-view %) % (assoc % :standing-view (graph-query/open))))]
    ;; the view is told its db and asked at once: another thread may ask with another `as-of`
    (locking view
      (graph-query/refresh! view stands)
      (apply graph-query/q view query inputs))))

(defn standing-fn
  "What stands of a db of `session`, for what answers views outside its `sci` context:
   `(fn [db as-of])` answering `{:query-fn (Datalog over only what stands) :left-out (fn [keep?]
   …)}`, with the same selection `q` and `about` answer with `:standing true`. When
   everything stands the Datalog is the one of `query-fn`, with no second view."
  [{:keys [state extra-fns]}]
  (fn [db as-of]
    (let [{stands :db answer :answer} (standing state extra-fns db as-of)]
      {:query-fn (if (= (count (:propositions stands)) (count (:propositions db)))
                   (state-query state)
                   (fn [query & inputs] (standing-query state stands query inputs)))
       :left-out (fn [keep?] (told-out (:propositions db) answer keep?))})))

(defn close!
  "Closes the query views and releases the store of `session`; a query after this
   raises."
  [{:keys [state]}]
  (let [view (or (:view @state) (graph-query/open))]
    (graph-query/close! view)
    (some-> (:standing-view @state) graph-query/close!)
    (swap! state assoc :view view))
  (let [[{:keys [store]} _] (swap-vals! state dissoc :store :open?)]
    (some-> store graph-store/release-store!))
  nil)

(defn open?
  "True while `session` is open (`close!` ends it)."
  [{:keys [state]}]
  (boolean (:open? @state)))

(defn sci-context
  "The `sci` context `session` evaluates in, for what reads or parses forms in it."
  [{:keys [ctx]}]
  ctx)

(defn remembered
  "What `session` keeps from its last load or sync: `:projection-report`,
   `:projection-ids`, `:projection-linked`, `:projection-roundtrips`, `:reading-rows`
   (the documents its readers could not read), `:reader-patterns` (the files they read),
   `:reading-files` (per reading `{:pattern :at :context :matched [path…]}`, the files its
   pattern reached), `:watermark`, `:stat-sig` (the stat signature
   `{:stats … :ignored …}` of the disk taken when the files were last read) and `:last-sync`
   (the work counts of the last incremental one), each only when there is one."
  [{:keys [state]}]
  (select-keys @state [:projection-report :projection-ids :projection-linked
                       :projection-roundtrips :reading-rows :reader-patterns :reading-files
                       :watermark :problems-file :last-sync :stat-sig]))

(defn remember!
  "Keeps in `session` what an incremental sync learnt: `learnt`, entries of
   `remembered`, and `work`, its counts, as `:last-sync`."
  [{:keys [state]} learnt work]
  (swap! state merge learnt {:last-sync work})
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
   `:types/*`, `:plugins/*`, `:ref/*`, `:view/*`, `:notation/*`, `:export/*`, `:support/*`, `:action/*`, `:graph/*`, `:semantic/*`, `:edit/*` or `:publication/*` ex-info if present in cause chain, otherwise
   raises `:session/eval` or `:session/syntax`."
  [e]
  (let [domain (loop [x e]
                 (cond
                   (nil? x) nil
                   (some-> (ex-data x) :type namespace
                           (#{"db" "repl" "session" "datalog" "database"
                              "eval" "path" "file" "author" "authoring" "declare"
                              "cli" "types" "plugins" "ref" "view" "projection" "notation" "export" "support"
                              "action" "graph" "semantic" "edit" "persist" "publication"})) x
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
  "Evaluates the Clojure S-expressions `code-or-form` (string or form) in the `sci` context of
   `session` (`declare/interactive`), where what declares is said in its db. Returns
   `{:value v :db db}`."
  [{:keys [state ctx eval-ns]} code-or-form]
  (try
    (let [res (sci/eval-string+ ctx (if (string? code-or-form) code-or-form (pr-str code-or-form)) {:ns eval-ns})]
      {:value (:val res) :db (:db @state)})
    (catch Throwable e
      (unwrap-error e))))

(defn- unwrap-domain
  "Returns the domain `ex-info` wrapped inside `e` without throwing."
  [e]
  (try
    (unwrap-error e)
    (catch Throwable u u)))

(defn- read-sources
  "What `sources` declare (`kimun.declaration.interface/read-sources`). Their handlers and hooks query
   the session of `live`, and what they declare when they run is said in it."
  [live host extra-fns eval-cache sources tolerant?]
  (declare/read-sources host sources
                        {:tolerant? tolerant?
                         :eval-cache (or eval-cache declare/eval-cache*)
                         :query-fns (query-fns live host extra-fns true false)
                         :after-load #(say! live host %)}))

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

(defn box-store
  "The store of the database the session held in the atom `session-box` keeps
   (`kimun.graph-store.interface`), nil when it runs in memory."
  [session-box]
  (some-> @session-box :state deref :store))
