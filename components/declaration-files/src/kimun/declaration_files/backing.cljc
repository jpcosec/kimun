(ns kimun.declaration-files.backing
  "What backs the answers of `kimun declare`: `about` adds to what the declarations say of a
   file or of a statement the sources that back it, how it stands and since when, and
   `without` counts what would be left if a source stopped saying it. Both read: the forms
   run in a read-only session in memory and the publications are read from the database
   the project already has, so nothing is written and no database is made."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.declaration-files.core :as core]
            [kimun.envelope.interface :as env]
            [kimun.graph-store.interface :as graph-store]
            [kimun.kernel.interface.err :as err]
            [kimun.out.interface.report :as report]
            [kimun.proposition.interface :as props]
            [kimun.project-session.interface :as project-session]
            [kimun.source-reading.interface.project :as project]
            [kimun.support.interface.support :as support]))

(defn- last-backing
  "What backed the statement `id`, which the project no longer says, at the last
   publication that said it (`last-said` of its certainty): `{:publication p :backing
   [row]}`, each row with the part, the lines and the text of its file as it was at the
   commit of that publication (`kimun.source-reading.project/backing-at`). Nil without a
   database to read it from."
  [cwd root id last-said]
  (when-let [{:keys [publication propositions]} (and (:n last-said) (project-session/propositions-at cwd (:n last-said)))]
    {:publication publication
     :backing (project/backing-at root propositions (str "prop:" id) (:commit publication))}))

(defn- told
  "The propositions of the rows of `data` (and the one asked for) as statements, once each."
  [data]
  (let [ps (distinct (remove nil? (concat (map :proposition (:results data)) [(:proposition-record data)])))]
    (graph-store/told-statements (vec ps))))

(defn- dated
  "The property `rows` with `:since`, the publication since which `history` says the
   statement that writes each one (its `:id`), where it does."
  [rows history]
  (mapv #(dissoc % :proposition) (support/dated-supports (mapv #(assoc % :proposition (:id %)) rows) (or history {}))))

(defn- properties-of
  "The `:properties` of an answer of `about` with what only the backing and the database of
   the project know: under each `source` it brings, `:parts`, the parts of that file that
   back it (`{:part :lines :since}` of `backing`); `said-since`, the publication since
   which it is said (`certainty`): the when of a statement is the publication where kimun
   saw it, never a date written by hand; and under each written one, `:since`."
  [{:keys [properties backing certainty]} history]
  (let [parts (group-by :file backing)
        ;; of a statement the project says now: one it stopped saying has its story in :certainty
        when-said (when (contains? #{:firm :moved :loose} (:state certainty)) (:said-since certainty))]
    (-> properties
        (update :brought (fn [rows]
                           (cond-> (mapv #(if-let [ps (and (= "source" (:property %)) (seq (get parts (:value %))))]
                                            (assoc % :parts (mapv (fn [b] (select-keys b [:part :lines :since])) ps))
                                            %)
                                         rows)
                             when-said (conj {:property "said-since" :value (str (:n when-said)) :publication when-said}))))
        (update :written dated history))))

(defn- left-out
  "What the answer says of the statements among `shown` (their ids) that are not in force
   on the date `as-of` (nil: today), read over `all`, every statement of the project
   (`kimun.proposition.validity`): nil when none is out and no date was asked. Since which
   publication each was said is read from the database the project already has."
  [cwd all shown as-of]
  (let [shown (set shown)]
    (props/left-out all
                    (props/validity all {:as-of as-of :history #(project-session/statement-history cwd %)})
                    #(contains? shown (:id %)))))

(defn about
  "`declare about`: the answer of `kimun.declaration-files.core/about` with what backs it. Of the whole project,
   `--proposition ID` also answers `:certainty`, the SDK `(certainty \"prop:ID\")` (how it
   stands and since which publication it is said, or where it stopped), and `:backing`,
   `(backing {:node \"prop:ID\"})`: each support with its file, part, lines, text and the
   publication since which it is said; `--path PATH` answers `:backing` with the ones in
   that file. A statement the project no longer says has `:backing []` and `:last-backing
   {:publication :backing}`: what backed it at the last publication that said it, read from
   the files as they were at its commit. The forms run in a read-only session in memory and
   the publications are read from the database the project already has
   (`project-session/statement-history`): this command writes nothing, so without a
   database there is no `:since`. `:properties` (of a statement or of a name) gains what
   `properties-of` adds. `:not-in-force` (`left-out`) says which of the statements of the
   answer are not in force on the date `--as-of` (today without it) and why; it is absent
   when none is out and no date was asked. With `--standing` the results keep only what
   stands — no statement another one `:replaces` and none not in force — and `:not-in-force`
   is always said, counting what was left out, each with why and what replaces it. `:report`
   is the answer as text (`kimun.out.report`), what `--format text` prints, and
   `:lines-counted` how its lines are counted."
  [argv opts {:keys [cwd] :as ctx}]
  (let [standing? (boolean (:standing opts))
        {:keys [data] :as said} (core/about argv opts (assoc ctx :statement-ids #(project-session/statement-ids cwd %)))
        whole? (empty? (:files data))
        id (:proposition data)
        said (cond
               (and whole? id)
               (let [node (str "prop:" id)
                     [c ss] (project-session/eval-ro (:sdk opts) cwd (list 'certainty node) (list 'backing {:node node}))
                     h (project-session/statement-history cwd (concat [id] (map :proposition ss) (map :id (get-in data [:properties :written]))))
                     c (cond
                         (nil? h) c
                         (= :not-said (:state c)) (support/unsaid (:ref c) id h)
                         c (support/dated-certainty c id (into {} (map (juxt :ref :proposition)) ss) h))
                     before (when (and (= :not-said (:state c)) (map? (:last-said c)))
                              (last-backing cwd (:root data) id (:last-said c)))]
                 (update said :data #(as-> (cond-> (assoc % :backing (support/dated-supports ss (or h {})))
                                             c (assoc :certainty c)
                                             before (assoc :last-backing before))
                                           d (assoc d :properties (properties-of d h)))))

               (and whole? (:path data))
               (let [[ss] (project-session/eval-ro (:sdk opts) cwd (list 'backing {:path (:path data)}))
                     h (project-session/statement-history cwd (map :proposition ss))]
                 (update said :data assoc :backing (support/dated-supports ss (or h {}))))

               (and whole? (seq (get-in data [:properties :written])))
               (update-in said [:data :properties :written]
                          dated (project-session/statement-history cwd (map :id (get-in data [:properties :written]))))

               :else said)
        all (:kimun.declare/all (meta said))
        shown (cond-> (map (comp :id :proposition) (:results (:data said))) id (conj id))
        history #(project-session/statement-history cwd %)
        v (if standing?
            (props/standing-validity all {:as-of (:as-of opts) :history history})
            (props/validity all {:as-of (:as-of opts) :history history}))
        left (props/left-out all v #(contains? (set shown) (:id %)))
        ;; with --standing, :not-in-force is always said, and the results keep only what stands
        left (or left (when standing?
                        {:as-of (:as-of opts) :at (:at v) :count 0 :rules [] :statements []}))
        said (cond-> said left (assoc-in [:data :not-in-force] left))
        said (if-not standing?
               said
               (let [out (:statements v)]
                 (update said :data (fn [d]
                                      (let [rs' (filterv #(not (contains? out (get-in % [:proposition :id]))) (:results d))]
                                        (assoc d :results rs' :summary (assoc (:summary d) :results (count rs'))))))))
        data (:data said)
        statements (told data)
        target (first (filter #(= id (:id %)) statements))
        text (report/about (assoc data :statements statements :target target
                                  :left-lines (props/left-out-lines left (fn [i] (some #(when (= i (:id %)) (:statement %)) statements)))))]
    (when (and (:path data) (empty? (:results data)))
      (env/notice! (str "nothing in the declarations of " (:root data) " names or reaches " (:path data))))
    (update said :data #(cond-> (assoc % :report text)
                          (contains? % :backing) (assoc :lines-counted report/lines-counted)))))

(defn sharing
  "`declare sharing NAME=VALUE…`: the statements that have every one of those properties
   (`kimun.declaration-files.core/sharing`), with `:statements`, each told as a statement,
   and `:report`, the answer as text. `said-since=N`, the publication since which a
   statement is said, is answered from the database the project already has, as `about`
   answers it: without one no statement has it, which a notice says. `:not-in-force`
   (`left-out`) says which of them are not in force on the date `--as-of` (today without
   it): they are still answered, marked. It reads and counts: it writes nothing, runs no
   rule and says nothing of whether a statement holds."
  [argv opts {:keys [cwd] :as ctx}]
  (let [specs (mapv props/property-spec argv)
        when? #(= "said-since" (:property %))
        asked (filter when? specs)
        base (core/sharing argv opts ctx)
        h (when (seq asked) (project-session/statement-history cwd (map :id (get-in base [:data :results]))))
        said? (fn [p] (let [own (get h (:id p))]
                        (every? #(and (:said-now own) (= (:value %) (str (get-in own [:said-since :n])))) asked)))
        results (cond->> (get-in base [:data :results]) (seq asked) (filterv said?))
        left (left-out cwd (:kimun.declare/all (meta base)) (map :id results) (:as-of opts))
        data (-> (:data base)
                 (update :properties into asked)
                 (assoc :results results :summary {:results (count results)}
                        :statements (subvec (graph-store/told-statements (into (vec results) (:kimun.declare/named (meta base))))
                                            0 (count results)))
                 (cond-> left (assoc :not-in-force left)))]
    (when (and (seq asked) (nil? h))
      (env/notice! "said-since is answered from the database of the project, and it has none that can be read now: no statement is answered"))
    {:data (report/with data :report (report/sharing (assoc data :left-lines (props/left-out-lines left (fn [i] (some #(when (= i (:id %)) (:statement %)) (:statements data)))))))}))

(defn without
  "`declare without --path PATH [--part EDN] [--proposition ID]`: if that source stopped
   saying it, which of the facts it backs would be left without backing and which would
   still be backed, and by which other source. The SDK `(backing-without {:path :part})`
   in a read-only session in memory, with `:since` in each support from the database the
   project already has. A count over the backings kimun knows: it writes nothing, runs no
   rule and tries no new statement. `--proposition` keeps one fact, by its id or the start
   of it (`kimun.proposition.core/whole-id`: six characters or more; the start of several
   is `proposition/ambiguous`). `:report` is the answer as text."
  [argv opts {:keys [cwd]}]
  (let [usage! (fn [message] (err/raise :cli/usage message {:group "declare" :subcommand "without"}))
        path (:path opts)
        _ (when (seq argv)
            (usage! (str "`declare without` takes no argument: the source is --path PATH, got " (pr-str (vec argv)))))
        _ (when-not (and (string? path) (not (str/blank? path)))
            (usage! "`declare without` needs the file that goes silent: --path PATH (and --part EDN for one part of it)"))
        part (when-let [raw (:part opts)]
               (let [v (try (edn/read-string raw) (catch Exception _ ::bad))]
                 (if (vector? v)
                   v
                   (usage! (str "--part is the part of the file as an answer shows it under :part, a vector such as "
                                "'[[\"Title\" \"Section\"] {:type :paragraph, :n 1}]'; got " (pr-str raw))))))
        [value] (project-session/eval-ro (:sdk opts) cwd (list 'backing-without (cond-> {:path path} part (assoc :part part))))
        given (some-> (:proposition opts) str/trim)
        ;; whole or shortened, among the facts this source backs
        only (when (seq given)
               (props/whole-id given (keep #(second (re-matches #"prop:(.+)" (str (:of %)))) (:facts value))))
        facts (cond->> (:facts value)
                (seq only) (filterv #(= (str "prop:" only) (str (:of %)))))
        rows (mapcat #(concat (:silenced %) (:remaining %)) facts)
        h (or (project-session/statement-history cwd (map :proposition rows)) {})
        facts (mapv #(-> %
                         (update :silenced support/dated-supports h)
                         (update :remaining support/dated-supports h))
                    facts)
        value (assoc value
                     :facts facts
                     :summary (array-map :backed-by-it (count facts)
                                         :still-backed (count (filter #(= :still-backed (:answer %)) facts))
                                         :without-backing (count (filter #(= :without-backing (:answer %)) facts))))
        data (apply array-map
                    (concat [:root (str (project-session/project-root (or cwd ".")))
                             :source (:source value)]
                            (when (seq only) [:proposition only])
                            [:summary (:summary value)
                             :facts facts
                             :counted (:counted value)
                             :lines-counted report/lines-counted]))]
    (when (and (seq only) (empty? facts))
      (env/notice! (str "no fact backed by " path " has the id " only ", or one that starts with it")))
    {:data (report/with data :report (report/without data))}))

