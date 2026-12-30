(ns kimun.declaration-files.core
  "The operations of `declare` (docs/v2/drafts/diseno-evaluar.md and diseno-generar.md):
   read, anchors, add, remove, terms, about, members, generate and preview over the
   declaration files of a project. Storeless; the evaluation itself is the pure
   `kimun.declaration.core`, the I/O is here. Each operation takes `(args opts ctx)`,
   `ctx` being `{:env :cwd}` plus optional caches, and returns the body of its answer
   (`{:data …}`, with `:warnings` or metadata when it has them); the faces wrap it.
   Usage errors are `:cli/usage`."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.set :as set]
            [clojure.string :as str]
            [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.kernel.interface.err :as err]
            [kimun.host.interface :as host]
            [kimun.git.interface :as git]
            [kimun.project-root.interface :as roots]
            [kimun.include.interface :as include]
            [kimun.declaration.interface :as declare]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.doc-generator.interface.doc-generator :as generate]
            [kimun.proposition.interface :as props]
            [kimun.source-reading.interface.reading :as reading]
            [kimun.source-reading.interface.cache :as reading-cache]
            [kimun.languages.interface.languages :as languages]
            [kimun.pkg.interface.resolver :as pkg-resolver]
            [kimun.journal.interface.journal :as activity]
            [kimun.session.interface.session :as session]
            [kimun.support.interface.support :as support]))

(defn- usage!
  "Raises `:cli/usage` for the `declare` group (and `sub` when given), as the
   faces report a usage error."
  ([message data] (err/raise :cli/usage message (merge {:group "declare"} data)))
  ([sub message data] (err/raise :cli/usage message (merge {:group "declare" :subcommand sub} data))))

(defn- require-arg!
  "Positional argument `i` of `argv`, or a `:cli/usage` error naming the `what` `sub` needs."
  [argv i what sub]
  (or (get argv i) (usage! sub (str "`declare " sub "` needs " what) {})))

(def project-dir
  "The folder, under the working directory, whose `*.clj` files are the declarations
   of the project (a convention: without it there are none, and nothing fails)."
  "kimun")

(defn- project-files
  "The `*.clj` files under the project folder of `root`, as paths relative to `root`
   (always with `/`), sorted by path; [] when the folder does not exist. What git ignores
   and `kimun.include.edn` does not mark `:generated` is left out."
  [root]
  (let [dir (roots/declarations-dir root)]
    (if dir
      (->> (fs/glob dir "**.clj")
           (filter fs/regular-file?)
           (map #(str/replace (str (fs/relativize root %)) "\\" "/"))
           sort (include/visible-files root))
      [])))

(defn- project-root
  "`{:cwd :root}` as absolute real paths: `cwd` with its symlinks resolved and the root of
   its project (`kimun.project-root.interface/project-root`)."
  [cwd]
  (let [cwd (fs/real-path (fs/absolutize cwd))]
    {:cwd cwd :root (fs/path (roots/project-root cwd))}))

(defn- named
  "The path the user gave (`p`, relative to `cwd`, or absolute) as a name relative to `root`
   with `/`; an absolute path outside `root` stays absolute. `{:abs :rel :inside?}`."
  [{:keys [cwd root]} p]
  (let [abs (fs/normalize (if (fs/absolute? p) (fs/path p) (fs/path cwd p)))
        inside? (fs/starts-with? abs root)]
    {:abs abs :inside? inside?
     :rel (str/replace (str (if inside? (fs/relativize root abs) abs)) "\\" "/")}))

(defn- under-project?
  "True when `path` (absolute) is a `*.clj` file under the project folder of `root`."
  [root path]
  (and (str/ends-with? (str path) ".clj")
       (fs/starts-with? (fs/normalize path) (fs/path root project-dir))))

(defn- timeout-opts
  "`{:timeout-ms n}` for the evaluator from `$KIMUN_DECLARE_TIMEOUT_MS` in the environment of
   `ctx` (the limit for each file; unset: the evaluator's default). Not a positive integer is
   a usage error."
  [{:keys [env]}]
  (if-let [v (get env "KIMUN_DECLARE_TIMEOUT_MS")]
    (let [n (try (Long/parseLong (str/trim (str v))) (catch NumberFormatException _ nil))]
      (if (and n (pos? n))
        {:timeout-ms n}
        (usage! (str "KIMUN_DECLARE_TIMEOUT_MS must be a positive number of milliseconds, got " (pr-str v)) {:value v})))
    {}))

(defn- header
  "`{:context :requires}` of a declaration text, or nil when it does not read (the evaluator
   reports that error when it evaluates the set)."
  [file text]
  (try (declare/header-of text file) (catch clojure.lang.ExceptionInfo _ nil)))

(defn- all-project-items
  "Combines `.clj` entries pinned in `kimun.lock.edn` and local `kimun/**/*.clj`
   files under `root`, skipping locked entries already present locally by real-path."
  [root]
  (let [local-rels (project-files root)
        local-items (mapv (fn [f]
                            (let [abs (fs/path root f)]
                              {:abs abs
                               :real (str (fs/real-path abs))
                               :rel f
                               :given f
                               :inside? true}))
                          local-rels)
        local-reals (into #{} (map :real) local-items)
        locked-items (->> (pkg-resolver/locked-clj-entries root)
                          (remove #(contains? local-reals (:real %)))
                          (mapv #(assoc % :given (:rel %) :inside? true)))]
    (into locked-items local-items)))

(defn- dependencies
  "Of the project and locked declaration files not in `named` (`[{:file :text}]`),
   the ones that define, directly or through each other, a context the `named`
   ones require and no named one defines; `[{:file :text}]` in path order.
   Contexts nobody defines are left for the evaluator to report."
  [root named]
  (let [named-files (into #{} (map :file) named)
        candidates (delay (into [] (keep (fn [{:keys [abs rel]}]
                                           (when-not (contains? named-files rel)
                                             (let [text (slurp (str abs))]
                                               (when-let [h (header rel text)]
                                                 (assoc h :file rel :text text))))))
                                (all-project-items root)))
        headers (keep #(header (:file %) (:text %)) named)]
    (loop [defined (set (map :context headers))
           needed (set (mapcat :requires headers))
           taken []]
      (let [missing (remove defined needed)]
        (if-let [dep (and (seq missing) (first (filter #(and (not (some #{(:file %)} (map :file taken))) ((set missing) (:context %))) @candidates)))]
          (recur (conj defined (:context dep)) (into needed (:requires dep)) (conj taken dep))
          (mapv #(select-keys % [:file :text]) (sort-by :file taken)))))))

(defn- read-set
  "The declaration set as one project: `files` (as given, relative to the working directory)
   or, when none, locked `.clj` entries from `kimun.lock.edn` plus the files of the project
   folder of the root. Returns `{:results [{:file :context :relations :propositions}]
   :required [file…]}` with the files named relative to the root; a missing file is
   `declare/missing`. When every FILE is under the project folder the contexts they require
   that no FILE defines are looked for in the rest of the project (including locked
   packages) and loaded as dependencies: they take part in the evaluation, are listed in
   `:required` and are not in `:results`."
  [rt files ctx]
  (let [items (if (seq files)
                (mapv #(assoc (named rt %) :given %) files)
                (all-project-items (:root rt)))
        texts (mapv (fn [{:keys [abs rel given]}]
                      (when-not (fs/regular-file? abs)
                        (err/raise :declare/missing (str "declaration file not found: " given) {:file given}))
                      {:file rel :text (slurp (str abs))})
                    items)
        deps (if (and (seq files) (every? #(and (:inside? %) (under-project? (:root rt) (:abs %))) items))
               (dependencies (:root rt) texts)
               [])
        all-sources (into texts deps)
        eval-opts (assoc (timeout-opts ctx) :eval-cache (or (:eval-cache ctx) declare/eval-cache*))
        results (declare/read-project host/host all-sources eval-opts)]
    {:results (vec (take (count texts) results)) :required (mapv :file deps) :sources all-sources}))

(declare gather)

(defn read-files
  "`declare read [FILE…] [--declared-only]`: data `{:root :files [{:file :context :relations
   :propositions :readings}] :summary {:files :relations :propositions} :readings [{:pattern :at
   :context :matched :propositions :errors}] :read-propositions [p…] :reading-errors [{:path
   :pattern :at :type :message}]}`; the summary has also `:readings :read-propositions
   :reading-errors :documents-read :documents-failed` (counts; the documents are the distinct
   files the readers reach, failed the ones some reader failed on) only when the project
   declares readers. Plus
   `:required [path…]` when FILEs under the project folder needed contexts of other project
   files, loaded as dependencies and not listed in `:files`. `:propositions` of a file are the
   ones its declarations write; `:read-propositions` are the ones the readers emit
   (`(reading …)`, run on the project files they reach, `docs/v2/drafts/diseno-leer.md`), each
   with `:source {:path}` and `:sources`; `--declared-only` runs no reader (the lists are empty and
   the `:readings` carry no counts). A file that does not exist is `declare/missing`
   (1); one that does not evaluate is the `declare/*` error of the evaluator (3), naming file
   and line; a reader that fails on a file is NOT an error: it is a row of `:reading-errors`."
  [files opts {:keys [cwd] :as ctx}]
  (let [rt (project-root cwd)
        g (gather rt files ctx {:declared-only (boolean (:declared-only opts))})
        {:keys [results required readings reading-errors read-propositions documents]} g
        failed (count (into #{} (map :path) reading-errors))
        warns (vec (mapcat :warnings results))]
    (cond-> {:data (cond-> {:root (str (:root rt))
                                    :files results
                                    :summary (cond-> {:files (count results)
                                                      :relations (transduce (map (comp count :relations)) + results)
                                                      :propositions (transduce (map (comp count :propositions)) + results)}
                                               ;; only a project that declares readers has the keys of reading
                                               (seq readings) (assoc :readings (count readings)
                                                                     :read-propositions (count read-propositions)
                                                                     :reading-errors (count reading-errors)
                                                                     :documents-read (- (count documents) failed)
                                                                     :documents-failed failed))
                                    :readings readings
                                    :read-propositions read-propositions
                                    :reading-errors reading-errors}
                             (seq required) (assoc :required required))}
              (seq warns) (assoc :warnings warns))))

(defn- project-reader
  "`(fn [relative-path] text-or-nil)` over the project directory `root`; a path named
   `@name/rest…` (a `:sources` folder of `kimun.include.edn`) resolves read-only through
   `kimun.include.interface/resolve-source-file`."
  [root]
  (fn [rel]
    (if (include/source-named? root rel)
      (include/read-source-file root rel)
      (let [f (fs/path root rel)]
        (when (and (fs/regular-file? f) (not (authoring/link-into-protected? root rel)))
          (slurp (str f)))))))

(defn- comparison
  "`{:since sha :pointer sha-or-nil}` for `anchors`, or nil when there is nothing to compare
   with: `--since` (any commit git knows) or, without it, the pointer in
   `root` (`.kimun/seen.edn`, with or without a `store.edn`; a damaged one is `git/bad-pointer`, never ignored)."
  [root since]
  (let [store-dir (str (fs/path root ".kimun"))
        has-pointer? (and (nil? since) (fs/regular-file? (fs/path store-dir "seen.edn")))
        head (when (or since has-pointer?) (git/repo-head root))
        pointer (when has-pointer? (git/read-pointer store-dir root))]
    (when (or since pointer)
      {:since (git/resolve-commit root (or since pointer)) :pointer pointer :head head})))

(defn anchors
  "`declare anchors [FILE…] [--since COMMIT]`: read-only and storeless. Evaluates the
   declaration files and, for every `(at …)` used as a term of a proposition, resolves it
   against the files of the project (its root) with
   `kimun.anchoring.declared/states`. With a commit (`--since`, or the valid pointer of
   a store in the root) git says which files changed and only those are opened,
   comparing the text git keeps at the commit with the text now; without one the anchors are
   only resolved. Data `{:root :files [{:file :context :propositions}] :anchors [row…] :summary
   {:files :anchors :opened :by-status} :since :pointer :head}` (`:since`/`:pointer`/`:head`
   nil without comparison). Errors: `declare/*` of the evaluator, `declare/bad-locator`,
   `git/not-a-repository`, `git/unknown-commit`, `git/bad-pointer`, `git/error`."
  [files opts {:keys [cwd] :as ctx}]
  (let [since (:since opts)
        _ (when-not (or (nil? since) (and (string? since) (seq since)))
            (usage! "anchors" "`declare anchors --since` needs a COMMIT" {}))
        rt (project-root cwd)
        root (:root rt)
        {:keys [results required propositions reading-errors]} (gather rt files ctx {})
        props propositions
        cmp (comparison root since)
        changed (when cmp
                  (-> (into #{} (mapcat (juxt :path :from)) (remove nil? (git/changed-since root (:since cmp) [".kimun"])))
                      (disj nil)
                      ;; a `@name/…` anchor has no baseline in this repo's git: always compared
                      (into (props/source-anchor-paths props))))
        rows (declared-anchors/states host/host props
                                      {:read-now (project-reader root)
                                       :languages languages/default
                                       :read-then (when cmp #(git/show root (:since cmp) %))
                                       :changed changed})]
    {:data (cond-> {:root (str root)
                            :files (mapv #(select-keys % [:file :context :propositions]) results)
                            :anchors rows
                            :summary {:files (count results) :anchors (count rows)
                                      :opened (count (filter :opened rows))
                                      :by-status (frequencies (map :status rows))}
                            :since (:since cmp) :pointer (:pointer cmp) :head (:head cmp)}
                     (seq required) (assoc :required required)
                     (seq reading-errors) (assoc :reading-errors reading-errors))}))


(defn anchors-about
  "The `anchors` rows of the propositions whose other endpoint is term `a`: where its anchors
   stand today."
  [a ctx]
  (let [rows (get-in (anchors [] {} ctx) [:data :anchors])]
    (vec (for [r rows
               :when (= a (get-in r [:other :term]))]
           (select-keys r [:proposition :r :anchor :status :ref])))))
(def ^:private named-declarations
  "Keys of a declaration result that map a name to what the form declares."
  [:types :plugins :commands :views :projections :hooks])

(def ^:private listed-declarations
  "Keys of a declaration result that list what the forms declare, `{:key k :by name-fn}`."
  [{:key :generated :by :path} {:key :readings :by :pattern} {:key :type-bindings :by #(dissoc % :at :by)}
   {:key :store-links :by #(dissoc % :at :by)}])

(defn- new-keys
  "The propositions of `after` whose id is not in `before`, the relations of `after`
   not in `before`, and the other declarations of `after` (projections, views, hooks,
   types, plugins, commands, generated recipes, readers, type bindings, store links)
   not in `before`, as `{:kind k :name n}`."
  [before after]
  (let [ids (into #{} (map :id) (:propositions before))
        named (for [k named-declarations
                    n (sort (remove #(contains? (get before k) %) (keys (get after k))))]
                {:kind (name k) :name (str n)})
        listed (for [{k :key f :by} listed-declarations
                     :let [seen (into #{} (map f) (get before k))]
                     e (get after k)
                     :when (not (contains? seen (f e)))]
                 {:kind (name k) :name (str (f e))})]
    {:propositions (vec (remove #(contains? ids (:id %)) (:propositions after)))
     :relations (vec (sort (remove #(contains? (:relations before) %) (keys (:relations after)))))
     :declarations (vec (concat named listed))}))

(defn- files-say
  "The propositions the declaration files `sources` say, as reading them gives them."
  [sources]
  (let [s (session/open {:sources sources :tolerant? true})]
    (try (:propositions (:db (session/snapshot s)))
         (finally (session/close! s)))))

(defn- short-refs
  "The `prop:` references of the text of a form whose id is not whole (hexadecimal, fewer
   than 64 characters), outside its strings and comments: `[{:given id-start :from i :to j}]`,
   `:from` and `:to` the place of the id in `text`."
  [text]
  (let [n (count text)
        name-char? (fn [c] (or (Character/isLetterOrDigit ^char c) (contains? #{\_ \. \* \+ \! \? \< \> \= \/ \: \- \#} c)))]
    (loop [i 0 in-string? false out []]
      (if (>= i n)
        out
        (let [c (.charAt ^String text i)]
          (cond
            (= c \\) (recur (+ i 2) in-string? out)
            in-string? (recur (inc i) (not= c \") out)
            (= c \") (recur (inc i) true out)
            (= c \;) (recur (or (some-> (str/index-of text "\n" i) inc) n) false out)
            (and (str/starts-with? (subs text i) "prop:") (or (zero? i) (not (name-char? (.charAt ^String text (dec i))))))
            (let [from (+ i 5)
                  to (loop [j from] (if (and (< j n) (name-char? (.charAt ^String text j))) (recur (inc j)) j))
                  given (subs text from to)]
              (recur to false (cond-> out
                                (and (re-matches #"[0-9a-f]+" given) (< (count given) 64)) (conj {:given given :from from :to to}))))
            :else (recur (inc i) false out)))))))

(defn- whole-refs
  "The text of `form` with every `prop:` reference written with the start of an id
   (`short-refs`) expanded to the whole id of the one statement of `ids` it names:
   `{:form text :expanded [{:given :id}]}`. In a declaration file an id goes whole: a start
   that names no statement the project says now is `proposition/names-none`, the start of
   several `proposition/ambiguous`, and fewer than six characters `proposition/short-id`
   (`kimun.proposition.core/whole-id`); nothing is written then."
  [form ids]
  (let [refs (short-refs form)
        ids (when (seq refs) (ids))
        whole (mapv (fn [{:keys [given] :as r}]
                      (let [id (props/whole-id given ids)]
                        (when (= id given)
                          (err/raise :proposition/names-none
                                     (str "`prop:" given "` names no statement the project says now: no id starts with it. In a declaration file an id goes "
                                          "whole (64 characters), and `declare add` writes it whole from its start when it names exactly one statement; "
                                          "the ids there are: `kimun declare about NAME`")
                                     {:given given}))
                        (assoc r :id id)))
                    refs)]
    {:form (reduce (fn [text {:keys [from to id]}] (str (subs text 0 from) id (subs text to))) form (reverse whole))
     :expanded (mapv #(select-keys % [:given :id]) whole)}))

(defn add-form!
  "`declare add --to FILE 'FORM' [--context NAME [--require NS]...]`: appends the text of FORM (one form, as
   given, on a new last line) to the declaration file FILE (relative to the working
   directory; named in the answer relative to the root). FILE must exist; with
   `--context NAME` a missing FILE is created with `(ns NAME)`, requiring each
   `--require NS` (an existing FILE keeps its `ns`). Before writing, the set is
   evaluated in memory with the form added (the project when FILE is a `*.clj` under the
   project folder, else FILE alone): if it does not evaluate the `declare/*` error is the
   answer and nothing is written; if the form adds no proposition, no relation and no other
   declaration (projection, view, hook, type, plugin, command, generated recipe, reader, type
   binding, store link) the answer is `:added false` with a `:reason` and nothing is written; a form
   that only repeats a proposition but whose `:replaces` changes what stands (going back to an
   earlier value) is written, and that proposition counts among `:propositions`. The write is atomic and is the
   only one of the group. The form is signed `^{:by AUTHOR :at NOW} FORM` (principle 6: what an
   entry writes carries an explicit author): AUTHOR is `--by`, else $KIMUN_AUTHOR, else
   `git config user.name`, else `kimun-<--entry>` (`kimun-cli` by default). A `prop:`
   reference written with the start of an id is written with the id whole when it names one
   statement the project says now, under `:expanded [{:given :id}]`, and refused otherwise
   (`whole-refs`). Data `{:root :file :added :propositions [new] :relations [new names]
   :declarations [{:kind :name}] :by}`."
  [args opts {:keys [cwd env] :as ctx}]
  (let [[form & more] args
        to (:to opts)
        context (:context opts)
        requires (vec (distinct (:require opts)))]
    (when (or (str/blank? form) (seq more))
      (usage! "add" "`declare add --to FILE 'FORM'` needs exactly one FORM" {}))
    ;; a form that does not even read is reported by the evaluation below, with the file and line
    (let [n (try (declare/count-forms form "FORM") (catch clojure.lang.ExceptionInfo _ 1))]
      (when-not (= 1 n)
        (usage! "add" (str "`declare add` takes exactly one form, the text has " n) {:forms n})))
    (when-not (and (string? to) (seq to))
      (usage! "add" "`declare add` needs --to FILE" {}))
    (let [rt (project-root cwd)
          root (:root rt)
          {:keys [abs rel]} (named rt to)
          exists? (fs/regular-file? abs)
          _ (when (and (under-project? root abs) (fs/directory? (fs/path root project-dir))
                       (not (roots/declarations-dir root)))
              (usage! "add" (str "`" project-dir "/` is a git repository of its own, not a folder of declarations")
                      {:file rel}))
          _ (when-not (or exists? (and (string? context) (seq context)))
              (usage! "add" (str "`" to "` does not exist: create it with --context NAME") {:file to}))
          _ (when (and exists? (seq requires))
              (usage! "add" (str "--require is for a new file, and `" rel "` exists: edit its `ns`") {:file rel :require requires}))
          graph (when (and (:decl-graph ctx) (under-project? root abs)) (:decl-graph ctx))
          current (if exists? (authoring/read-text abs rel) (declare/new-file-text context requires))
          _ (when (and exists? (string? context) (seq context))
              (let [actual (:context (declare/header-of current rel))]
                (when (not= context actual)
                  (usage! "add" (str "--context " context " does not match the `ns` of " rel " (" actual ")") {:file rel :context context :actual actual}))))
          ;; a statement named by the start of its id is written with the id whole, or refused
          {form :form expanded :expanded} (whole-refs form #(map :id (:propositions (gather rt [] ctx {}))))
          by (git/resolve-author (or (:by opts) (:actor opts)) env root (str "kimun-" (or (:entry opts) "cli")))
          appended (str current (if (or (str/blank? current) (str/ends-with? current "\n")) "" "\n")
                        (declare/authored (str/trim form) by (git/now-iso)) "\n")
          eval-opts (assoc (timeout-opts ctx) :eval-cache (or (:eval-cache ctx) declare/eval-cache*))
          graph-res (when graph
                      (declare/validate-file-in-graph host/host graph rel appended eval-opts))
          [before after] (if graph-res
                           [(:before graph-res) (:after graph-res)]
                           (let [other-texts (if (under-project? root abs)
                                               (mapv (fn [item] {:file (:rel item) :text (slurp (str (:abs item)))})
                                                     (remove #(= rel (:rel %)) (all-project-items root)))
                                               [])]
                             [(when exists?
                                (first (:results (declare/read-project-affected host/host (into [{:file rel :text current}] other-texts) [rel] eval-opts))))
                              (first (:results (declare/read-project-affected host/host (into [{:file rel :text appended}] other-texts) [rel] eval-opts)))]))
          again (support/restated #(files-say (if (under-project? root abs)
                                               (into [{:file rel :text current}]
                                                     (for [item (all-project-items root) :when (not= rel (:rel item))]
                                                       {:file (:rel item) :text (slurp (str (:abs item)))}))
                                               [{:file rel :text current}]))
                                  before after)
          news (cond-> (new-keys (or before {}) after)
                 (seq again) (assoc :propositions (vec (filter (let [had (into #{} (map :id) (:propositions before))]
                                                                 #(or (not (had (:id %))) (again (:id %))))
                                                               (:propositions after)))))
          added? (boolean (or (seq (:propositions news)) (seq (:relations news)) (seq (:declarations news))))]
      (let [act-res (when added?
                      (activity/record-write! root [{:path rel :content appended}]
                                              {:op :declare-add! :actor by}))]
        (cond-> {:data (cond-> {:root (str root) :file rel :added added? :propositions (:propositions news) :relations (:relations news)
                                      :declarations (:declarations news) :by by
                                      :activity (:activity act-res)}
                               (seq expanded) (assoc :expanded expanded)
                               (not added?) (assoc :reason "the form adds no proposition, no relation and no other declaration: it was already declared"))}
        (and added? (seq again))
        (vary-meta assoc :kimun.declare/restated true) ; not said by appending alone: reload
        (and added? graph-res)
        (vary-meta assoc
                   :kimun.declare/after after
                   :kimun.declare/graph (:graph graph-res)
                   :kimun.declare/affected-files (:affected-files graph-res)))))))

(defn remove-form!
  "`declare remove --to FILE 'FORM'`: removes the matching top-level form (last
   structural match, ignoring outer `^{:by ... :at ...}` signing metadata) from
   declaration file FILE after verifying the resulting project evaluates cleanly.
   When no match exists, writes nothing and returns `:removed false`. Data:
   `{:root :file :removed :propositions :relations :declarations}`."
  [args opts {:keys [cwd env] :as ctx}]
  (let [[form & more] args
        to (:to opts)]
    (when (or (str/blank? form) (seq more))
      (usage! "remove" "`declare remove --to FILE 'FORM'` needs exactly one FORM" {}))
    (let [n (try (declare/count-forms form "FORM") (catch clojure.lang.ExceptionInfo _ 1))]
      (when-not (= 1 n)
        (usage! "remove" (str "`declare remove` takes exactly one form, the text has " n) {:forms n})))
    (when-not (and (string? to) (seq to))
      (usage! "remove" "`declare remove` needs --to FILE" {}))
    (let [rt (project-root cwd)
          root (:root rt)
          {:keys [abs rel]} (named rt to)]
      (when-not (fs/regular-file? abs)
        (err/raise :declare/missing (str "declaration file not found: " to) {:file to}))
      (let [current (authoring/read-text abs rel)
            graph (when (and (:decl-graph ctx) (under-project? root abs)) (:decl-graph ctx))
            candidate (declare/strip-matching-form current (str/trim form) rel)]
        (if-not candidate
          {:data {:root (str root)
                          :file rel
                          :removed false
                          :propositions []
                          :relations []
                          :declarations []
                          :reason "no matching top-level form found in file"}}
          (let [eval-opts (assoc (timeout-opts ctx) :eval-cache (or (:eval-cache ctx) declare/eval-cache*))
                graph-res (when graph
                            (declare/validate-file-in-graph host/host graph rel candidate eval-opts))
                [before after] (if graph-res
                                 [(:before graph-res) (:after graph-res)]
                                 (let [other-texts (if (under-project? root abs)
                                                     (mapv (fn [item] {:file (:rel item) :text (slurp (str (:abs item)))})
                                                           (remove #(= rel (:rel %)) (all-project-items root)))
                                                     [])
                                       read-rel (fn [t]
                                                  (first (filter #(= rel (:file %))
                                                                 (declare/read-project host/host (into [{:file rel :text t}] other-texts) eval-opts))))]
                                   [(read-rel current)
                                    (read-rel candidate)]))
                diff (new-keys (or after {}) (or before {}))]
            (let [act-res (activity/record-write! root [{:path rel :content candidate}]
                                                  (cond-> {:op (or (:op opts) :declare-remove!)
                                                           :actor (git/resolve-author (or (:by opts) (:actor opts)) env root "kimun-cli")}
                                                    (:reason opts) (assoc :reason (:reason opts))
                                                    (:group opts) (assoc :group (:group opts))))]
              (cond-> {:data {:root (str root)
                                    :file rel
                                    :removed true
                                    :activity (:activity act-res)
                                    :propositions (:propositions diff)
                                    :relations (:relations diff)
                                    :declarations (:declarations diff)}}
              graph-res
              (vary-meta assoc
                         :kimun.declare/after after
                         :kimun.declare/graph (:graph graph-res)
                         :kimun.declare/affected-files (:affected-files graph-res))))))))))

;; --- cut 3b: asking (docs/v2/drafts/diseno-evaluar.md §9, §11) ----------------------------

(defn- walk-files
  "The files under `root` relative to it, without `.git` and `.kimun`."
  [root]
  (->> (fs/glob root "**" {:hidden true})
       (remove #(or (fs/directory? %) (re-find #"(^|/)(\.git|\.kimun)(/|$)" (str (fs/relativize root %)))))
       (map #(str/replace (str (fs/relativize root %)) "\\" "/"))
       sort vec))

(defn- repo-files
  "`{:files [path…] :from :git|:walk}`: git's list (tracked, not ignored untracked
   and ignored but marked `:generated`, those that exist) when `root` is in a repository, the directory walk otherwise — plus the `@name/rel…` files of the `:sources`
   folders `kimun.include.edn` declares (read-only)."
  [root]
  (let [open (fn [files] (vec (remove #(authoring/link-into-protected? root %) files)))]
    (if-let [l (git/list-files root [".kimun"])]
      {:files (vec (sort (into (open (filter #(fs/regular-file? (fs/path root %)) (into l (include/generated-files root))))
                               (include/source-files root))))
       :from :git}
      {:files (vec (sort (into (open (walk-files root)) (include/source-files root)))) :from :walk})))

(defn- gather
  "Everything the commands that ask need, from ONE place: the declaration set (`read-set`)
   and, unless `:declared-only`, what the readers of its `(reading …)` read from the project
   files. Returns `{:results :required :propositions :read-propositions :readings
   :reading-errors}`: `:propositions` are ALL the propositions of the project, the declared ones
   and the read ones merged by `:id` (`kimun.source-reading.core/combine`); `:read-propositions` only
   the read ones. `:paths` (the project files, from git or the walk) are listed only when some
   reader exists, or given in `opts`. Files generated by a `(generated …)` and the ones under `kimun/` are never read."
  [rt files ctx {:keys [declared-only paths]}]
  (let [{:keys [results required sources]} (read-set rt files ctx)
        declared (vec (mapcat :propositions results))
        rs (declare/readers results)]
    (if (or declared-only (empty? rs))
      {:results results :required required :propositions declared :read-propositions []
       :readings (if declared-only (mapv #(select-keys % [:pattern :at :context]) rs) [])
       :reading-errors []}
      (let [root (:root rt)
            ps (or paths (:files (repo-files root)))
            rcache (reading-cache/open-cache root sources (cond-> {:env (:env ctx)}
                                                            (:reading-mem-cache ctx) (assoc :mem-cache (:reading-mem-cache ctx))))
            {:keys [emitted errors readings documents]}
            (reading/run rs ps (assoc (timeout-opts ctx)
                                      :read-now (project-reader root)
                                      :exclude (into #{} (map :path) (declare/recipes results))
                                      :declared-sources (include/source-info root)
                                      :cache (:cache-opt rcache)))]
        ((:flush! rcache))
        {:results results :required required
         :propositions (reading/combine declared emitted)
         :read-propositions (reading/combine [] emitted)
         :readings readings :reading-errors errors :documents documents}))))

(defn terms
  "`declare terms [FILE…]`: data `{:root :terms [{:term :count :ancestors :implicit}] :files
   [file…] :summary {:terms :implicit}}`; without FILE the project's declarations. See
   `kimun.proposition.core/terms`."
  [files _opts {:keys [cwd] :as ctx}]
  (let [rt (project-root cwd)
        {:keys [propositions required reading-errors]} (gather rt files ctx {})
        ts (props/terms propositions)]
    {:data (cond-> {:root (str (:root rt)) :terms ts :files (vec files)
                            :summary {:terms (count ts) :implicit (count (filter :implicit ts))}}
                     (seq required) (assoc :required required)
                     (seq reading-errors) (assoc :reading-errors reading-errors))}))

(defn- relative-to-root
  "`p` (relative to the working directory or absolute) as a path relative to the root; a
   path outside the root is a usage error."
  ([rt p] (relative-to-root rt "about" "--path" p))
  ([rt sub label p]
   (let [{:keys [rel inside?]} (named rt p)]
     (when-not inside?
       (usage! sub (str label " is outside the project root " (:root rt) ": " p) {:path p}))
     rel)))

(defn about
  "`declare about TERM [FILE…] [--exact]`, `declare about --path PATH [FILE…]`, or
   `declare about --proposition ID [FILE…]`: read-only, storeless. Data of the
   term form `{:root :term :exact :levels 1 :results [row…] :files}`, of the
   path form `{:root :path :results [row…] :files}`, and of the proposition
   form `{:root :proposition :levels 1 :proposition-record :target-proposition :results :files}`;
   rows in `kimun.proposition.core`. PATH is relative to the working directory
   and is answered relative to the root; the file is never opened; ID may be the start of
   the id of one proposition (`kimun.proposition.core/whole-id`), answered whole under
   `:proposition`: of one the declarations say, and, of the whole project (no FILE) when
   `ctx` brings `:statement-ids` (the ids the publications said that start with a prefix),
   of one they no longer say; `--exact` with `--path` or `--proposition` is a usage error.
   The term and the proposition forms also answer `:properties`, what the statement brings
   by how it was said and what was written about it or about the name
   (`kimun.proposition.properties/properties`)."
  [argv opts {:keys [cwd] :as ctx}]
  (let [p (:path opts)
        prop-id (:proposition opts)
        _ (when (and (contains? opts :path) (not (and (string? p) (seq p))))
            (usage! "about" "`declare about --path` needs a PATH" {}))
        _ (when (and (contains? opts :proposition) (not (and (string? prop-id) (seq prop-id))))
            (usage! "about" "`declare about --proposition` needs an ID" {}))
        _ (when (and p prop-id)
            (usage! "about" "give at most one of --path or --proposition" {}))
        _ (when (and (or p prop-id) (:exact opts))
            (usage! "about" "`--exact` only applies to a TERM query" {}))
        term (when-not (or p prop-id)
               (require-arg! argv 0 "a TERM (or --path PATH / --proposition ID)" "about"))
        files (vec (if (or p prop-id) argv (rest argv)))
        rt (project-root cwd)
        {ps :propositions required :required reading-errors :reading-errors} (gather rt files ctx {})
        data (cond
               p (props/about-path ps (relative-to-root rt p))
               prop-id (props/about ps nil {:proposition (props/whole-id prop-id (map :id ps)
                                                                         (when (empty? files) (:statement-ids ctx)))})
               :else (props/about ps term {:exact (boolean (:exact opts))}))
        data (cond-> data
               (:proposition data) (assoc :properties (props/properties ps {:proposition (:proposition data)}))
               (:term data) (assoc :properties (props/properties ps {:term (:term data)})))]
    (with-meta
      {:data (cond-> (assoc data :root (str (:root rt)) :files files :summary {:results (count (:results data))})
                     (seq required) (assoc :required required)
                     (seq reading-errors) (assoc :reading-errors reading-errors))}
      ;; every statement of the project: which of them are in force is read over all of them
      {:kimun.declare/all ps})))

(defn sharing
  "`declare sharing NAME=VALUE…`: the statements of the project that have every one of those
   properties, brought by how they were said or written about them
   (`kimun.proposition.properties/sharing`); read-only. Data `{:root :properties [{:property
   :value}] :results [proposition] :summary {:results n}}`. No property is a usage error.
   `said-since=N` is not in a statement: it is left out here (`:properties` does not have
   it, and alone it leaves every statement) for `kimun.declaration-files.backing/sharing`."
  [argv _opts {:keys [cwd] :as ctx}]
  (when (empty? argv)
    (usage! "sharing" (str "`declare sharing` needs one property or more, each NAME=VALUE: NAME one of "
                           (str/join ", " props/brought-names) " or a relation (vocab.dcterms/subject=documentacion)") {}))
  (let [rt (project-root cwd)
        {ps :propositions required :required reading-errors :reading-errors} (gather rt [] ctx {})
        specs (remove #(= "said-since" (:property %)) (mapv props/property-spec argv))
        data (if (seq specs) (props/sharing ps specs) {:properties [] :results (vec ps)})
        named (into #{} (mapcat #(keep :proposition (filter map? [(:a %) (:b %)]))) (:results data))]
    (with-meta
      {:data (cond-> (assoc data :root (str (:root rt)) :summary {:results (count (:results data))})
               (seq required) (assoc :required required)
               (seq reading-errors) (assoc :reading-errors reading-errors))}
      ;; the statements the results name, to tell them written out
      {:kimun.declare/named (filterv #(contains? named (:id %)) ps)
       :kimun.declare/all ps})))

(defn members
  "`declare members 'PATTERN'`: the project files a `(files PATTERN)` node reaches, expanded
   now and never stored. PATTERN is relative to the root. Data `{:root :pattern :members
   [path…] :files-from :git|:walk :summary {:members}}`: `:files-from` says where the list of
   project files came from. More than one argument is a usage error."
  [argv _opts {:keys [cwd]}]
  (let [pattern (require-arg! argv 0 "a PATTERN" "members")
        _ (when (> (count argv) 1)
            (usage! "members" "`declare members` takes one PATTERN and no FILE" {:extra (vec (rest argv))}))
        root (:root (project-root cwd))
        {:keys [files from]} (repo-files root)
        ms (props/members pattern files)]
    {:data {:root (str root) :pattern pattern :members ms :files-from from :summary {:members (count ms)}}}))

;; --- generate (docs/v2/drafts/diseno-generar.md) -------------------------------------------

(defn- target
  "`{:abs :real-rel}` of the generated path `rel` under `root` (real, symlinks resolved): the
   real path of the nearest existing ancestor-or-self plus the missing tail, as a path relative
   to the real root, or nil when it leaves the root."
  [root rel]
  (let [abs (fs/path root rel)
        [existing tail] (loop [p abs tail []]
                          (if (or (fs/exists? p) (fs/sym-link? p) (nil? (fs/parent p)))
                            [p tail]
                            (recur (fs/parent p) (cons (str (fs/file-name p)) tail))))
        dangling? (and (fs/sym-link? existing) (not (fs/exists? existing)))
        real (when-not dangling? (fs/real-path existing))
        full (when real (apply fs/path real tail))]
    (when (and full (fs/starts-with? full root))
      {:abs abs :real-rel (str/replace (str (fs/relativize root full)) "\\" "/")})))

(defn- check-target!
  "Raises `declare/bad-generated` (file and line of its declaration) when the generated `path`
   may not be written: under `kimun/`, `.git/` or `.kimun/`, outside the root through a symlink,
   or a folder. Returns the absolute path."
  [root {:keys [path] {:keys [file line]} :at}]
  (let [bad (fn [why] (err/raise :declare/bad-generated (str file ":" line ": cannot generate `" path "`: " why)
                                 {:path path :file file :line line}))
        t (target root path)]
    (when-let [why (generate/forbidden path)] (bad why))
    (when-not t (bad "it leaves the project root (through a symbolic link)"))
    (when-let [why (generate/forbidden (:real-rel t))] (bad (str "through a symbolic link, " why)))
    (when (fs/directory? (:abs t)) (bad "it is a folder"))
    (:abs t)))

(defn- byte-count [text] (alength (.getBytes (str text) "UTF-8")))

(defn- member-props-of
  "The propositions of `propositions` anchored at `member` (what the readings read
   from that file): what a two-arity path function decides from — e.g. the parent
   a frontmatter declares, which the member's path alone does not carry."
  [propositions member]
  (vec (filter (fn [p]
                 (or (= member (get-in p [:a :anchor :path]))
                     (= member (get-in p [:b :anchor :path]))
                     (= member (get-in p [:a :term]))
                     (= member (get-in p [:b :term]))
                     ;; reading-emitted propositions carry provenance in :source/:sources,
                     ;; not :anchor — and their subject is often an id, not the path
                     ;; (tutor_apoe alert, 2026-12-15)
                     (= member (get-in p [:source :path]))
                     (boolean (some #(= member (:path %)) (:sources p)))))
               propositions)))

(defn- call-path-fn
  "`(path-fn member member-props)`, falling back to the one-arity
   `(path-fn member)` when the declared function takes only the member."
  [path-fn member member-props]
  (try (path-fn member member-props)
       (catch Exception e
         (if (str/includes? (str (ex-message e)) "Wrong number of args")
           (path-fn member)
           (throw e)))))

(defn- expand-generated-sets
  "Expands the `(generated (files patrón) path-fn recipe)` sets of `results` against
   `files` (after the readings): one recipe entry per member, its target computed by
   the set's path function — called as `(path-fn member member-props)`, or
   `(path-fn member)` for one-arity functions; a nil answer skips the member —
   and its recipe called with the ask map plus `:member`. First declaration of a
   path wins, as with literal `generated`; a path function that fails or does not
   answer a string (or nil) is `declare/bad-generated`."
  [results files recipes propositions]
  (:out (reduce (fn [acc s]
            (reduce (fn [acc member]
                      (let [target (try (call-path-fn (:path-fn s) member
                                                      (member-props-of propositions member))
                                        (catch Exception e
                                          (err/raise :declare/bad-generated
                                                   (str "the path function of `generated` by members failed for `" member "` (pattern `" (:pattern s) "`): " (ex-message e))
                                                   {:path (pr-str member) :pattern (:pattern s)})))]
                        (when-not (or (nil? target) (string? target))
                          (err/raise :declare/bad-generated
                                     (str "the path function of `generated` by members must answer a path string (or nil to skip) for `" member "`, got " (pr-str target))
                                     {:path (pr-str member) :pattern (:pattern s)}))
                        (if (or (nil? target) (contains? (:seen acc) target))
                          acc
                          (-> acc
                              (update :seen conj target)
                              (update :out conj (cond-> {:path target :at (:at s) :context (:context s) :member member
                                                         :fn (fn [ask] ((:recipe s) (assoc ask :member member)))}
                                                  (:name s) (assoc :name (:name s))))))))
                    acc (props/members (:pattern s) files)))
          {:seen (set (map :path recipes)) :out []}
          (declare/generated-sets results))))

(defn- generation-context
  "Gathers the project declarations, recipes, reading errors, and `ask-for` context (`{:root
   :recipes :ask-ctx :reading-errors}`) for `generate` and `preview`, excluding declared
   generated paths from `:ask-ctx` `:paths` so sources and generated views never mix.
   Generation-by-members sets expand here, against the same file list the readings use."
  [rt ctx]
  (let [root (:root rt)
        all-paths (:files (repo-files root))
        {:keys [results propositions reading-errors]} (gather rt [] ctx {:paths all-paths})
        rs (into (declare/recipes results)
                 (expand-generated-sets results all-paths (declare/recipes results) propositions))
        gen-paths (into #{} (map :path) rs)]
    {:root root
     :recipes rs
     :ask-ctx {:propositions propositions
               :paths (vec (remove gen-paths all-paths))
               :read-now (project-reader root)}
     :reading-errors reading-errors}))

(defn- manifest-generated-paths
  "Reads previously recorded generated file paths from `.kimun/generated-manifest.edn`
   when `.kimun/` exists and has a manifest, else `#{}`."
  [root]
  (let [mf (fs/path root ".kimun" "generated-manifest.edn")]
    (if (fs/regular-file? mf)
      (try
        (let [data (edn/read-string (slurp (str mf)))]
          (into #{} (filter string?) (:generated data)))
        (catch Exception _ #{}))
      #{})))

(defn- head-generated-paths
  "Discovers generated file paths declared at git `HEAD` (when `root` is inside
   a git repo with commits), returning `#{}` on missing git or unreadable `HEAD`."
  [root ctx]
  (try
    (let [sha (git/repo-head root)
          changed (git/changed-since root sha [".kimun"])
          decl? #(and (string? %) (str/starts-with? % (str project-dir "/")) (str/ends-with? % ".clj"))
          decl-paths (->> (concat (project-files root)
                                  (keep :path changed)
                                  (keep :from changed))
                          (filter decl?)
                          distinct
                          sort)
          head-texts (into []
                           (keep (fn [rel]
                                   (when-let [t (git/show root sha rel)]
                                     {:file rel :text t})))
                           decl-paths)]
      (if (seq head-texts)
        (let [results (declare/read-project host/host head-texts (timeout-opts ctx))]
          (into #{} (map :path) (declare/recipes results)))
        #{}))
    (catch Exception _ #{})))

(defn- orphan-rows
  "Returns sorted `:orphan` file status rows for previously declared generated
   files (from `.kimun/generated-manifest.edn` and/or git `HEAD`) that no
   longer have a `(generated ...)` recipe and still exist on disk."
  [root current-paths ctx]
  (let [prev (set/union (manifest-generated-paths root)
                        (head-generated-paths root ctx))
        orphans (sort (set/difference prev current-paths))]
    (vec (for [p orphans
               :let [abs (fs/path root p)]
               :when (fs/regular-file? abs)]
           {:path p
            :status :orphan
            :bytes (byte-count (slurp (str abs)))
            :declared-at nil}))))

(defn- store-dir?
  "True when `<root>/.kimun/` is a store: the directory exists and is empty (a store
   just created) or holds anything besides the files a write leaves there on its own: the activity log kept without git (`activities/`,
   `activities.lock`, K1) and the `write.lock` of earlier versions. A project without a store keeps
   no generated manifest (decision kept from before K1)."
  [root]
  (let [d (fs/path root ".kimun")]
    (and (fs/directory? d)
         (let [entries (fs/list-dir d)]
           (or (empty? entries)
               (boolean (some #(not (#{"activities" "activities.lock" "write.lock"} (str (fs/file-name %))))
                              entries)))))))

(defn generate!
  "`declare generate [--check]`: runs the recipes of every `(generated path recipe)` of the
   project's declarations (`kimun/`; no FILE) and writes each file; `--check` writes nothing.
   Everything is validated and every recipe run BEFORE anything is written, so a failing
   recipe or a refused path leaves the tree as it was. Data `{:root :check :files [{:path :status
   :bytes :declared-at}] :summary {:files :created :updated :unchanged}}`, `:status` being
   `:created|:updated|:unchanged|:orphan` (with `--check`: `:missing|:differs|:same|:orphan`,
   summary keys matching). Orphan generated files are never deleted automatically; with
   `--check` any `:orphan` triggers failure `declare/generated-differs` (exit 3). Errors: the
   `declare/*` of evaluation and of `kimun.doc-generator.core` and `declare/bad-generated` for a
   refused path; FILE is a usage error."
  [argv opts {:keys [cwd] :as ctx}]
  (when (seq argv)
    (usage! "generate" "`declare generate` works on the whole project and takes no FILE" {:extra (vec argv)}))
  (let [check? (boolean (:check opts))
        {:keys [root recipes ask-ctx reading-errors]} (generation-context (project-root cwd) ctx)
        targets (into {} (map (fn [e] [(:path e) (check-target! root e)])) recipes)
        texts (generate/run host/host recipes ask-ctx (timeout-opts ctx))
        rows (mapv (fn [{:keys [path text declared-at]}]
                     (let [abs (get targets path)
                           old (when (fs/regular-file? abs) (slurp (str abs)))]
                       {:path path :text text :abs abs :declared-at declared-at
                        :status (cond (nil? old) (if check? :missing :created)
                                      (= old text) (if check? :same :unchanged)
                                      :else (if check? :differs :updated))
                        :bytes (byte-count text)}))
                   texts)
        orphans (orphan-rows root (set (keys targets)) ctx)]
    (let [gen-activity (when-not check?
                         (let [changed (vec (filter #(#{:created :updated} (:status %)) rows))
                               manifest (when (store-dir? root)
                                          {:path ".kimun/generated-manifest.edn"
                                           :content (str (pr-str {:generated (vec (sort (keys targets)))}) "\n")})]
                           (:activity (activity/record-write!
                                       root (cond-> (mapv (fn [{:keys [path text]}] {:path path :content text}) changed)
                                              manifest (conj manifest))
                                       {:op :generate! :actor (git/resolve-author (:by opts) (get ctx :env) root "kimun-cli")
                                        :allow-protected? (boolean manifest)}))))]
    (let [files (into (mapv #(select-keys % [:path :status :bytes :declared-at]) rows) orphans)
          orphan-paths (mapv :path orphans)
          data (cond-> {:root (str root) :check check? :files files :activity gen-activity
                        :summary (merge {:files (count files)} (frequencies (map :status files)))}
                 (seq orphan-paths) (assoc :orphans orphan-paths)
                 (seq reading-errors) (assoc :reading-errors reading-errors))]
      {:data data :check? check?}))))

(defn preview
  "`declare preview [PATH…]`: pure, read-only preview of the generated documents whose recipes
   are declared in the project (`kimun/`). Optional PATH arguments (relative to the working
   directory; normalized relative to the root) filter to those declared recipes; without PATH,
   all declared recipes are previewed. Validates all selected targets with `check-target!` and
   writes nothing to disk. Data `{:root :files [{:path :text :bytes :declared-at}] :summary
   {:files :bytes}}` (each file row also carries `:blocks` when its recipe returned blocks;
   plus `:reading-errors` when any reader failed)."
  [argv _opts {:keys [cwd] :as ctx}]
  (let [rt (project-root cwd)
        requested (when (seq argv)
                    (mapv (fn [p]
                            (when (str/blank? p)
                              (usage! "preview" "`declare preview` PATH cannot be empty" {:path p}))
                            (relative-to-root rt "preview" "PATH" p))
                          argv))
        {:keys [root recipes ask-ctx reading-errors]} (generation-context rt ctx)
        selected (generate/select-recipes recipes requested)
        _ (doseq [e selected] (check-target! root e))
        texts (generate/preview host/host recipes ask-ctx (assoc (timeout-opts ctx) :paths requested))
        files (mapv (fn [{:keys [path text blocks declared-at projection]}]
                      (cond-> {:path path :text text :bytes (byte-count text) :declared-at declared-at
                               :projection projection}
                        blocks (assoc :blocks blocks)))
                    texts)
        data (cond-> {:root (str root)
                      :files files
                      :summary {:files (count files)
                                :bytes (transduce (map :bytes) + 0 files)}}
               (seq reading-errors) (assoc :reading-errors reading-errors))]
    {:data data}))
