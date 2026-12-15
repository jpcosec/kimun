(ns sldb.docs-test
  "Ring 3 contract verification test for `sldb/docs`."
  (:require [clojure.test :refer [deftest is]]
            [kimun.graph.interface.db :as db]
            [kimun.ports.interface.default :as host]
            [kimun.pkg.interface.contracts :as contracts]
            [kimun.session.interface.session :as session]
            [sldb.docs :as docs]))

(deftest ring-3-contract-test
  (let [onto-src (slurp "kimun/packages/sldb/onto/src/sldb/onto.clj")
        s (session/open {:host host/host
                         :sources [{:file "kimun/packages/sldb/onto/src/sldb/onto.clj" :text onto-src}
                                   {:file "kimun/packages/sldb/docs/projections.clj" :text docs/projections-clj}]})
        snap-db (:db (session/snapshot s))
        wi-desc (docs/doc-descriptor snap-db "WorkItemDoc")
        sample {"id" "item-1" "status" "open" "tags" ["eval"] "depends_on" [] "title" "One" "summary" "Summary."}
        res-doc (contracts/verify-ring3-projection wi-desc snap-db (db/empty-db) {:fields sample})
        res-exp (contracts/verify-ring3-projection docs/semantic-export-descriptor snap-db (db/empty-db) {})]
    (is (true? (:ok res-doc)) (pr-str (:findings res-doc)))
    (is (true? (:ok res-exp)) (pr-str (:findings res-exp)))))
