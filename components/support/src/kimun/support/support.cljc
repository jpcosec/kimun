(ns kimun.support.support
  "Sostén, the minimum (docs/v2/principios.md, principle 7; SLDB_1
   sldb/docs/spec/mecanismos/cambio-y-certeza.md): how firmly each node stands on
   its anchors and where the consequence of a change goes. Everything is
   calculated from the propositions and the states of their anchors on every
   call; nothing is stored.

   SUPPORTS. The supports of a node X are the anchors (`at:` references) joined to
   X by a proposition, in either direction. The state of a support collapses the
   status of a row of `kimun.anchoring.declared/states` (`anchor-status`):
   `:resolved` (it stays the same), `:changed` (it changed) or `:missing` (it is
   not found). Detecting compares with the stored fingerprint, which in kimun is
   git's (principle 3): `compared-rows` joins the resolution now with the
   comparison against a commit (the caller's `:since`), so an anchor not found
   now is `:missing` whatever its file did, and one found now is the same or
   changed against that commit. A re-anchored support (its proposition
   `:replaces` another) that is found now but differs from the commit is
   `:pending`: it only waits to be marked as seen (`stores seen`, or a commit).

   CERTAINTY of a node with supports: `:firm` when every support is `:resolved`,
   `:moved` when at least one is and at least one is not, `:loose` when none is. A
   node without supports has no certainty to measure and is absent.

   CONSEQUENCES. From every node that is not `:firm`, a breadth-first walk without
   repeats over the propositions that are not anchor relations (a proposition with
   an `at:` endpoint), outgoing and incoming: the nodes with a path from there.

   REVIEW. Re-anchoring a node is declaring a new proposition that joins it to a
   new anchor with the relation its old anchor relation had, signed with why and
   with the `:id` of the proposition it stands in for (`reanchor-form`): the old
   one stays written (inside nothing is deleted), with that fact on top — a
   proposition some other one `:replaces` no longer supports anything
   (`standing`)."
  (:require [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.kernel.interface.ref :as ref]))

(defn anchor-status
  "Collapses a `kimun.anchoring.declared/states` status into `:resolved`,
   `:changed` (`:mutated`, `:ambiguous`, `:unknown`) or `:missing` (every other
   one: not found, file missing, unresolved, unsupported)."
  [status]
  (case status
    (:resolved :anchored) :resolved
    (:mutated :ambiguous :unknown) :changed
    :missing))

(defn compared-rows
  "The anchor rows Sostén measures: `now-rows` (`declared-anchors/states` without
   comparison) with, when `cmp-rows` (the same propositions compared against a
   commit) is given, the `:status` (and `:before`, `:reason`) of the comparison for
   every row that resolves now; a row that does not resolve now keeps its
   `:unresolved`/`:file-missing`. A row of a proposition that `:replaces` another,
   resolved now and `:mutated` or `:unknown` against the commit, gets `:pending
   true`. Without `cmp-rows`, `now-rows` as they are."
  [propositions now-rows cmp-rows]
  (if-not cmp-rows
    (vec now-rows)
    (let [again (into #{} (keep #(when (:replaces %) (:id %))) propositions)]
      (mapv (fn [n c]
              (if (= :resolved (:status n))
                (cond-> (merge (dissoc n :status) (select-keys c [:status :before :reason]))
                  (and (contains? again (:proposition n)) (#{:mutated :unknown} (:status c))) (assoc :pending true))
                n))
            now-rows cmp-rows))))

(defn replaced-ids
  "The set of proposition ids that some proposition of `propositions` `:replaces`
   more recently than the latest assertion of that proposition (supporting
   append-only undo/redo over content-addressed proposition IDs)."
  [propositions]
  (let [props (vec propositions)
        has-rev? (some #(or (some? (:rev %))
                            (some :rev (:also-at %)))
                       props)]
    (if-not has-rev?
      (into #{} (keep :replaces) props)
      (let [assert-rev (reduce-kv (fn [m idx p]
                                    (let [r0 (max (long idx) (long (or (:rev p) idx)))
                                          rmax (reduce (fn [acc e]
                                                         (max acc (long (or (:rev e) -1))))
                                                       r0
                                                       (:also-at p))]
                                      (update m (:id p) (fnil max -1) rmax)))
                                  {}
                                  props)
            replace-rev (reduce-kv (fn [m idx p]
                                     (let [m1 (if-let [rep (:replaces p)]
                                                (update m rep (fnil max -1) (long (or (:rev p) idx)))
                                                m)]
                                       (reduce (fn [acc e]
                                                 (if-let [rep (:replaces e)]
                                                   (update acc rep (fnil max -1) (long (or (:rev e) idx)))
                                                   acc))
                                               m1
                                               (:also-at p))))
                                   {}
                                   props)]
        (into #{}
              (keep (fn [[tid rrev]]
                      (when (>= rrev (get assert-rev tid -1))
                        tid)))
              replace-rev)))))

(defn restated
  "The ids of the propositions the declaration result `before` already had that
   `after` says again with a `:replaces` that changes what stands: going back to an
   earlier value, which a write must not drop as a repetition. `standing-props` answers
   the propositions that stand now; it is called only when something is said again with
   a `:replaces`."
  [standing-props before after]
  (let [times (into {} (map (juxt :id #(count (:also-at %)))) (:propositions before))
        gone (delay (replaced-ids (standing-props)))]
    (into #{}
          (keep (fn [{:keys [id also-at]}]
                  (when-let [n (times id)]
                    (when (some (fn [{target :replaces}]
                                  (and target (or (contains? @gone id) (not (contains? @gone target)))))
                                (drop n also-at))
                      id))))
          (:propositions after))))

(defn latest-replaces
  "Latest proposition id that `p` `:replaces`, checking the highest-`:rev`
   `:also-at` entry before top-level `:replaces` (so content-addressed redo in
   the same context preserves the most recent `:replaces` target)."
  [p]
  (let [entries (filter :replaces (:also-at p))
        best (when (seq entries)
               (apply max-key #(long (or (:rev %) -1)) entries))]
    (if (and best (>= (long (or (:rev best) -1)) (long (or (:rev p) -1))))
      (:replaces best)
      (:replaces p))))

(defn standing
  "The anchor `rows` whose proposition no proposition of `propositions` replaces:
   the ones that still support something."
  [propositions rows]
  (let [gone (replaced-ids propositions)]
    (filterv #(not (contains? gone (:proposition %))) rows)))

(defn supports
  "`{node-ref [{:ref anchor-ref :status s} …]}` of the anchor `rows`
   (`kimun.anchoring.declared/states`, or `compared-rows`): for every endpoint
   with a reference joined to an anchor, the distinct anchors that support it,
   sorted by reference, each with its `anchor-status` and `:pending true` when its
   row is pending."
  [rows]
  (->> rows
       (filter :other-ref)
       (group-by :other-ref)
       (into (sorted-map)
             (map (fn [[node rs]]
                    [node (->> rs
                               (reduce (fn [m r] (if (contains? m (:ref r))
                                                   m
                                                   (assoc m (:ref r) (cond-> {:ref (:ref r) :status (anchor-status (:status r))}
                                                                       (:pending r) (assoc :pending true)))))
                                       {})
                               vals
                               (sort-by :ref)
                               vec)])))))

(defn state
  "The certainty of a node whose supports have the states `statuses` (not empty):
   `:firm`, `:moved` or `:loose`."
  [statuses]
  (let [same (count (filter #{:resolved} statuses))]
    (cond (= same (count statuses)) :firm
          (pos? same) :moved
          :else :loose)))

(defn certainty
  "`{node-ref state}` of every node with at least one support, from the anchor
   `rows`; with `node`, `{:ref :state :supports [{:ref :status :pending?}]}` of that
   one node, plus `:pending true` when it is not firm only because of pending
   supports (every support not `:resolved` is pending), or nil when it has no
   supports."
  ([rows]
   (into (sorted-map) (map (fn [[n ss]] [n (state (map :status ss))])) (supports rows)))
  ([rows node]
   (let [n (ref/render (ref/parse (str node)))]
     (when-let [ss (get (supports rows) n)]
       (let [st (state (map :status ss))
             off (remove #(= :resolved (:status %)) ss)]
         (cond-> {:ref n :state st :supports ss}
           (and (not= :firm st) (every? :pending off)) (assoc :pending true)))))))

;; SINCE WHEN. The database of a project keeps what it said at each publication, and
;; `history` below is `{proposition-id {:statement :said-now :said-since …}}` as
;; `kimun.graph-store.interface/statement-history` answers it. A support is said since
;; the publication that began the last run of publications saying the proposition that
;; joins it to its node. Nothing here says whether a statement is so: one that is not
;; said has no source saying it now.

(defn- since
  "The publication since which `history` says proposition `id` without interruption,
   nil when its last publication does not say it."
  [history id]
  (let [h (get history id)]
    (when (:said-now h) (:said-since h))))

(defn dated-supports
  "The support `rows` (each with the `:proposition` that joins it to its node) with
   `:since`, the publication since which `history` says that proposition, where it does."
  [rows history]
  (mapv #(if-let [p (since history (:proposition %))] (assoc % :since p) %) rows))

(defn dated-certainty
  "The answer `c` of `certainty` for the statement `id` with what `history` says: its
   `:statement` and `:said-since`, and `:since` in each support, `by-ref` being
   `{anchor-ref proposition-id}` of the propositions that join them to it."
  [c id by-ref history]
  (let [own (get history id)]
    (cond-> (update c :supports
                    (fn [ss] (mapv #(if-let [p (since history (get by-ref (:ref %)))] (assoc % :since p) %) ss)))
      own (assoc :statement (:statement own) :said-since (:said-since own)))))

(defn unsaid
  "What `certainty` answers for the statement `id` (reference `node-ref`) the project
   does not say now, from `history` (nil: no database to ask): `{:ref :state :not-said
   :statement :said-since :last-said :stopped-at :history}` when a publication said it,
   `:stopped-at` the first one that no longer did (`:unpublished` when the last
   publication still says it: the files changed after it); `{:ref :state :never-said}`
   when none did; `{:ref :state :not-said :history :unavailable}` without database."
  [node-ref id history]
  (cond
    (nil? history) {:ref node-ref :state :not-said :history :unavailable}
    (get history id) (let [h (get history id)]
                       (cond-> (merge (array-map :ref node-ref :state :not-said) (dissoc h :id :said-now :history))
                         (:said-now h) (assoc :last-said (:publication (peek (:history h))) :stopped-at :unpublished)
                         true (assoc :history (:history h))))
    :else {:ref node-ref :state :never-said}))

;; IF A SOURCE WENT SILENT. A count over the supports kimun already knows: the ones a
;; source gives are taken away and the certainty of each node it backs is measured again
;; over the ones left. Nothing is read, written or judged: no rule runs, and nothing here
;; says whether a statement is so.

(defn without
  "What would be left to each node a source backs if that source stopped saying it. `rows`
   are support rows, each with the node it backs under `:of` and its `:status`; `silent?`
   says which ones the source gives. One answer per node with a support of the source,
   sorted by `:of`: `{:of :answer :state-now :state-without :silenced [row] :remaining
   [row]}`. `:answer` is `:still-backed` when a support of another source is left and
   `:without-backing` when none is; `:state-now` and `:state-without` are `state` over all
   its supports and over the ones left (absent when none is left)."
  [rows silent?]
  (vec (for [[node rs] (sort-by key (group-by :of (filter :of rows)))
             :let [gone (filterv silent? rs)
                   left (filterv (complement silent?) rs)]
             :when (seq gone)]
         (cond-> (array-map :of node
                            :answer (if (seq left) :still-backed :without-backing)
                            :state-now (state (map :status rs)))
           (seq left) (assoc :state-without (state (map :status left)))
           true (assoc :silenced gone :remaining left)))))

(defn anchor-relation?
  "True when proposition `p` has an `at:` endpoint."
  [p]
  (boolean (some #(and (map? %) (contains? % :anchor)) [(:a p) (:b p)])))

(defn- adjacency
  "`{node-id #{node-id}}` over the propositions that are not anchor relations, both
   directions."
  [propositions]
  (reduce (fn [m p]
            (let [a (ref/node-id (:a p))
                  b (ref/node-id (:b p))]
              (-> m (update a (fnil conj #{}) b) (update b (fnil conj #{}) a))))
          {}
          (remove anchor-relation? propositions)))

(defn- reach
  "The sorted node ids with a path from `start` in `adj` (breadth first, without
   repeats), `start` excluded."
  [adj start]
  (loop [frontier [start] seen #{start}]
    (if (empty? frontier)
      (vec (sort (disj seen start)))
      (let [fresh (vec (distinct (remove seen (mapcat #(get adj %) frontier))))]
        (recur fresh (into seen fresh))))))

(defn consequences
  "Where the change goes: `[{:from ref :state s :reaches [ref …]} …]` from every
   node of `certainty` that is not `:firm`, sorted by `:from`, over `propositions`
   (anchor relations left out); with `node`, only from that one (empty when it is
   firm or has no supports)."
  ([propositions rows]
   (let [adj (adjacency propositions)]
     (vec (for [[n s] (certainty rows) :when (not= :firm s)]
            {:from n :state s :reaches (reach adj n)}))))
  ([propositions rows node]
   (let [n (ref/render (ref/parse (str node)))]
     (filterv #(= n (:from %)) (consequences propositions rows)))))

(defn zone
  "The certainty of a zone, a count over the node ids `ids` (the nodes a query
   answered) with `cert` (`certainty`): `{:firm n :moved n :loose n :none n}`,
   `:none` for the nodes without supports."
  [cert ids]
  (merge {:firm 0 :moved 0 :loose 0 :none 0}
         (frequencies (map #(get cert % :none) ids))))

(defn- endpoint-form
  "The Clojure argument form text of the reference map `m`, or
   `support/unsupported-node`."
  [m]
  (case (:kind m)
    :term (:name m)
    :anchor (str "(at " (pr-str (:path m)) (apply str (map #(str " " (pr-str %)) (:locator m))) ")")
    :files (str "(files " (pr-str (:pattern m)) ")")
    (err/raise :support/unsupported-node
               (str "a node of kind " (name (:kind m)) " cannot be written in a declaration: " (ref/render m))
               {:ref (ref/render m)})))

(defn- relation-name
  "The name of relation `r` after its namespace."
  [r]
  (let [i (str/last-index-of r "/")]
    (if i (subs r (inc i)) r)))

(defn old-anchor-relation
  "The first proposition, by `:id`, of `propositions` that joins the node `node-ref`
   to an anchor (to the anchor `old-ref` when given) and that no proposition
   replaces, or nil."
  [propositions node-ref old-ref]
  (let [gone (replaced-ids propositions)
        joins? (fn [x y] (and (= node-ref (ref/node-id x)) (map? y) (contains? y :anchor)
                              (or (nil? old-ref) (= old-ref (ref/node-id y)))))]
    (->> propositions
         (remove #(contains? gone (:id %)))
         (filter (fn [p] (or (joins? (:a p) (:b p)) (joins? (:b p) (:a p)))))
         (sort-by :id)
         first)))

(defn reanchor-form
  "What re-anchoring writes: `{:to file :form text :replaces id :relation r :node ref
   :at ref}` for `{:node ref :at \"at:…\" :reason s :to file? :old \"at:…\"?}` over
   `propositions`. The form joins the node to the new anchor with the relation of
   its old anchor relation (`old-anchor-relation`, the one to `:old` when given),
   on the same side; the caller signs it with `:reason` and `:replaces` (the `:id`
   of the old one). `:to` defaults to the file that declares the old proposition.
   Raises `support/no-reason` (a missing or blank reason), `support/bad-node`,
   `support/bad-anchor` (`:at` or `:old` is not an `at:` reference),
   `support/no-anchor` (no standing proposition joins the node to an anchor) or
   `support/unsupported-node` (a node kind or a relation that cannot be written,
   such as a type binding)."
  [propositions {:keys [node at reason to old]}]
  (when-not (and (string? reason) (not (str/blank? reason)))
    (err/raise :support/no-reason "re-anchoring needs a reason: why the node stands on the new anchor"
               {:node node}))
  (when-not (and (string? node) (not (str/blank? node)))
    (err/raise :support/bad-node "re-anchoring needs the reference of the node (:node)" {:node node}))
  (let [new-anchor (when (string? at) (err/rescue-any (fn [_] nil) (ref/parse at)))
        _ (when-not (= :anchor (:kind new-anchor))
            (err/raise :support/bad-anchor (str "the new anchor must be an at: reference, got " (pr-str at)) {:at at}))
        old-ref (when (some? old)
                  (let [m (when (string? old) (err/rescue-any (fn [_] nil) (ref/parse old)))]
                    (if (= :anchor (:kind m))
                      (ref/render m)
                      (err/raise :support/bad-anchor (str "the old anchor must be an at: reference, got " (pr-str old)) {:old old}))))
        node-m (ref/parse node)
        node-ref (ref/render node-m)
        old (or (old-anchor-relation propositions node-ref old-ref)
                (err/raise :support/no-anchor (str "no proposition joins " node-ref " to an anchor")
                           {:node node-ref}))
        node-a? (= node-ref (ref/node-id (:a old)))
        nf (endpoint-form node-m)
        af (endpoint-form new-anchor)
        r (:r old)
        _ (when (= "isa" r)
            (err/raise :support/unsupported-node
                       (str "the anchor of " node-ref " is a type binding; re-anchor it with a new type-of")
                       {:node node-ref :proposition (:id old)}))
        rel (relation-name r)
        form (if node-a? (str "(" rel " " nf " " af ")") (str "(" rel " " af " " nf ")"))]
    {:to (or (when (and (string? to) (not (str/blank? to))) to) (get-in old [:at :file]))
     :form form
     :replaces (:id old)
     :relation r
     :node node-ref
     :at (ref/render new-anchor)}))
