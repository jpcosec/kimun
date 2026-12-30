(ns kimun.doctor.base
  "The diagnosis of the knowledge base of a project (`kimun check` with no name), in three
   parts. Structure, whether the base can be read: declarations and their readers, packages
   (`pkg check`), the git include boundary (`kimun.include.edn`), models (projections,
   classes nobody declares, SCXML machines) and `(generated ...)` freshness. Backing, whether
   what is said still has its source: anchors and their certainty, Markdown `[[links]]`.
   Rules, whether what is said holds: SHACL shapes and universal types. Every finding is
   `:expected`, `:repairable` or `:error`. What the installation lacks is not a finding of
   the base (`kimun.doctor.installation`)."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.detector.interface :as detector]
            [kimun.errors.interface.errors :as errors]
            [kimun.search.interface.search :as search]
            [kimun.kernel.interface.err :as err]
            [kimun.host.interface :as host]
            [kimun.git.interface :as git]
            [kimun.support.interface.support :as support]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.declaration.interface :as declare]
            [kimun.doc-generator.interface.doc-generator :as generate]
            [kimun.include.interface :as include]
            [kimun.proposition.interface :as props]
            [kimun.languages.interface.languages :as languages]
            [kimun.links.interface.core :as links]
            [kimun.links.interface.recovery :as links-recovery]
            [kimun.pkg.interface.resolver :as resolver]
            [kimun.shacl.interface.shacl :as shacl]
            [kimun.scxml.interface :as scxml]
            [kimun.session.interface.session :as session]
            [kimun.typing.interface.typing :as typing]
            [kimun.project-session.interface :as project-session]
            [kimun.source-reading.interface.project :as source-project]
            [kimun.vocabulary.interface.vocabulary :as grammar]))

(def severities
  "Closed ordered set of diagnostic severity keywords returned by `diagnose`."
  #{:expected :repairable :error})

(def parts
  "The parts of the diagnosis, in the order they are read, each with the question it
   answers."
  [[:structure "can the base be read?"]
   [:backing "does what is said still have its source?"]
   [:rules "does what is said hold? (every rule, with the facts of all contexts together)"]])

(defn part-of
  "The part finding `f` belongs to: its rules are the shapes and the universal types that
   do not hold; its backing the anchors and the links; the rest is structure."
  [{:keys [category code]}]
  (cond
    (or (= :shapes category) (= "types/invalid" code)) :rules
    (#{:anchors :links} category) :backing
    :else :structure))

(defn- name-or-str
  "String name of keyword or non-nil value `v`, including namespace when keyword."
  [v]
  (cond
    (keyword? v) (if-let [ns-p (namespace v)]
                   (str ns-p "/" (name v))
                   (name v))
    (some? v) (str v)
    :else "unknown"))

(defn- git-tracked-files
  "Tracked files relative to `root` when inside a git work tree, else nil."
  [root]
  (let [inside (git/run root ["rev-parse" "--is-inside-work-tree"])]
    (when (and (zero? (:exit inside)) (= "true" (str/trim (str (:out inside)))))
      (let [r (git/run root ["ls-files" "-z"])]
        (when (zero? (:exit r))
          (->> (str/split (str (:out r)) #"\u0000")
               (remove str/blank?)
               vec))))))

(defn- workspace-files-for-include
  "Regular files under `root` (excluding `.git` and `.kimun`) for include diffing."
  [root]
  (->> (fs/glob (str root) "**" {:hidden true})
       (remove #(or (fs/directory? %)
                    (re-find #"(^|/)(\.git|\.kimun)(/|$)" (str (fs/relativize root %)))))
       (map #(str/replace (str (fs/relativize root %)) "\\" "/"))
       sort
       vec))

(def ^:private anchor-repair
  "What repairs a `:moved` or `:loose` node: look at what changed, then
   re-anchor it or mark the change as seen."
  "kimun stores changed, then (reanchor! ...) or kimun stores seen --set HEAD")

(defn- check-anchors
  "Sostén anchor findings over the propositions `ps` of the tolerant session,
   measured as `kimun stores health` measures them (`source-project/anchor-standing`, the
   input of `(certainty)`, and the anchor rows of `(anchors)`), without reading
   the declarations again. An anchor whose file is gone is only its own
   `anchors/file-missing`; otherwise a node `:moved` or `:loose` is `:repairable`, an
   anchor whose inner locator its language does not support is `:expected`, and
   any other anchor that does not resolve now (missing file, unresolved,
   ambiguous) is an `:error`. An anchor whose proposition another one `:replaces`
   (`reanchor!`, principle 7) no longer supports anything: it stays declared and
   is not a finding. `replaced` (the ids replaced in the declarations as read,
   `support/replaced-ids`) says which ones."
  [root ps read-now replaced]
  (let [anchor-ps (filterv (fn [p] (and (not (contains? replaced (:id p)))
                                        (some #(and (map? %) (:anchor %)) [(:a p) (:b p)])))
                           ps)]
    (if (empty? anchor-ps)
      []
      (let [standing (source-project/anchor-standing root anchor-ps)
            ;; a file that is gone is reported once, as its `anchors/file-missing` row:
            ;; the certainty of a node is that of the anchors whose file is there
            gone? #(= :file-missing (:status %))
            cert (support/certainty (remove gone? standing))
            rows (declared-anchors/states host/host anchor-ps
                                          {:read-now read-now :languages languages/default})
            ;; a node can be anchored in several files: name the files of the
            ;; anchors that are not :resolved, the ones that made it :moved/:loose
            path-of (->> standing
                         (remove gone?)
                         (filter #(and (:other-ref %) (get-in % [:anchor :path])
                                       (not= :resolved (support/anchor-status (:status %)))))
                         (group-by :other-ref)
                         (into {} (map (fn [[node rs]]
                                         [node (->> rs (map #(get-in % [:anchor :path])) distinct sort
                                                    (str/join ", "))]))))
            cert-findings (for [[node st] (sort-by (comp str key) cert)
                                :when (#{:moved :loose} st)
                                :let [p (get path-of node)]]
                            {:severity :repairable
                             :category :anchors
                             :code (str "anchors/" (name st))
                             :doc p
                             :detail (str "anchor certainty of `" node "` is :" (name st)
                                          (when p (str " (" p ")")))
                             :repair anchor-repair})
            row-findings (keep (fn [row]
                                 (let [st (:status row)
                                       p (get-in row [:anchor :path])]
                                   (cond
                                     (contains? #{:resolved :anchored} st) nil

                                     (= :unsupported st)
                                     {:severity :expected
                                      :category :anchors
                                      :code "anchors/unsupported"
                                      :doc p
                                      :detail (or (:reason row) (:why row)
                                                  (str "inner locator unsupported on `" p "`"))}

                                     :else
                                     (cond-> {:severity :error
                                              :category :anchors
                                              :code (str "anchors/" (name-or-str st))
                                              :doc p
                                              :detail (or (:why row)
                                                          (str "anchor `" (:ref row) "` is :" (name-or-str st)))}
                                       (= :file-missing st)
                                       (assoc :repair "restore the file, or re-point or remove the (at ...) declaration that names it")))))
                               rows)]
        (vec (concat cert-findings row-findings))))))

(defn- as-nodes [b]
  (if (vector? b) b [b]))

(defn- shacl-index
  "`{subject {sh-name [object …]}}` of the `sh:` propositions of `ps`, blank property
   shapes included."
  [ps]
  (reduce (fn [idx {:keys [r a b]}]
            (let [[_ k] (re-matches #"(?:vocab\.)?sh/(.+)" (str r))]
              (if (and k (:term a))
                (update-in idx [(:term a) k] (fnil into []) (as-nodes b))
                idx)))
          {}
          ps))

(defn- node-text
  "What a shape parameter or a typed target says, as short text."
  [n]
  (cond
    (vector? n) (str "[" (str/join " " (map node-text n)) "]")
    (not (map? n)) (str n)
    (contains? n :literal) (str (:literal n))
    :else (str (or (:term n) (:files n) (get-in n [:anchor :path]) (:path n) (pr-str n)))))

(defn- shape-headline
  "Names the class, the field and what the shape expects of the SHACL result `r`,
   reading the expected value from the shape as declared in `idx`."
  [idx {:keys [source-shape path constraint message]}]
  (let [shape (str source-shape)
        classes (map node-text (get-in idx [shape "targetClass"]))
        prop (first (filter (fn [p] (some #(= (str path) (node-text %))
                                          (get-in idx [(:term p) "path"])))
                            (get-in idx [shape "property"])))
        params (get idx (if path (:term prop) shape))
        component (str/replace (str constraint) #"^sh:|ConstraintComponent$" "")
        param (when (seq component)
                (str (str/lower-case (subs component 0 1)) (subs component 1)))
        expected (get params param)]
    (str (if (seq classes) (str "class " (str/join ", " classes)) "a node")
         (when path (str ", field " path))
         ": expected "
         (cond
           expected (str "sh:" param " " (str/join " " (map node-text expected)))
           (and message (not (str/includes? message "<urn:"))) message
           :else (str (or constraint "the shape to hold")))
         (when-let [m (get params "message")]
           (str " \"" (str/join " " (map node-text m)) "\""))
         " (shape " shape ")")))

(defn- installation-lacks
  "What of the installation the failure `e` of the rule engine says is missing (the
   interpreter or the package of the adapter, or the process that did not start), or nil
   when `e` is something else."
  [e]
  (some (fn [t]
          (when (#{:semantic/unavailable :semantic/process-died} (:type (ex-data t)))
            (or (ex-message t) (pr-str t))))
        (take-while some? (iterate ex-cause e))))

(defn- check-shapes
  "SHACL health: `(validate-shapes)` of the live session `sess` when `db`
   declares shapes (`def-type` or `sh:NodeShape`), as `{:findings [..]}`. An
   `sh:Violation` is an `:error`; `sh:Warning` and `sh:Info` are `:expected` (reported,
   they do not block). A project without shapes yields nothing. When the rule engine is
   not installed the rules were not judged: that is `:unchecked`, why, and no finding.
   `as-of` is the date asked (nil: today): the statements not in force then are left out,
   and `:not-in-force` says which (`kimun.proposition.validity/left-out`, nil when none
   was and no date was asked). A date that cannot be answered raises."
  [sess db as-of]
  (if-not (str/includes? (str (shacl/shapes-graph db {:grammar-db (grammar/grammar-db)})) "NodeShape")
    ;; no rule to judge: a date asked is still answered, so that it is not taken in silence
    (cond-> {:findings []}
      as-of (assoc :not-in-force (:value (session/eval! sess (list 'not-in-force {:as-of as-of})))))
    (try
      (let [{:keys [results not-in-force]} (:value (session/eval! sess (if as-of (list 'validate-shapes {:as-of as-of}) '(validate-shapes))))
            idx (shacl-index (:propositions db))]
        {:not-in-force not-in-force
         :findings
         (mapv (fn [r]
                 (let [sev (str (:severity r))
                       severity (if (str/ends-with? sev "Violation") :error :expected)]
                   {:severity severity
                    :category :shapes
                    :code (str "shapes/" (last (str/split sev #"[/:#]")))
                    :doc (some-> (:focus r) str)
                    :detail (str (or (:message r) "SHACL validation result")
                                 (when (:source-shape r) (str " (" (:source-shape r) ")")))
                    ::group [:shapes severity (:source-shape r) (:path r) (:constraint r)]
                    ::headline (shape-headline idx r)}))
               results)})
      (catch Throwable e
        (when (#{:cli/usage :publication/no-database} (:type (ex-data e)))
          (throw e))
        (if-let [why (installation-lacks e)]
          {:findings [] :unchecked why}
          {:findings [{:severity :error
                       :category :shapes
                       :code "shapes/engine-error"
                       :doc nil
                       :detail (or (ex-message e) (pr-str e))}]})))))

(defn- check-packages
  "Evaluates `kimun.pkg.resolver/check-project` findings at `root`."
  [root]
  (let [res (try (resolver/check-project (str root))
                 (catch Throwable e
                   {:findings [{:code :pkg/error :message (ex-message e)}]}))]
    (mapv (fn [f]
            {:severity :error
             :category :packages
             :code (name-or-str (or (:code f) (:type f) "pkg/invalid"))
             :doc (or (:path f) (:manifest-path f))
             :detail (or (:message f) (pr-str f))})
          (:findings res))))

(defn- check-ignored
  "The two sides of `:generated` in `kimun.include.edn`: declarations git ignores that no glob
   marks, so nothing reads them, and globs that no ignored file matches any more."
  [root]
  (let [decls (->> (fs/glob root "kimun/**.clj") (filter fs/regular-file?)
                   (map #(include/normalize-path (str (fs/relativize root %)))) sort vec)
        visible (set (include/visible-files root decls))
        files (include/generated-files root)]
    (into (vec (for [p decls :when (not (visible p))]
                 {:severity :repairable
                  :category :include
                  :code "include/ignored-declaration"
                  :doc p
                  :detail (str p " is ignored by git and not marked in kimun.include.edn, so it is not read")
                  :repair "add its glob to :generated in kimun.include.edn, or stop ignoring it"}))
          (for [g (include/generated-globs root)
                :let [rx (include/compile-glob g)]
                :when (not-any? #(re-matches rx %) files)]
            {:severity :expected
             :category :include
             :code "include/generated-unused"
             :doc g
             :detail (str ":generated " (pr-str g) " matches no ignored file: not generated here yet, or no longer needed")}))))

(defn- check-include
  "Evaluates `kimun.include.edn` against git tracked & working tree files."
  [root]
  (let [repo (try (git/repo-root root) (catch Exception _ nil))
        inc-file (fs/path root "kimun.include.edn")]
    (cond
      (nil? repo)
      [{:severity :expected
        :category :include
        :code "include/no-git"
        :doc nil
        :detail "project is not inside a git repository; include boundary skipped"}]

      (not (fs/regular-file? inc-file))
      (into [{:severity :expected
              :category :include
              :code "include/absent"
              :doc nil
              :detail "no kimun.include.edn at project root"}]
            (check-ignored root))

      :else
      (try
        (let [cfg (include/parse (slurp (str inc-file)))
              ws (workspace-files-for-include root)
              tracked (or (git-tracked-files root) [])
              plan (include/plan cfg ws)
              d (include/diff cfg plan {:tracked tracked :files ws :store-documents #{}})
              repair-cmd {"declared-missing" "kimun include check"
                          "declared-not-tracked" "kimun include check --staged"
                          "tracked-undeclared" "kimun include gitignore --write"}]
          (into (check-ignored root)
                (for [[k paths] (:findings d)
                     :when (seq paths)
                     p paths
                     :let [kname (name k)]]
                 {:severity :repairable
                  :category :include
                  :code (str "include/" kname)
                  :doc p
                  :detail (str "include finding " kname ": " p)
                  :repair (get repair-cmd kname "kimun include check")})))
        (catch Throwable e
          [{:severity :error
            :category :include
            :code "include/invalid"
            :doc "kimun.include.edn"
            :detail (or (ex-message e) (pr-str e))}])))))

(defn- check-models
  "Evaluates projection findings, the documents that cannot be written back, universal type
   validation, and SCXML machine checks. A round trip that only loses what the model declares
   (`:losses`, YAML comments and style) is not a finding: it is the model's known loss."
  [db read-now repo-paths proj-report]
  (let [proj-findings (for [f (:findings proj-report)]
                        {:severity :error
                         :category :models
                         :code (name-or-str (or (:code f) "projection/error"))
                         :doc (:path f)
                         :detail (or (:message f) (pr-str f))})
        roundtrip-findings (for [rt (:roundtrips proj-report)
                                 :when (:error rt)]
                             {:severity :error
                              :category :models
                              :code "models/roundtrip"
                              :doc (:path rt)
                              :detail (str "the document cannot be read and written back under its"
                                           " model: " (:error rt))})
        tres (typing/validate host/host db {:read-now read-now :paths repo-paths})
        type-findings (for [r (:results tres)
                            :when (or (:undeclared? r) (not (:valid? r)))]
                        (if (:undeclared? r)
                          (let [node (node-text (:target r))
                                class-text (str "class `" (:type r) "`")]
                            {:severity :expected
                             :category :models
                             :code "types/undeclared"
                             :doc node
                             :detail (str "`" node "` is of " class-text
                                          ", which no def-type declares, so no type rules are checked on it")
                             ::group [:undeclared (:type r)]
                             ::headline (str class-text " is used by `isa` but no def-type declares it,"
                                             " so no type rules are checked on its nodes")})
                          {:severity :error
                           :category :models
                           :code "types/invalid"
                           :doc (or (get-in r [:at :file])
                                    (get-in r [:target :path])
                                    (get-in r [:target :anchor :path]))
                           :detail (str "type `" (:type r) "` validation failed on `" (node-text (:target r)) "`: "
                                        (str/join "; " (:errors r)))}))
        scxml-findings (for [f (scxml/check-machines db)]
                         {:severity :error
                          :category :models
                          :code (name-or-str (or (:code f) "scxml/invalid"))
                          :doc nil
                          :detail (or (:message f) (pr-str f))})]
    (vec (concat proj-findings roundtrip-findings type-findings scxml-findings))))

(def ^:private history-roots
  "Paths whose Markdown is history, not live documentation: `docs/archive/` (the archived
   v2 drafts and the material kept as reference) and `runs/` (session evidence and
   measurements). A `[[link]]` there points at something that was left behind on purpose,
   so it is not a broken link of the project: on 2026-12-13 doctor reported 138 of them
   here and none of the 5 in `docs/v2/` was actionable the same way."
  ["docs/archive/" "runs/"])

(defn- history?
  "True when `path` is under one of `history-roots`."
  [path]
  (boolean (some #(str/starts-with? (str path) %) history-roots)))

(defn- check-links
  "Finds unresolved `[[links]]` across project Markdown files, leaving out the history
   roots and the documents a `:exclude` glob of kimun.include.edn claims (a wiki's copy
   of an external source is not the project's link to judge). Answers
   `{:findings [...] :excluded n}`, `n` the Markdown documents `:exclude` left out."
  [root read-now repo-paths]
  (let [present (set repo-paths)
        exclude-rx (mapv include/compile-glob (include/exclude-globs root))
        excluded? (fn [p] (boolean (some #(re-matches % p) exclude-rx)))
        by-stem (group-by links-recovery/stem repo-paths)
        lookup (fn [{:keys [target from]}]
                 (let [base (first (str/split (str target) #"#" 2))
                       near (when from
                              (some-> (fs/parent from) (fs/path base) fs/normalize str
                                      authoring/normalize-rel-path))]
                   (concat (map (fn [p] {:path p :source :store}) (get by-stem base))
                           (for [p (distinct (remove nil? [near (authoring/normalize-rel-path base)]))
                                 :when (contains? present p)]
                             {:path p :source :path}))))
        md-files (props/members "**/*.md" repo-paths)]
    {:findings (vec (for [f md-files
                          :when (not (or (history? f) (excluded? f)))
                          :let [text (read-now f)]
                          :when (string? text)
                          l (:links (links/recover-links f {:lookup lookup :content #(or (read-now %) "")}))
                          :when (not (:resolved l))]
                      (cond-> {:severity :error
                               :category :links
                               :code "links/unresolved"
                               :doc f
                               :target (:target l)
                               :reason (some-> (:reason l) name)
                               :detail (str "unresolved link [[" (:target l) "]] in " f
                                            (when-let [r (:reason l)] (str " (" (name r) ")")))}
                        (:predicate l) (assoc :predicate (:predicate l)))))
     :excluded (count (filter excluded? md-files))}))

(defn- check-generated
  "Checks `(generated ...)` recipes for missing or stale generated outputs on disk."
  [root read-now repo-paths]
  (let [sources (project-session/project-sources root)]
    (if (empty? sources)
      []
      (try
        (let [{:keys [results]} (declare/read-project-tolerant host/host sources {})
              recs (declare/recipes results)]
          (if (empty? recs)
            []
            (let [ps (vec (mapcat :propositions results))
                  outs (generate/run host/host recs {:propositions ps :paths repo-paths :read-now read-now} {})]
              (vec (keep (fn [{:keys [path text]}]
                           (let [existing (read-now path)]
                             (when (not= text existing)
                               {:severity :repairable
                                :category :generated
                                :code (if (nil? existing) "generated/missing" "generated/stale")
                                :doc path
                                :detail (str "generated output "
                                             (if (nil? existing) "missing: " "differs on disk: ")
                                             path)
                                :repair "kimun declare generate"})))
                         outs)))))
        (catch Throwable e
          [{:severity :error
            :category :generated
            :code "generated/error"
            :doc nil
            :detail (or (ex-message e) (pr-str e))}])))))

(defn- group-findings
  "One finding per cause: the findings that share a `::group` become one with its
   `::headline`, their `:count` and up to three `:examples` (`:doc` only when the
   group has one case). The others stay as they are."
  [findings]
  (let [keyed (map-indexed (fn [i f] [(or (::group f) i) f]) findings)
        members (group-by first keyed)]
    (vec (for [k (distinct (map first keyed))
               :let [fs (map second (members k))
                     f (first fs)]]
           (if-not (::group f)
             f
             (let [n (count fs)
                   examples (vec (take 3 (distinct (keep :doc fs))))]
               (-> f
                   (dissoc ::group ::headline)
                   (assoc :doc (when (= 1 n) (:doc f))
                          :count n
                          :examples examples
                          :detail (str (::headline f) ": " n (if (= 1 n) " case" " cases")
                                       (when (seq examples)
                                         (str ", e.g. " (first examples))))))))))))

(defn- by-severity [findings]
  (into {} (map (fn [s] [s (filterv #(= s (:severity %)) findings)])) severities))

(defn- normalize-only
  "Normalizes optional `:only` filter to a severity keyword or nil."
  [only]
  (when (some? only)
    (let [k (cond (keyword? only) only
                  (string? only) (keyword (str/lower-case (str/trim only)))
                  :else nil)]
      (when-not (contains? severities k)
        (err/raise :cli/usage
                   (str "--only must be one of expected, repairable, error; got " (pr-str only))
                   {:only only}))
      k)))

(defn- counts
  "How many of `fs` each severity has, and their `:total`."
  [fs]
  (assoc (update-vals (by-severity fs) count) :total (count fs)))

(defn check
  "Diagnoses the knowledge base of the project at `cwd` without mutating disk:
   - `:declarations` (broken `.clj` declaration files & readers)
   - `:anchors` (Sostén anchor resolution & certainty, as `stores health`)
   - `:shapes` (SHACL health, `(validate-shapes)`: every rule with the facts of all
     contexts together)
   - `:packages` (`kimun pkg check`)
   - `:include` (`kimun.include.edn` & git tracking boundary)
   - `:models` (projections, universal types, SCXML machines)
   - `:links` (unresolved `[[links]]` in Markdown; the documents a `:exclude` glob of
     kimun.include.edn claims are left out, and `:links-excluded` says how many)
   - `:generated` (stale or missing `(generated ...)` outputs)

   Classifies every finding into `:expected`, `:repairable` (with `:repair` CLI
   hint), or `:error`, and says its `:part` (`part-of`). Shape violations of one shape,
   field and constraint, and the classes used but never declared, are one finding each
   (`:count`, `:examples`); `:full` keeps one per case. `:summary` counts the cases, and its
   `:groups` the findings they make; `:parts` counts the cases of each part. `:unchecked`
   says what could not be judged because the installation lacks it (`[{:part :why
   :see}]`): that is no finding. `:project?` is false when the directory has no
   declarations. Option `:only` filters `:findings` to one severity; `:sdk` is the SDK of
   the session it reads (`project-session/with-read-session`); `:as-of` is the date asked
   («as it was on»; today without it): the rules leave out the statements not in force
   then, and `:not-in-force` says which, when any was or a date was asked."
  ([cwd] (check cwd {}))
  ([cwd opts]
   (let [only (normalize-only (:only opts))
         root (project-session/project-root (or cwd "."))
         read-now (project-session/project-reader root)
         repo-paths (project-session/repo-files root)
         links (check-links root read-now repo-paths)]
     (project-session/with-read-session
     (str root)
     {:tolerant? true :quiet? true :sdk (:sdk opts)}
     (fn [info]
       (let [sess (:session info)
             snap (session/snapshot sess)
             db (:db snap)
             proj-report (:projection-report (session/remembered sess))
             decl-findings (concat
                            (for [e (:declaration-errors snap)]
                              {:severity :error
                               :category :declarations
                               :code (name-or-str (or (:kind e) "declare/error"))
                               :doc (:file e)
                               :detail (or (:message e) (pr-str e))})
                            (for [e (:reading-errors info)]
                              {:severity :error
                               :category :declarations
                               :code (name-or-str (or (:kind e) "reading/error"))
                               :doc (:file e)
                               :detail (or (:message e) (pr-str e))}))
             shapes (check-shapes sess db (:as-of opts))
             all-findings (mapv #(assoc % :part (part-of %))
                                (concat decl-findings
                                        (check-anchors root (:propositions db) read-now
                                                       (support/replaced-ids
                                                        (mapcat :propositions
                                                                (:results (declare/read-project-tolerant
                                                                           host/host (project-session/project-sources root) {})))))
                                        (:findings shapes)
                                        (check-packages root)
                                        (check-include root)
                                        (check-models db read-now repo-paths proj-report)
                                        (:findings links)
                                        (check-generated root read-now repo-paths)))
             groups (group-findings all-findings)
             shown (if (:full opts)
                     (mapv #(dissoc % ::group ::headline) all-findings)
                     groups)
             grouped (by-severity shown)
             summary (assoc (counts all-findings) :groups (counts groups))
             filtered (if only
                        (get grouped only)
                        shown)
             verdict (cond
                       (pos? (:error summary)) "error"
                       (pos? (:repairable summary)) "repairable"
                       :else "ok")]
         (cond->
         {:root (str root)
          :project? (project-session/has-project-sources? root)
          :links-excluded (:excluded links)
          :verdict verdict
          :ok? (zero? (:error summary))
          :summary summary
          :parts (into {} (map (fn [[part]] [part (counts (filter #(= part (:part %)) all-findings))])) parts)
          :unchecked (if-let [why (:unchecked shapes)]
                       [{:part :rules :why why :see "kimun doctor"}]
                       [])
          :by-severity grouped
          :findings filtered}
           (:not-in-force shapes) (assoc :not-in-force (:not-in-force shapes)))))))))

(defn- wire-name [t]
  (if (keyword? t) (subs (str t) 1) (str t)))

(defn lint-problems
  "`[{:kind :severity :doc :detail}]` of the project at `cwd`: the anchors
   `stores health` finds missing, moved or loose (or why it could not say), then
   the unresolved `[[links]]` of its Markdown, with their `:target` and
   `:reason`. `:sdk` is the SDK of the session health opens."
  [cwd {:keys [sdk]}]
  (let [e (errors/wrap (fn [] {:ok true :data (detector/health sdk cwd)}))
        d (:data e)
        link-res (search/lint-links-project (str (project-session/project-root cwd)))]
    (vec
     (concat
      (when-not (:ok e)
        [{:kind (wire-name (get-in e [:error :type]))
          :severity "error"
          :doc nil
          :detail (get-in e [:error :message])}])
      (for [p (:missing d)]
        {:kind "anchors/missing" :severity "error" :doc p :detail (str "missing anchored path: " p)})
      (for [p (:moved d)]
        {:kind "anchors/moved" :severity "warning" :doc p :detail (str "moved anchor lines: " p)})
      (for [p (:loose d)]
        {:kind "anchors/loose" :severity "warning" :doc p :detail (str "loose anchor hash: " p)})
      (for [lp (:problems link-res)]
        (cond-> {:kind (or (:kind lp) "links/unresolved")
                 :severity "error"
                 :doc (:doc lp)
                 :target (:target lp)
                 :reason (:reason lp)
                 :detail (str "unresolved link [[" (:target lp) "]] (" (:reason lp) ")")}
          (:predicate lp) (assoc :predicate (:predicate lp))))))))
