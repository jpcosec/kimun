(ns kimun.proposition.validity
  "Whether a statement is in force on a date (JP, 2026-12-29: «the date indexes contexts:
   this rule is deprecated, it was valid while we used such a library, it is valid until
   such a date, it was overwritten by this new rule»; docs/v2/06-superficies-y-cli.md,
   «La vigencia»). The four are properties somebody wrote about the statement, each one a
   statement of its own, and this is the one place that reads them:

     (vocab.owl/deprecated S true)            not in force since the publication where kimun saw it
     (vocab.prov/invalidatedAtTime S DATE)    not in force once the date asked reaches DATE
     (vocab.dcterms/isReplacedBy S NEW)       not in force, since the publication where kimun saw
                                              it, while NEW is in force: if NEW falls, S is back
     (vocab.kimun/validWhile S OTHER)         not in force when OTHER is not in force or not said

   When a statement was said is always the publication where kimun saw it, never a date
   written by hand; «until» is a written date because it is a property of the statement, not
   its when. A statement that is not in force is not deleted and is not false: it is still
   said, with its source and its history, and it stops counting when kimun judges. Pure:
   what the publications say comes in as data."
  (:require [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.proposition.properties :as properties]
            [kimun.support.interface.support :as support]))

(def relations
  "The relations read as validity, each with the reason it gives."
  {"vocab.owl/deprecated" :deprecated
   "vocab.prov/invalidatedAtTime" :valid-until
   "vocab.dcterms/isReplacedBy" :replaced-by
   "vocab.kimun/validWhile" :valid-while})

(def ^:private rule-class "vocab.sh/NodeShape")

(defn instant
  "The instant `text` names, as a `java.time.Instant`: an ISO instant
   (`2026-06-01T00:00:00Z`, with an offset, or without zone, read as UTC) or a date
   (`2026-06-01`), which is the start of that day in UTC, or its last instant with `end?`.
   Nil when it is neither."
  ([text] (instant text false))
  ([text end?]
   (let [s (str/trim (str text))
         utc java.time.ZoneOffset/UTC
         tried (fn [f] (try (f) (catch Exception _ nil)))]
     (or (tried #(java.time.Instant/parse s))
         (tried #(.toInstant (java.time.OffsetDateTime/parse s)))
         (tried #(.toInstant (java.time.LocalDateTime/parse s) utc))
         (tried #(let [day (java.time.LocalDate/parse s)
                       start (fn [^java.time.LocalDate d] (.toInstant (.atStartOfDay d) utc))]
                   (if end?
                     (.minusMillis ^java.time.Instant (start (.plusDays day 1)) 1)
                     (start day))))))))

(defn- validity-statements [props]
  (filter #(contains? relations (str (:r %))) props))

(defn rule-name
  "The name of the rule (SHACL shape) statement `p` says there is, nil when it says none:
   a rule is the statement that says its name is a `sh:NodeShape`."
  [p]
  (when (and (= rule-class (get-in p [:b :term]))
             (contains? #{"isa" "rdf/type" "vocab.rdf/type"} (str (:r p))))
    (get-in p [:a :term])))

(defn- row
  "What the statement `q`, which writes a validity property, says of itself."
  [q reason seen]
  (cond-> (array-map :reason reason :property (str (:r q)) :value (properties/value-text (:b q))
                     :by (:by q) :declared-at (select-keys (:at q) [:file :line]) :id (:id q))
    (get seen (:id q)) (assoc :since (get seen (:id q)))))

(defn- unread
  "The validity properties of `props` that are not read, each with why: what somebody wrote
   and kimun does not count must be said, never dropped in silence."
  [props]
  (let [by-id (into {} (map (juxt :id identity)) props)
        rules (reduce (fn [m p] (if-let [n (rule-name p)] (update m n (fnil conj []) (:id p)) m)) {} props)]
    (vec
     (for [q (validity-statements props)
           :let [kind (relations (str (:r q)))
                 target (get-in q [:a :proposition])
                 other (when (map? (:b q)) (:proposition (:b q)))
                 text (properties/value-text (:b q))
                 why (cond
                       (and (nil? target) (get-in q [:a :term]))
                       (str "it is about the name `" (get-in q [:a :term]) "`, and validity is read of a statement (prop:ID, the id whole)"
                            (when-let [ids (seq (get rules (get-in q [:a :term])))]
                              (str ": the rule " (get-in q [:a :term]) " is the statement prop:" (first ids))))
                       (nil? target) "it is not about a statement (prop:ID, the id whole)"
                       (not (contains? by-id target)) (str "the project says no statement with the id " target " (in a declaration file an id goes whole)")
                       (and (= :deprecated kind) (not (contains? #{"true" "false"} text))) "deprecated takes true or false"
                       (and (= :valid-until kind) (nil? (instant text))) (str "`" text "` is not a date (2027-06-01) or an instant (2027-06-01T00:00:00Z)")
                       (and (contains? #{:replaced-by :valid-while} kind) (nil? other)) "it names no statement (prop:ID, the id whole)"
                       (and (= :replaced-by kind) (not (contains? by-id other))) (str "the project says no statement with the id " other ": nothing replaces it"))]
           :when why]
       (assoc (dissoc (row q kind nil) :reason) :about (or target (get-in q [:a :term])) :why why)))))

(defn not-in-force
  "The statements of `props` that are not in force at the instant `:at` of `opts`, each
   with why: `{:at instant-text :statements {id why} :unread [row]}`.

   `:seen` is `{id publication}`, the publication (`{:n :at :commit}`) since which each
   statement is said; one that is absent is said now and in no publication yet, so kimun
   sees it at `:now`. Nil when nobody knows the publications: then every statement counts
   as seen before `:at`.

   A why is `{:reason :property :value :by :declared-at :id :since}`: the property that
   takes it out, who wrote it and where, the id of the statement that writes it and the
   publication since which that one is said. `:reason` is `:deprecated`, `:valid-until`
   (with `:until`), `:replaced-by` (with `:replaced-by`, the id of the new one),
   `:valid-while` (with `:while`, the id of the other, and `:because`, why that one does
   not count: its own why, or `{:reason :not-said}`) or `:not-yet-said`, of a statement
   kimun saw after `:at` (`{:reason :not-yet-said :since publication}`).

   A property counts only while the statement that writes it is itself in force, and
   «deprecated» and «replaced by» only from the publication where kimun saw them; «until»
   and «while» are read whenever they were written. A statement that comes back to itself
   through its properties (a cycle) is taken as in force where the cycle closes. `:unread`
   are the validity properties that are not read, each with `:why`."
  [props {:keys [at now seen]}]
  (let [^java.time.Instant now (or now (java.time.Instant/now))
        ^java.time.Instant at (or at now)
        by-id (into {} (map (juxt :id identity)) props)
        about (reduce (fn [m q] (if-let [t (get-in q [:a :proposition])] (update m t (fnil conj []) q) m))
                      {} (validity-statements props))
        ;; asked now or later, everything said now has been seen: the publication that says
        ;; it may be written while this is answered, with an instant after `now`
        seen-by? (fn [id]
                   (or (nil? seen)
                       (not (.isBefore at now))
                       (when-let [p (get seen id)]
                         (not (.isAfter ^java.time.Instant (instant (:at p)) at)))))
        not-yet (fn [id] (when-not (seen-by? id) (array-map :reason :not-yet-said :since (get seen id))))
        lapsed (fn lapsed [id visiting]
                 (when-not (contains? visiting id)
                   (let [v (conj visiting id)
                         out (fn [other] (or (not-yet other) (lapsed other v)))]
                     (some (fn [q]
                             (let [kind (relations (str (:r q)))
                                   other (when (map? (:b q)) (:proposition (:b q)))
                                   text (properties/value-text (:b q))]
                               (when (and (nil? (lapsed (:id q) v))
                                          (or (contains? #{:valid-until :valid-while} kind) (seen-by? (:id q))))
                                 (case kind
                                   :deprecated (when (= "true" text) (row q kind seen))
                                   :valid-until (when-let [^java.time.Instant until (instant text)]
                                                  (when-not (.isAfter until at) (assoc (row q kind seen) :until text)))
                                   :replaced-by (when (and other (contains? by-id other) (or (contains? v other) (nil? (out other))))
                                                  (assoc (row q kind seen) :replaced-by other))
                                   :valid-while (cond
                                                  (nil? other) nil
                                                  (not (contains? by-id other)) (assoc (row q kind seen) :while other :because {:reason :not-said})
                                                  (contains? v other) nil
                                                  :else (when-let [w (out other)] (assoc (row q kind seen) :while other :because w)))))))
                           (get about id)))))
        candidates (if (and seen (.isBefore at now)) (map :id props) (keys about))]
    {:at (str at)
     :statements (into {} (keep (fn [id] (when (contains? by-id id)
                                           (when-let [w (or (not-yet id) (lapsed id #{}))] [id w]))))
                       candidates)
     :unread (unread props)}))

(defn- seen-of
  "`{id publication}` of the statements `ids` that `history` (a function of a set of ids, as in
   `validity`) says are said now, since which publication. Nil when there is no history or it
   says none."
  [ids history]
  (when-let [h (and history (history (set ids)))]
    (into {} (keep (fn [[id x]] (when (and (:said-now x) (:said-since x)) [id (:said-since x)]))) h)))


;; STANDING. The one notion of «en pie» (what stands): not replaced by a newer proposition
;; (`kimun.support.support/replaced-ids`) and in force (`not-in-force`). The two are composed
;; here and nowhere else; what stands is asked with `:standing` in `q` and `about`.

(defn with-replaced
  "The `not-in-force` answer `v` of `props` with what `:replaces` takes out added to `:statements`:
   the standing notion composed of the two functions that already exist. Each replaced
   statement gets the why of the proposition that replaces it (the latest one):
   `{:reason :replaced :replaced-by id :property :by :declared-at :id :since}`; `history`, when
   given, answers since which publication each replacer is said."
  ([props v] (with-replaced props v nil))
  ([props v history]
   (let [out (:statements v)
         replaced (support/replaced-ids props)]
     (if (empty? replaced)
       v
       (let [;; the latest assertion that :replaces each target: top-level or in :also-at,
             ;; later ones win (the propositions are in assertion order)
             replacers (reduce (fn [m p]
                                  (reduce (fn [m e] (if-let [t (:replaces e)] (assoc m t p) m))
                                          m (cons p (:also-at p))))
                                {} props)
             seen (seen-of (set (keep #(some-> (get replacers %) :id) replaced)) history)
             extra (into {}
                         (keep (fn [id]
                                 (when (and (not (contains? out id)) (contains? replacers id))
                                   (let [p (get replacers id)]
                                     [id (assoc (row p :replaced seen) :replaced-by (:id p))]))))
                         replaced)]
         (if (empty? extra) v (update v :statements merge extra)))))))

(defn not-standing
  "The statements of `props` that do not stand at `:at`/`:now`/`:seen` of `opts`: `not-in-force`
   plus what `:replaces` takes out (`with-replaced`; `:history` of `opts`, when given, says since
   which publication each replacer is said). Same answer shape as `not-in-force`."
  [props {:keys [history] :as opts}]
  (with-replaced props (not-in-force props opts) history))

(defn validity
  "`not-in-force` of `props` as a command asks it: `:as-of` of `opts` is the date or the
   instant asked («as it was on»; nil or blank: now), and `:history` answers, for a set of
   ids, since which publication the project says each (`{id {:said-now :said-since}}`, as
   `kimun.graph-store.interface/statement-history`; nil when there is no database to read).
   The answer gains `:as-of`, the text asked, when one was. The publications are only asked
   when something needs them: with no validity property written and no past date, nothing
   is read and `:statements` is empty. A text that is no date is `:cli/usage`; a past date
   without publications to read is `:publication/no-database`, because nobody can say what
   kimun had seen by then."
  [props {:keys [as-of history now]}]
  (let [^java.time.Instant now (or now (java.time.Instant/now))
        asked (when-not (str/blank? (str as-of)) (str/trim (str as-of)))
        ^java.time.Instant at (if asked
                                (or (instant asked true)
                                    (err/raise :cli/usage
                                               (str "`" asked "` is not a date: --as-of (:as-of in eval) takes a date, 2026-06-01 (the whole day, UTC), or an instant, 2026-06-01T12:00:00Z")
                                               {:option :as-of :given asked}))
                                now)
        past? (.isBefore at now)
        written (validity-statements props)]
    (cond-> (if (and (empty? written) (not past?))
              {:at (str at) :statements {} :unread []}
              (let [ids (if past?
                          (map :id props)
                          (distinct (concat (map :id written) (keep #(get-in % [:a :proposition]) written))))
                    h (when history (history (set ids)))
                    _ (when (and past? (nil? h))
                        (err/raise :publication/no-database
                                   (str "how it was on " asked " cannot be answered: when a statement was said is the publication where kimun saw it, "
                                        "and this project has no database of publications that can be read now. `kimun publications` makes and lists them")
                                   {:as-of asked}))
                    seen (seen-of ids history)]
                (not-in-force props {:at at :now now :seen seen})))
      asked (assoc :as-of asked))))

(defn standing-validity
  "`validity` of `props` with what `:replaces` takes out added (`with-replaced`): standing as a
   command asks it (`:as-of`, `:history`, `:now`) — the one notion of «en pie», composed in one
   place."
  [props {:keys [history] :as opts}]
  (with-replaced props (validity props opts) history))

(defn in-force
  "The statements of `props` that are in force by `validity` (an answer of `not-in-force`),
   in their order."
  [props validity]
  (let [out (:statements validity)]
    (if (empty? out) props (filterv #(not (contains? out (:id %))) props))))

(defn- publication-text [{:keys [n commit]}]
  (str "publication " n (when commit (str " (commit " (subs (str commit) 0 (min 7 (count (str commit)))) ")"))))

(defn- short-id [id] (subs (str id) 0 (min 12 (count (str id)))))

(defn why-text
  "The why of a statement that is not in force (`not-in-force`), in one sentence: the
   property, who wrote it, where, and since which publication."
  [{:keys [reason property by declared-at since until replaced-by because] other :while :as why}]
  (if (= :not-yet-said reason)
    (str "not said yet then: " (if since (str "kimun saw it in " (publication-text since) ", " (:at since)) "it is in no publication yet"))
    (str (case reason
           :deprecated (str "deprecated (" property " true)")
           :valid-until (str "it held until " until " (" property ")")
           :replaced (str "replaced by " (short-id replaced-by) " (" property ", a proposition with :replaces)")
           :replaced-by (str "replaced by " (short-id replaced-by) " (" property "), which is in force")
           :valid-while (str "it held while " (short-id other) " did (" property "), and "
                             (if (= :not-said (:reason because))
                               "the project does not say that one"
                               (str "that one is not in force: " (why-text because))))
           (str (name reason) " (" property ")"))
         (when (:id why)
           (str "; written by " (or by "nobody (the form is not signed)")
                (when (:file declared-at) (str " at " (:file declared-at) (when (:line declared-at) (str ":" (:line declared-at)))))
                ", " (if since (str "said since " (publication-text since)) "in no publication yet")
                " (" (short-id (:id why)) ")")))))

(defn left-out
  "What an answer says of the statements `validity` left out, nil when it left none out
   and no date was asked: `{:as-of text-or-nil :at instant :count n :rules [row]
   :statements [row] :not-yet-said {:count n :ids [id]} :unread [row]}`. A row is `{:id
   :why why :because sentence}`, with `:rule name` when the statement is a rule (a SHACL
   shape): `:rules` are those, `:statements` the other ones, both in the order of `props`.
   The ones not said yet on the date asked are counted and named by id only. `keep?`
   chooses the statements told (all of them without it); `:count` counts those."
  ([props validity] (left-out props validity (constantly true)))
  ([props {:keys [statements as-of at] :as validity} keep?]
   (let [told (for [p props
                    :let [w (get statements (:id p))]
                    :when (and w (keep? p))]
                (cond-> (array-map :id (:id p))
                  (rule-name p) (assoc :rule (rule-name p))
                  true (assoc :why w :because (why-text w))))
         later? #(= :not-yet-said (get-in % [:why :reason]))
         lapsed (remove later? told)
         later (filter later? told)]
     (when (or as-of (seq told) (seq (:unread validity)))
       (cond-> (array-map :as-of as-of :at at :count (count told)
                          :rules (vec (filter :rule lapsed))
                          :statements (vec (remove :rule lapsed)))
         (seq later) (assoc :not-yet-said {:count (count later) :ids (mapv :id later)})
         (seq (:unread validity)) (assoc :unread (:unread validity)))))))

(defn left-out-lines
  "The lines that say `left` (`left-out`) in a text answer, none for nil. A row that has no
   `:statement` is told by `tell`, which gives the text of a statement by its id (nil: its
   id alone)."
  ([left] (left-out-lines left nil))
  ([{:keys [as-of count rules statements not-yet-said] unread* :unread :as left} tell]
   (when left
     (let [line (fn [{:keys [id rule statement because]}]
                  (str "  " (if rule (str "rule " rule) (or statement (when tell (tell id)) "statement")) " " (short-id id) " — " because))]
       (concat
        [(str "not in force " (if as-of (str "on " as-of) "today") " (" count " left out: still said, not counted when judging; not in force is not false):")]
        (map line rules)
        (map line statements)
        (when not-yet-said
          [(str "  " (:count not-yet-said) " not said yet on that date (kimun saw them in a later publication, or they are in none yet): "
                (str/join ", " (map short-id (take 8 (:ids not-yet-said)))) (when (< 8 (:count not-yet-said)) ", …"))])
        (when (zero? count) ["  nothing"])
        (when as-of
          ["  with a date kimun judges what the project says now with the validity of that date; what it said then and no longer says is not brought back: `kimun publications`"])
        (for [u unread*]
          (str "  not read: (" (:property u) " " (short-id (:about u)) " " (:value u) ")"
               (when (:file (:declared-at u)) (str " at " (:file (:declared-at u)) ":" (:line (:declared-at u))))
               " — " (:why u))))))))
