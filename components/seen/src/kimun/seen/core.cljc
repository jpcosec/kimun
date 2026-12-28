(ns kimun.seen.core
  "The pointer `.kimun/seen.edn` (\"looked up to this commit\") and what git says changed since it, with the anchors of each changed path from a read-only session. Storeless."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.kernel.interface.err :as err]
            [kimun.git.interface :as git]
            [kimun.session.interface.session :as session]
            [kimun.project-session.interface :as project-session]))

(defn seen-dir
  "Resolves the directory holding `seen.edn` (`--store` if provided, else `<root>/.kimun`)."
  [root opts env]
  (let [s (or (:store opts) (get env "KIMUN_STORE"))]
    (str (if (and (string? s) (not (str/blank? s)))
           (fs/normalize (fs/absolutize s))
           (fs/path root ".kimun")))))

(defn changed-data
  "Computes git-changed paths since `sha` (or pointer) and the rows of
   `(anchors {:since sha})`, measured once, on each of them. Returns `{:since sha :files [{:path p :anchors rows}] ...}`."
  [sdk root sdir since]
  (let [pointer (if since (git/raw sdir) (git/read-pointer sdir root))
        _ (when-not (or since pointer)
            (err/raise :cli/usage
                       "no pointer yet: pass --since COMMIT, or create the pointer with `stores seen --set HEAD`"
                       {:group "stores" :subcommand "changed"}))
        sha (git/resolve-commit root (or since pointer))
        head (git/repo-head root)
        git-rows (git/changed-since root sha [".kimun"])
        paths (->> (mapcat (juxt :path :from) git-rows)
                   (remove #(or (nil? %) (str/blank? %)))
                   distinct
                   sort
                   vec)
        file-entries (if (empty? paths)
                       []
                       (project-session/with-read-session
                        (str root)
                        {:sdk sdk}
                        (fn [{:keys [session]}]
                          (let [rows (:value (session/eval! session (list 'anchors {:since sha})))
                                by-path (group-by #(authoring/normalize-rel-path (get-in % [:anchor :path])) rows)]
                            (mapv (fn [p]
                                    {:path p
                                     :anchors (vec (get by-path (authoring/normalize-rel-path p)))})
                                  paths)))))]
    (cond-> {:since sha
             :head head
             :dirty (boolean (seq (git/changed-since root head [".kimun"])))
             :files file-entries}
      (some? pointer) (assoc :pointer pointer))))

(defn safe-git-changed
  "Best-effort `changed-data` relative to pointer or HEAD when inside a git repo; nil otherwise."
  [sdk root sdir]
  (try
    (when (or (git/raw sdir) (git/repo-head root))
      (changed-data sdk root sdir (when-not (git/raw sdir) "HEAD")))
    (catch clojure.lang.ExceptionInfo _ nil)))

(defn pointer
  "The pointer under `sdir` against git HEAD of `root`: `{:commit :head :behind}`
   (`:commit` absent when there is no pointer yet)."
  [root sdir]
  (let [head (git/repo-head root)
        c (git/read-pointer sdir root)]
    (cond-> {:head head :behind (and (some? c) (not= c head))}
      (some? c) (assoc :commit c))))

(defn set-pointer!
  "Moves the pointer under `sdir` to `target` (a commit; nil: HEAD), atomically.
   `{:previous :commit :head :behind}`."
  [root sdir target]
  (let [head (git/repo-head root)
        previous (git/raw sdir)
        sha (git/resolve-commit root (or target head))]
    (fs/create-dirs sdir)
    (git/write-pointer! sdir sha)
    (cond-> {:commit sha :head head :behind (not= sha head)}
      (some? previous) (assoc :previous previous))))

(defn sense
  "Sostén observation `{:mode :once :observed-at :certainty :consequences}` of the project at
   `root`, plus `:changed` when it is in git."
  [sdk root sdir]
  (let [[cert cons] (project-session/eval-ro sdk root '(certainty) '(consequences))
        chg (safe-git-changed sdk root sdir)]
    (cond-> {:mode :once
             :observed-at (git/now-iso)
             :certainty cert
             :consequences cons}
      (some? chg) (assoc :changed chg))))
