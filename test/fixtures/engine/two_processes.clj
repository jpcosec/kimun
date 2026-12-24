;; Driver of kimun.session.engine-multiprocess-test: holds the database of `root` open
;; until the test says it is done.
(require '[kimun.database.interface :as database] '[babashka.fs :as fs])
(let [[dir branch sig] *command-line-args*
      conn (database/open {:storage-dir dir :branch branch})]
  (spit (str sig "/ready") "")
  (loop [n 0] (when (and (< n 600) (not (fs/exists? (str sig "/done")))) (Thread/sleep 100) (recur (inc n))))
  (database/close! conn))
(System/exit 0)
