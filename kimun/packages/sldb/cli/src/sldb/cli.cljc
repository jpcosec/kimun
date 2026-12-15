(ns sldb.cli
  "SLDB Ring 4 CLI face over `kimun.lib.pkg.resolver`, `sldb.docs`, and
   `kimun.ops.envelope`: zero unguarded writes and standard envelope outputs."
  (:require [kimun.pkg.interface.resolver :as resolver]
            [kimun.ops.interface.envelope :as envelope]
            [sldb.docs :as docs]))

(defn status-cmd
  "Checks SLDB packages and workspace resolution under `root` via `ops.envelope`."
  [{:keys [root]}]
  (let [chk (resolver/check-project (or root "."))]
    (if (:ok chk)
      (envelope/ok "sldb status" {:data {:checked (:checked chk)
                                         :order (:order chk)
                                         :by-ring (:by-ring chk)}})
      (envelope/failure :sldb/pkg-invalid
                        (str (count (:findings chk)) " package finding(s)")
                        {:findings (:findings chk)}
                        1))))

(defn export-cmd
  "Exports SLDB propositions of canonical `db` using the Ring 3 `sldb.docs`
   semantic-export projection wrapped in `ops.envelope`."
  [{:keys [db opts]}]
  (if-not (map? db)
    (envelope/failure :sldb/missing-db "export requires a canonical kernel db" {} 2)
    (envelope/ok "sldb export" {:data (docs/project-semantic-summary db (or opts {}))})))

(defn check-cmd
  "Validates SLDB linked documents in `db`/`repo-paths` against `sldb.docs`
   and reports unreadable documents or uncataloged losses via `ops.envelope`."
  [{:keys [db repo-paths read-now]}]
  (if-not (and (map? db) (fn? read-now))
    (envelope/failure :sldb/invalid-args "check requires :db and :read-now" {} 2)
    (let [rep (docs/evaluate-corpus db (or repo-paths []) read-now)]
      (if (and (empty? (:findings rep)) (empty? (:uncataloged-losses rep)))
        (envelope/ok "sldb check" {:data (dissoc rep :ops :docs)})
        (envelope/failure :sldb/check-failed
                          "SLDB corpus check found unreadable docs or uncataloged losses"
                          {:findings (:findings rep)
                           :uncataloged-losses (:uncataloged-losses rep)}
                          3)))))
