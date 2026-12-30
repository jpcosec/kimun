(ns kimun.project-writer.declaration
  "Appending one declaration to a file of `kimun/`: it is validated against the rest of
   the project before `guarded-save!` writes it, and the open session gains it."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.tools.reader :as tools-reader]
            [clojure.tools.reader.reader-types :as reader-types]
            [kimun.action.interface.hooks :as hooks]
            [kimun.kernel.interface.err :as err]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.declaration.interface :as declare]
            [kimun.graph.interface.db :as db]
            [kimun.graph.interface.hierarchy :as hierarchy]
            [kimun.name-resolution.interface.gate :as gate]
            [kimun.pkg.interface.resolver :as pkg-resolver]
            [kimun.host.interface :as host]
            [kimun.project-writer.guarded :as guarded]
            [kimun.versioned-write.interface.write :as write-seen]
            [kimun.session.interface.session :as session]
            [kimun.git.interface :as git]
            [kimun.project-files.interface.project-files :as sdk-files]
            [kimun.support.interface.support :as support]
            [kimun.typed-document.interface :as typed-document]))

(defn default-decl-context
  "Infers a declaration `(ns ...)` name from relative path under `kimun/`."
  [rel-path]
  (let [stem (-> rel-path
                 (str/replace #"^kimun/" "kimun.")
                 (str/replace #"\.clj$" "")
                 (str/replace "/" ".")
                 (str/replace "_" "-"))]
    (if (str/blank? stem) "kimun.declared" stem)))

(defn- authored
  "`form-str` preceded by the metadata `^{:by by :at <now-iso>}` (plus the
   `:reason`/`:replaces` of `note` when given) when `by` is given (it must be a
   non-blank string, else `:cli/usage`); `form-str` itself otherwise."
  ([form-str by] (authored form-str by nil))
  ([form-str by note]
   (cond
     (nil? by) form-str
     (and (string? by) (not (str/blank? by))) (declare/authored form-str by (git/now-iso) note)
     :else (err/raise :cli/usage (str ":by must be a non-blank string (the author), got " (pr-str by)) {:by by}))))

(defn- ns-form-span
  "`[form end]` of the first form of the declaration `text` (of `rel`, for
   messages), which must be `(ns name ...)`: the form read and the offset just
   after its closing paren; else `:declare/ns-clauses`."
  [rel text]
  (let [rdr (reader-types/indexing-push-back-reader text)
        form (err/rescue-any (fn [_] nil) (tools-reader/read {:eof nil :read-cond :allow} rdr))
        line (reader-types/get-line-number rdr)
        col (reader-types/get-column-number rdr)]
    (when-not (and (seq? form) (= 'ns (first form)) (symbol? (second form)))
      (err/raise :declare/ns-clauses (str rel ": the first form must be (ns context.name)") {:file rel :line 1}))
    [form (+ (reduce + (map #(inc (count %)) (take (dec line) (str/split text #"\n" -1)))) (dec col))]))

(defn file-context
  "The context (`ns` name) of the declaration file `rel` whose text is `text`,
   or the one `default-decl-context` gives it when it does not exist yet (nil)."
  [rel text]
  (if (some? text)
    (str (second (first (ns-form-span rel text))))
    (default-decl-context rel)))

(defn- with-require
  "The declaration `text` of `rel` with `(:require [ctx])` added at the end of its
   `ns` form, unless that context is the file's own or is already required."
  [text rel ctx]
  (let [[form end] (ns-form-span rel text)
        own (str (second form))
        required (into #{} (for [c (drop 2 form)
                                 :when (and (seq? c) (= :require (first c)))
                                 spec (rest c)]
                             (str (if (vector? spec) (first spec) spec))))]
    (if (or (= own (str ctx)) (contains? required (str ctx)))
      text
      (str (subs text 0 (dec end)) " (:require [" ctx "])" (subs text (dec end))))))

(def ^:private decl-graph-cache*
  "Per-root cache of declaration dependency graphs `{root {:stats :graph}}`
   so `declare-add!` validates locally without re-reading sibling `.clj` files."
  (atom {}))

(defn- kimun-decl-stats
  "Returns `{:stats {rel [mtime-ms size]} :paths {rel abs-path}}` for all
   `*.clj` under `<root>/kimun/` plus pinned `kimun.lock.edn` `.clj` entries."
  [root]
  (let [local-entries (for [rel (sdk-files/kimun-files root)
                            :let [p (fs/path root rel)]]
                        [rel p [(fs/file-time->millis (fs/last-modified-time p)) (fs/size p)]])
        locked-entries (for [{:keys [abs rel]} (pkg-resolver/locked-clj-entries root)
                             :when (fs/regular-file? abs)]
                         [rel abs [(fs/file-time->millis (fs/last-modified-time abs)) (fs/size abs)]])
        all (concat local-entries locked-entries)]
    {:stats (into {} (map (fn [[rel _ st]] [rel st])) all)
     :paths (into {} (map (fn [[rel p _]] [rel p])) all)}))

(defn- sdk-decl-graph!
  "Returns an up-to-date declaration graph for `root` from `decl-graph-cache*`."
  [root]
  (let [rkey (str root)
        {:keys [stats paths]} (kimun-decl-stats root)
        cur-stats stats
        cached (get @decl-graph-cache* rkey)]
    (if (and cached (= cur-stats (:stats cached)))
      {:graph (:graph cached) :stats cur-stats}
      (let [old-g (:graph cached)
            old-stats (:stats cached)
            changed (when old-g
                      (vec (for [[rel st] cur-stats :when (not= st (get old-stats rel))] rel)))
            deleted (when old-g
                      (vec (remove #(contains? cur-stats %) (keys old-stats))))
            build-all (fn []
                        (let [srcs (mapv (fn [f] {:file f :text (slurp (str (get paths f)))}) (keys cur-stats))]
                          (declare/build-decl-graph host/host srcs {:eval-cache declare/eval-cache*})))
            g (if (and old-g (empty? deleted) (<= (count changed) 2))
                (try
                  (reduce (fn [ga rel]
                            (:graph (declare/validate-file-in-graph
                                     host/host ga rel (slurp (str (get paths rel)))
                                     {:eval-cache declare/eval-cache*})))
                          old-g
                          (sort changed))
                  (catch Throwable _
                    (build-all)))
                (build-all))]
        (swap! decl-graph-cache*
               (fn [m]
                 (let [m' (if (>= (count m) 32) (dissoc m (first (keys m))) m)]
                   (assoc m' rkey {:stats cur-stats :graph g}))))
        {:graph g :stats cur-stats}))))

(defn- assertion-ops
  "The ops that assert the propositions of the file result `result`, in the order written."
  [result]
  (filterv (comp #{:assert :bind-type} :op) (declare/ops result)))

(defn- says-links?
  "True when any of the new propositions `ps` can change which documents a projection of `db`
   ingests: it says the class of documents (`isa` with a `(files …)` or `(at …)` subject, the
   shapes of `typed-document/linked-files`) or states subClassOf. Only a full reload ingests them.
   Any other relation may have an anchored subject: it links nothing."
  [db ps]
  (let [named? (fn [r n] (or (= n r) (str/ends-with? r (str "/" n))))]
    (boolean (and (seq (db/projections db))
                  (some (fn [{:keys [a r]}]
                          (or (named? (str r) "subClassOf")
                              (and (named? (str r) "isa")
                                   (map? a)
                                   (or (contains? a :files) (contains? a :anchor)))))
                        ps)))))

(defn- new-file-leaf-inc?
  "Whether a brand-new declaration file `rel` (its result `after`, the `updated-graph` and the
   write's new assertion `prop-ops`) can go into the session of `db` as a plain append: its
   context is not a vocabulary, it requires no vocabulary the session lacks, no projection of
   `db` links it, and the write carries no :replaces. No reader can read it: `kimun/` files are
   never read (kimun.source-reading.core/candidate-paths), whatever a pattern says."
  [db updated-graph rel after prop-ops]
  (and (not (gate/vocab-context? (symbol (:context after))))
       (not-any? (fn [req]
                   (and (gate/vocab-context? req)
                        (not (contains? (db/contexts db) (str req)))))
                 (get-in updated-graph [:req-adj (symbol (:context after))]))
       (not-any? (fn [proj] (seq (typed-document/linked-files db [rel] proj)))
                 (db/projections db))
       (not-any? :replaces prop-ops)))

(defn- dotted-types-of-ops
  "The type names the new ops `ops` make dotted: the B side of their `isa`/`rdf/type`
   assertions and the `:type` of their `:bind-type` ops."
  [ops]
  (into #{}
        (keep (fn [op]
                (cond
                  (= :bind-type (:op op)) (:type op)
                  (and (= :assert (:op op))
                       (contains? #{"isa" "rdf/type" "vocab.rdf/type"} (str (:r op))))
                  (let [b (:b op)]
                    (when (and (map? b) (contains? b :term) (not (:iri b)))
                      (:term b))))))
        ops))

(defn add-declaration!
  "Validates and atomically appends Clojure form string/data to `to-file` under
   `<root>/kimun/*.clj`, reloading `session` afterward unless the append is a
   leaf increment (an existing or a brand-new plain file nothing else of the
   project reacts to), in which case the session gains what the file says
   directly. A missing `to-file` is created with an `(ns ...)` named after
   its path (or `:context`). With
   `:expected-hash` and `to-file` changed on disk since (docs/v2/principios.md,
   \"Editar\"), adding is still only appending: the file is read again and the
   form appended to what it holds now, keeping the other changes, and the
   answer says `:merged true`; if the current file no longer reads, that
   `declare/*` error propagates and nothing is written. With `:by` the form is written after the metadata
   `^{:by by :at <now>}` (principle 6: what an entry writes says who wrote it),
   plus `:reason` and `:replaces` when given (principle 7, `reanchor!`);
   without it, as given; a `:probability` (a model's) is written in that metadata
   too. With `:require-context` (a context name) the `ns` form of `to-file` is
   made to require it when it does not (`with-require`), so a relation of another
   context can be used there. The answer's `:content-hash` is the hash of `to-file`
   after the call (nil if it still does not exist), so a second write can chain
   on it. A form that only repeats what the file declares writes nothing (`:added false`),
   unless its `:replaces` changes what stands (going back to an earlier value): then it
   is written and counts among `:propositions`. `form` may also be a vector of `{:form :reason :replaces :probability}`: those forms
   are appended in that one write (one activity), and `:require-context` may then be a collection."
  [root session reload-fn to-file form {:keys [context expected-hash by actor reason group replaces probability require-context op ns-docstring] :as opts}]
  (let [{:keys [abs rel]} (authoring/safe-project-path root to-file {:must-exist? false})
        stale? (boolean (and (some? expected-hash)
                             (not= (str expected-hash) (write-seen/file-hash abs))))
        _ (when-not (and (str/ends-with? rel ".clj") (str/starts-with? rel "kimun/"))
            (err/raise :declare/bad-target
                       "declaration target must be a *.clj file under kimun/"
                       {:to rel}))
        by (or by actor)
        ;; several forms in one write (`assert-all!`): a vector of `{:form :reason :replaces :probability}`
        entries (if (and (vector? form) (seq form) (every? map? form))
                  form
                  [{:form form :reason reason :replaces replaces :probability probability}])
        form-str (str/join "\n"
                           (for [e entries]
                             (let [f (:form e)
                                   bare (str/trim (if (string? f) f (pr-str f)))
                                   _ (when (str/blank? bare)
                                       (err/raise :cli/usage "declaration form must not be blank" {:to rel}))
                                   one (authored bare by (not-empty (into {} (filter (comp some? val)) (select-keys e [:reason :replaces :probability]))))
                                   n (declare/count-forms one "FORM")]
                               (when-not (= 1 n)
                                 (err/raise :cli/usage (str "declaration expects 1 form, got " n) {:forms n}))
                               one)))
        exists? (fs/regular-file? abs)
        ctx-name (or (when (and (string? context) (not (str/blank? context))) context)
                     (when-not exists? (default-decl-context rel)))
        {:keys [graph stats]} (sdk-decl-graph! root)
        current (cond-> (if exists? (authoring/read-text abs rel)
                            (if (and (string? ns-docstring) (not (str/blank? ns-docstring)))
                              (str "(ns " ctx-name " " (pr-str ns-docstring) ")\n")
                              (str "(ns " ctx-name ")\n")))
                  require-context (as-> text (reduce #(with-require %1 rel %2) text
                                                      (if (coll? require-context) require-context [require-context]))))
        appended (str current (if (or (str/blank? current) (str/ends-with? current "\n")) "" "\n") form-str "\n")
        graph-res (declare/validate-file-in-graph host/host graph rel appended {:eval-cache declare/eval-cache*})
        before (:before graph-res)
        after (:after graph-res)
        updated-graph (:graph graph-res)
        prev-ids (into #{} (map :id) (:propositions before))
        prev-rels (set (keys (:relations before)))
        again (support/restated #(:propositions (:db (session/snapshot session))) before after)
        new-props (vec (filter #(or (not (contains? prev-ids (:id %))) (contains? again (:id %)))
                               (:propositions after)))
        new-rels (vec (sort (remove prev-rels (keys (:relations after)))))
        added? (boolean (or (seq new-props) (seq new-rels)))
        ;; appending only adds at the end: what the file says beyond what it said
        prop-ops (subvec (assertion-ops after) (count (assertion-ops before)))
        leaf-inc? (boolean
                   (and added?
                        session
                        (= #{rel} (:affected-files graph-res))
                        (let [db (:db (session/snapshot session))]
                          (and (empty? (hooks/select db :before-write))
                               ;; the dotted hierarchy is the one calculation that is brought up to date
                               ;; right here (below); any other calculated fact asks for the full reload
                               (every? #(= hierarchy/calculated-by (:by %))
                                       (filter #(= :calculated (:how %)) (:propositions db)))
                               ;; what is said may not link documents or move classes: a projection
                               ;; would ingest them, and only a full reload does that
                               (not (says-links? db new-props))
                               ;; a brand-new file only goes into the session as an append when it is
                               ;; plain and nothing else of the project reacts to it
                               (or exists? (new-file-leaf-inc? db updated-graph rel after prop-ops))))
                        (empty? (:readings after))
                        (empty? (:projections after))
                        (empty? (:hooks after))
                        (empty? (:commands after))
                        (empty? (:plugins after))
                        (empty? (:views after))
                        (empty? (:types after))
                        (empty? (:generated after))
                        (nil? (:store-namespace after))
                        (empty? (:store-links after))
                        (empty? (get-in updated-graph [:rev-adj (symbol (:context after))]))))]
    (let [saved-activity (atom nil)]
      (when added?
        (reset! saved-activity
                (if leaf-inc?
        (let [ctx-str (:context after)
              rel-ops (mapv (fn [r-name]
                              (let [spec (get-in after [:relations r-name])]
                                {:op :def-relation
                                 :relation r-name
                                 :doc (:doc spec)
                                 :kind (or (:kind spec) :property)
                                 :context ctx-str
                                 :at {:file rel :line 1}
                                 :how (:how spec)
                                 :by (:by spec)}))
                            new-rels)]
          (let [saved (guarded/guarded-save! session nil root rel {:content appended :declarations-checked true}
                                     {:op (or op :declare-add!) :actor by :reason reason :group group})]
            (session/transact! session (into rel-ops prop-ops))
            ;; the dotted hierarchy is brought up to date only for the types the appended
            ;; forms make dotted: a full reload calculates it over the declared sources,
            ;; and the types a projection ingests later are not materialized by one either
            (let [new-types (dotted-types-of-ops prop-ops)
                  h-ops (filter #(contains? new-types (str (:term (:a %))))
                                (hierarchy/calculated-ops (:db (session/snapshot session))))]
              (when (seq h-ops)
                (session/transact! session (vec h-ops))))
            saved))
        (guarded/guarded-save! session reload-fn root rel {:content appended :declarations-checked true}
                       {:op (or op :declare-add!) :actor by :reason reason :group group})))
      (let [new-st [(fs/file-time->millis (fs/last-modified-time abs)) (fs/size abs)]]
        (when (and leaf-inc? added? (:synced-files-atom opts))
          ;; the open session already has this file applied (the transact! above):
          ;; record it with its content so sync-after-command! does not reopen the project
          (swap! (:synced-files-atom opts) assoc rel new-st))
        (swap! decl-graph-cache* assoc (str root)
               {:stats (assoc stats rel new-st)
                :graph updated-graph})))
    {:root (str root)
     :file rel
     :added added?
     :activity (:activity @saved-activity)
     :merged stale?
     :form form-str
     :propositions new-props
     :relations new-rels
     :content-hash (write-seen/file-hash abs)
     :summary (db/summary (:db (session/snapshot session)))})))

(defn context-file
  "The `kimun/*.clj` file whose ns is `ctx`, else the path that ns names."
  [root read-now ctx]
  (or (first (filter #(= ctx (file-context % (read-now %))) (sdk-files/kimun-files root)))
      (str (str/replace (str/replace ctx "." "/") "-" "_") ".clj")))

(defn target-context
  "The context of declaration target `to`, a `*.clj` file under `kimun/`."
  [root read-now to]
  (let [{:keys [rel]} (authoring/safe-project-path root to {:must-exist? false})]
    (when-not (and (str/ends-with? rel ".clj") (str/starts-with? rel "kimun/"))
      (err/raise :declare/bad-target "declaration target must be a *.clj file under kimun/" {:to rel}))
    (file-context rel (read-now rel))))

;; Declares (r a b) of `p` in `to` as add-declaration! does, keeping what
;; lived only in the session (hooks' propositions, closing facts) across
;; the reload, and requiring the relation's context when it is another.
(defn declare-keeping!
  "Declares (r a b) of `p` in `to` as `add-declaration!` does, keeping what lived\n   only in the session."
  [root session-box reload-fn to p note extra-ops]
  (let [db (session/box-db session-box)
        tctx (target-context root (sdk-files/project-reader root) to)
        rctx (get-in (db/relations db) [(:r p) :context])
        kept (vec (for [q (:propositions db) :when (nil? (:at q))]
                    (-> q (dissoc :id :also-at) (assoc :op :assert))))
        res (add-declaration! root @session-box reload-fn to
                              (hooks/proposal-form (assoc p :context tctx))
                              (cond-> note
                                (and rctx (not= rctx tctx)) (assoc :require-context rctx)))]
    (session/transact! @session-box (into kept extra-ops))
    res))
