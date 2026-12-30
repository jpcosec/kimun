(ns kimun.project-files.files
  "The project files the Kernel SDK reads: declaration sources (local and pinned by
   `kimun.lock.edn`), a confined reader and the repo file list."
  (:require [babashka.fs :as fs]
            [kimun.kernel.interface.err :as err]
            [kimun.git.interface :as git]
            [kimun.include.interface :as include]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.pkg.interface.resolver :as pkg-resolver]))

(defn kimun-files
  "Sorted relative `*.clj` paths under `<root>/kimun/`."
  [root]
  (authoring/declaration-files root))

(defn locked-sources
  "`{:file rel :text}` of the `.clj` entries pinned via `kimun.lock.edn`: what
   `kimun.document-editor.core` needs (`:locked-sources`) to check a declaration."
  [root]
  (mapv (fn [{:keys [abs rel]}] {:file rel :text (slurp (str abs))})
        (pkg-resolver/locked-clj-entries root)))

(defn project-sources
  "Reads `{:file rel :text ...}` for `.clj` entries pinned via `kimun.lock.edn`
   (deduplicated against local files) and all `*.clj` under `<root>/kimun/`."
  [root]
  (let [local-rels (kimun-files root)
        local-reals (into #{}
                          (map (fn [f] (str (fs/real-path (fs/path root f)))))
                          local-rels)
        locked-items (->> (pkg-resolver/locked-clj-entries root)
                          (remove #(contains? local-reals (:real %))))]
    (into (mapv (fn [{:keys [abs rel]}]
                  {:file rel :text (slurp (str abs))})
                locked-items)
          (map (fn [f] {:file f :text (slurp (str (fs/path root f)))})
               local-rels))))

(defn project-reader
  "Safe file reader `(fn [rel] text-or-nil)` scoped under `root`. A path named
   `@name/rest…` whose `name` is a `:sources` folder declared in `kimun.include.edn` is
   resolved read-only through `kimun.include.interface/resolve-source-file`; any other
   `@name/…` is an ordinary path of the project."
  [root]
  (fn [rel]
    (if (include/source-named? root rel)
      (include/read-source-file root rel)
      (try
        (let [{:keys [abs]} (authoring/safe-project-path root rel {:must-exist? true})]
          (slurp (str abs)))
        (catch Exception _
          nil)))))

(defn repo-file-list
  "Sorted regular files inside `root`, excluding `.git` and `.kimun`; in a repository, what
   git ignores counts only when `kimun.include.edn` marks it `:generated`. Plus the
   `@name/rel…` files of every `:sources` folder the project declares (read-only)."
  [root]
  (let [candidates (if-let [l (git/list-files root [".kimun"])]
                     (into l (include/generated-files root))
                     (->> (fs/glob root "**" {:hidden true})
                          (remove #(or (fs/directory? %)
                                       (re-find #"(^|/)(\.git|\.kimun)(/|$)" (str (fs/relativize root %)))))
                          (map #(str (fs/relativize root %)))))]
    (vec (sort (into (->> candidates
                          (map authoring/normalize-rel-path)
                          (filter (fn [rel]
                                    (try
                                      (boolean (:abs (authoring/safe-project-path root rel {:must-exist? true})))
                                      (catch Exception _
                                        false))))
                          distinct)
                     (include/source-files root))))))

(defn readable-file?
  "True when `rel` is a readable file of the project at `root`: inside `root` and confined,
   or named `@name/rest…` of a declared `:sources` folder that exists and resolves."
  [root rel]
  (if (include/source-named? root rel)
    (boolean (include/resolve-source-file root rel))
    (try
      (boolean (:abs (authoring/safe-project-path root rel {:must-exist? true})))
      (catch Exception _
        false))))

(defn write-project-file!
  "Writes `content` to `rel` under `root`, confined: a path that leaves the project, an absolute
   path, a `.git`/`.kimun` segment or a directory is `path/forbidden`/`path/not-a-file`
   (`authoring/safe-project-path`). Returns
   `rel` as it was normalized, relative to `root`."
  [root rel content]
  (let [{:keys [abs rel]} (authoring/safe-project-path root rel {:must-exist? false})]
    (when (fs/directory? abs)
      ;; a directory is not a file: saying so is the caller's answer, not an unexpected failure
      (err/raise :path/not-a-file (str rel " is a directory, not a file to write") {:path rel}))
    (fs/create-dirs (fs/parent abs))
    (spit (str abs) content)
    rel))
