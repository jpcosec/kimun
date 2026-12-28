(ns kimun.graph-store.publications
  "The publications of a store as they are told to whoever asks: which one a name
   means, what the project said at one, and what changed between two. A proposition
   is told as a statement, `{:statement :context :sources :declared-at :id}`: its
   form as a declaration writes it, with the propositions it names written out, the
   files it was read from and the places a declaration says it. Plain data in,
   plain data out."
  (:require [clojure.string :as str]
            [kimun.kernel.interface.err :as err]))

;; ---------------------------------------------------------------------------
;; Which publication a name means

(defn told
  "The publication `pub` of the database as it is told: `{:n :at :commit :batch}`,
   `:at` an ISO instant and `:commit` the one git was at, when it said one."
  [{:keys [n at head batch]}]
  (cond-> {:n n :at (str (.toInstant ^java.util.Date at)) :batch batch}
    head (assoc :commit head)))

(defn- line
  "One publication in a sentence."
  [{:keys [n at commit batch]}]
  (str n " (" at (when commit (str ", commit " (subs commit 0 (min 7 (count commit)))))
       ", batch " batch ")"))

(defn named
  "The one of `pubs` (`kimun.database.interface/publications`) that `name` means:
   its number in order from 1, its batch or the start of it, or the start of the
   commit it saw. Raises `:publication/unknown` when none is, and
   `:publication/ambiguous` when several are, both saying the ones there are."
  [pubs name]
  (let [s (str/trim (str name))
        low (str/lower-case s)
        n (when (re-matches #"\d{1,9}" s) (parse-long s))
        listed (str (count pubs) (if (= 1 (count pubs)) " publication: " " publications: ")
                    (str/join "; " (map (comp line told) pubs)))
        hits (cond
               (str/blank? s) []
               (and n (<= 1 n (count pubs))) [(nth pubs (dec n))]
               :else (or (seq (filter #(= s (:batch %)) pubs))
                         ;; a start says enough from four characters on
                         (when (<= 4 (count s))
                           (filter #(or (str/starts-with? (str (:batch %)) s)
                                        (some-> (:head %) (str/starts-with? low)))
                                   pubs))))]
    (case (count hits)
      1 (first hits)
      0 (err/raise :publication/unknown
                   (str "no publication is named `" s "`. "
                        (if (seq pubs)
                          (str "A publication is named by its number, its batch or the start of the commit it saw; there "
                               (if (= 1 (count pubs)) "is " "are ") listed)
                          "The database of this project has no publication yet"))
                   {:name s :publications (mapv told pubs)})
      (err/raise :publication/ambiguous
                 (str "`" s "` names " (count hits) " publications (" (str/join "; " (map (comp line told) hits))
                      "): name one by its number")
                 {:name s :publications (mapv told hits)}))))

;; ---------------------------------------------------------------------------
;; A proposition as a statement

(defn- node-text
  "`node` as a declaration writes it; a proposition it names is written out when
   `by-id` has it."
  [by-id node]
  (cond
    (vector? node) (str "[" (str/join " " (map #(node-text by-id %) node)) "]")
    (not (map? node)) (pr-str node)
    (contains? node :term) (str (:term node))
    (contains? node :anchor) (let [{:keys [path locator]} (:anchor node)]
                               (str "(at " (pr-str path) (apply str (map #(str " " (pr-str %)) locator)) ")"))
    (contains? node :files) (str "(files " (pr-str (:files node)) ")")
    (contains? node :generated) (str "(generated " (pr-str (get-in node [:generated :path])) ")")
    (contains? node :proposition) (if-let [p (get by-id (:proposition node))]
                                    (str "(" (:r p) " " (node-text by-id (:a p)) " " (node-text by-id (:b p)) ")")
                                    (str "(proposition " (pr-str (:proposition node)) ")"))
    (contains? node :literal) (str (pr-str (:literal node))
                                   (when (:lang node) (str "@" (:lang node)))
                                   (when (:datatype node) (str "^^" (:datatype node))))
    :else (pr-str node)))

(defn- sources-of
  "The files proposition `p` was read from, sorted."
  [p]
  (vec (sort (distinct (filter string? (cons (get-in p [:source :path]) (map :path (:sources p))))))))

(defn- places-of
  "The places a declaration says proposition `p`, as `file:line`, sorted."
  [p]
  (vec (sort (distinct (for [{:keys [file line]} (cons (:at p) (:also-at p))
                             :when file]
                         (if line (str file ":" line) (str file)))))))

(defn- statement
  "Proposition `p` as it is told."
  [by-id p]
  ;; in the order it is read
  (cond-> (array-map :statement (str "(" (:r p) " " (node-text by-id (:a p)) " " (node-text by-id (:b p)) ")"))
    (:context p) (assoc :context (:context p))
    true (assoc :sources (sources-of p)
                :declared-at (places-of p)
                :id (:id p))))

(defn told-statements
  "The `propositions` as they are told, in their order; one that names another of them is
   written out."
  [propositions]
  (let [by-id (into {} (map (juxt :id identity)) propositions)]
    (mapv #(statement by-id %) propositions)))

(defn- names-of
  "Every name proposition `p` is about: its relation, whole and after its context,
   its terms and the paths of its anchors, those of the propositions it names too."
  [by-id p]
  (let [r (str (:r p))
        of (fn of [node]
             (cond
               (vector? node) (mapcat of node)
               (not (map? node)) [(str node)]
               (contains? node :term) [(str (:term node))]
               (contains? node :anchor) [(get-in node [:anchor :path])]
               (contains? node :files) [(:files node)]
               (contains? node :generated) [(get-in node [:generated :path])]
               (contains? node :proposition) (when-let [q (get by-id (:proposition node))]
                                               (names-of by-id q))
               (contains? node :literal) [(str (:literal node))]))]
    (into #{r (subs r (inc (or (str/last-index-of r "/") -1)))}
          (concat (of (:a p)) (of (:b p))))))

(defn- wanted?
  "True when proposition `p` is one `opts` asks for: of `:context`, and about
   `:about`, a name of it or a file it was read from."
  [by-id {:keys [context about]} p]
  (and (or (nil? context) (= (str context) (:context p)))
       (or (nil? about)
           (contains? (names-of by-id p) (str about))
           (some #{(str about)} (sources-of p)))))

(defn- indexed [db]
  (into {} (map (juxt :id identity)) (:propositions db)))

(defn statements
  "What the kernel `db` says, as statements in its order: those `opts` asks for
   (`{:context c :about name}`, a name being a term, a relation or a file), or with
   neither only what was read from the files of the project. Answers `{:statements
   [..] :contexts {context n}}`, `:contexts` counting every proposition of `db`."
  [db {:keys [context about] :as opts}]
  (let [by-id (indexed db)
        keep? (if (or context about)
                #(wanted? by-id opts %)
                #(seq (sources-of %)))]
    {:statements (into [] (comp (filter keep?) (map #(statement by-id %))) (:propositions db))
     :contexts (into (sorted-map) (frequencies (map #(str (:context %)) (:propositions db))))}))

;; ---------------------------------------------------------------------------
;; What changed between two

(defn- gained-lost
  "`m` with what `now` has and `was` has not under `gained`, and the reverse under `lost`."
  [m gained lost was now]
  (let [was (set was) now (set now)]
    (cond-> m
      (seq (remove was now)) (assoc gained (vec (sort (remove was now))))
      (seq (remove now was)) (assoc lost (vec (sort (remove now was)))))))

(defn changes
  "What changed from the kernel db `before` to `after`: `{:appeared [statement]
   :disappeared [statement] :changed [statement]}`, the statements `after` says and
   `before` did not, the reverse, and those both say that are read from other files
   or said at other places, with `:sources-gained`, `:sources-lost`,
   `:declared-at-gained` and `:declared-at-lost`. Only the propositions in `ids` are
   looked at (nil: all of them); `opts` as in `statements`, with neither all."
  [before after ids opts]
  (let [was (indexed before)
        now (indexed after)
        look? (fn [by-id p]
                (and (or (nil? ids) (contains? ids (:id p)))
                     (wanted? by-id opts p)))]
    {:appeared (into [] (comp (remove #(contains? was (:id %)))
                              (filter #(look? now %))
                              (map #(statement now %)))
                     (:propositions after))
     :disappeared (into [] (comp (remove #(contains? now (:id %)))
                                 (filter #(look? was %))
                                 (map #(statement was %)))
                        (:propositions before))
     :changed (into [] (comp (filter #(contains? was (:id %)))
                             (filter #(look? now %))
                             (keep (fn [p]
                                     (let [old (get was (:id p))
                                           m (-> (statement now p)
                                                 (gained-lost :sources-gained :sources-lost
                                                              (sources-of old) (sources-of p))
                                                 (gained-lost :declared-at-gained :declared-at-lost
                                                              (places-of old) (places-of p)))]
                                       (when (some m [:sources-gained :sources-lost
                                                      :declared-at-gained :declared-at-lost])
                                         m)))))
                    (:propositions after))}))

(defn files-changed
  "The paths whose entry differs between the file marks `was` and `now` (`{path
   mark}`), or that only one has, sorted. A mark is of the content that was read."
  [was now]
  (vec (sort (filter #(not= (get was %) (get now %))
                     (distinct (concat (keys was) (keys now)))))))

;; ---------------------------------------------------------------------------
;; Since when a statement is said

(defn said-of
  "`{id statement}` of the propositions of the kernel `db` whose id is in `ids`."
  [db ids]
  (let [by-id (indexed db)]
    (into {} (for [id ids
                   :let [p (get by-id id)]
                   :when p]
               [id (statement by-id p)]))))

(defn history
  "Since when a statement is said, from what each publication said of it: `pubs` the
   publications oldest first, as they are told, and `said` its statement at each one,
   nil where the project did not say it. Nil when none said it, else `{:id :statement
   :context :said-now :said-since :history}`: the statement as it was last said,
   whether the last publication says it, the publication that began the last run of
   publications saying it, and one `:history` entry per publication where that
   changed, `{:publication p :said true :sources [path]}` when it began to be said or
   the files it is read from changed, `{:publication p :said false}` when it stopped.
   When the last publication does not say it, also `:last-said`, the last one that
   did, and `:stopped-at`, the first after it that did not. Stopping is having no
   source left that says it: nothing here says whether it is so."
  [pubs said]
  (let [steps (reduce (fn [acc [pub st]]
                        (let [now (if st {:said true :sources (:sources st)} {:said false})
                              before (some-> (peek acc) (dissoc :publication))]
                          (if (= now (or before {:said false}))
                            acc
                            (conj acc (assoc now :publication pub)))))
                      []
                      (map vector pubs said))]
    (when (seq steps)
      (let [last-statement (last (remove nil? said))
            said-now (:said (peek steps))
            ;; the steps of the last run of publications saying it
            run (->> (if said-now steps (pop steps)) reverse (take-while :said))
            stopped (when-not said-now (:publication (peek steps)))]
        (cond-> (array-map :id (:id last-statement)
                           :statement (:statement last-statement))
          (:context last-statement) (assoc :context (:context last-statement))
          true (assoc :said-now (boolean said-now)
                      :said-since (:publication (last run)))
          stopped (assoc :last-said (last (take-while #(not= stopped %) pubs))
                         :stopped-at stopped)
          true (assoc :history (mapv #(if (:said %)
                                        (array-map :publication (:publication %) :said true :sources (:sources %))
                                        (array-map :publication (:publication %) :said false))
                                     steps)))))))
