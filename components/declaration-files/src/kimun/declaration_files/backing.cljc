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
            [kimun.project-session.interface :as project-session]
            [kimun.source-reading.interface.project :as project]
            [kimun.support.interface.support :as support]))

(defn- unsaid-id
  "The id `given` names among the statements the publications of the project at `cwd`
   said, for one the project does not say now: `given` itself when it is whole or names
   none, the one it is the start of when there is exactly one. Several is
   `proposition/ambiguous`."
  [cwd given]
  (if (or (re-matches #"[0-9a-f]{64}" given) (< (count given) 6))
    given
    (let [hits (project-session/statement-ids cwd given)]
      (case (count hits)
        0 given
        1 (first hits)
        (err/raise :proposition/ambiguous
                   (str "`" given "` is the start of the id of " (count hits) " statements the publications said: "
                        (str/join ", " (map #(subs % 0 (min 20 (count %))) (take 8 hits))) "; give more of it")
                   {:given given :ids (vec hits)})))))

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
   database there is no `:since`. `:report` is the answer as text (`kimun.out.report`),
   what `--format text` prints, and `:lines-counted` how its lines are counted."
  [argv opts {:keys [cwd] :as ctx}]
  (let [{:keys [data] :as said} (core/about argv opts ctx)
        whole? (empty? (:files data))
        id (:proposition data)
        id (if (and whole? id (empty? (:results data)) (nil? (:proposition-record data)))
             (unsaid-id cwd id)
             id)
        said (cond-> said id (assoc-in [:data :proposition] id))
        said (cond
               (and whole? id)
               (let [node (str "prop:" id)
                     [c ss] (project-session/eval-ro (:sdk opts) cwd (list 'certainty node) (list 'backing {:node node}))
                     h (project-session/statement-history cwd (cons id (map :proposition ss)))
                     c (cond
                         (nil? h) c
                         (= :not-said (:state c)) (support/unsaid (:ref c) id h)
                         c (support/dated-certainty c id (into {} (map (juxt :ref :proposition)) ss) h))
                     before (when (and (= :not-said (:state c)) (map? (:last-said c)))
                              (last-backing cwd (:root data) id (:last-said c)))]
                 (update said :data #(cond-> (assoc % :backing (support/dated-supports ss (or h {})))
                                       c (assoc :certainty c)
                                       before (assoc :last-backing before))))

               (and whole? (:path data))
               (let [[ss] (project-session/eval-ro (:sdk opts) cwd (list 'backing {:path (:path data)}))
                     h (project-session/statement-history cwd (map :proposition ss))]
                 (update said :data assoc :backing (support/dated-supports ss (or h {}))))

               :else said)
        data (:data said)
        statements (told data)
        target (first (filter #(= id (:id %)) statements))
        text (report/about (assoc data :statements statements :target target))]
    (when (and (:path data) (empty? (:results data)))
      (env/notice! (str "nothing in the declarations of " (:root data) " names or reaches " (:path data))))
    (update said :data #(cond-> (assoc % :report text)
                          (contains? % :backing) (assoc :lines-counted report/lines-counted)))))

(defn without
  "`declare without --path PATH [--part EDN] [--proposition ID]`: if that source stopped
   saying it, which of the facts it backs would be left without backing and which would
   still be backed, and by which other source. The SDK `(backing-without {:path :part})`
   in a read-only session in memory, with `:since` in each support from the database the
   project already has. A count over the backings kimun knows: it writes nothing, runs no
   rule and tries no new statement. `--proposition` keeps one fact, by its id or the start
   of it. `:report` is the answer as text."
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
        only (some-> (:proposition opts) str/trim)
        facts (cond->> (:facts value)
                (seq only) (filterv #(str/starts-with? (str (:of %)) (str "prop:" only))))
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
      (env/notice! (str "no fact backed by " path " has an id that starts with " only)))
    {:data (report/with data :report (report/without data))}))

