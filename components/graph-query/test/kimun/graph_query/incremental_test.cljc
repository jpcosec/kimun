(ns kimun.graph-query.incremental-test
  "A view that follows a db edit by edit holds in Datomic what a view built from
   that db at once holds."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.database.interface :as database]
            [kimun.graph-query.core :as core]
            [kimun.graph-query.interface :as gq]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]))

(def h host/host)

(defn- random-step
  "One random edit of `d` drawn from `rnd`: assert, re-assert at a new place,
   retract a source file, retract by author, bind a type, add a subclass edge,
   declare a relation or plugin, or take one value from an entity that stays (a
   type, a plugin's doc)."
  [^java.util.Random rnd d step]
  (let [terms ['svc.api 'svc.auth 'db.users 'db.orders 'ui.web 'ui.cli]
        pick (fn [xs] (nth xs (.nextInt rnd (count xs))))
        file (str "f" (.nextInt rnd 4) ".clj")]
    (case (.nextInt rnd 10)
      0 (db/transact d h [{:op :assert :r "depends-on" :a (pick terms) :b (pick terms)
                           :at {:file file :line step} :how :observed :by (str "reading " file)}])
      1 (db/transact d h [{:op :assert :r "depends-on" :a (pick terms) :b (pick terms)
                           :at {:file file :line step}}])
      2 (db/retract-source-files d [file])
      3 (db/transact d h [{:op :retract-by :by-prefix (str "reading " file)}])
      4 (db/transact d h [{:op :bind-type :target (pick terms) :type (pick ["Service" "Store"])
                           :at {:file file :line step}}])
      5 (db/transact d h [{:op :assert :r "rdfs/subClassOf" :a (pick terms) :b (pick terms)
                           :at {:file file :line step}}])
      6 (db/transact d h [{:op :def-relation :relation (str "rel-" step) :doc (str "v" step)}])
      7 (db/transact d h [{:op :def-plugin :name (str "pl-" (.nextInt rnd 2)) :spec {:doc (str "v" step)}}])
      8 (db/transact d h [{:op :def-plugin :name (str "pl-" (.nextInt rnd 2)) :spec {}}])
      9 (if-let [bound (seq (sort-by str (keys (:type-bindings d))))]
          (update d :type-bindings dissoc (pick (vec bound)))
          d))))

(def ^:private base
  (db/transact (db/empty-db) h
               [{:op :def-relation :relation "depends-on" :doc "A depends on B"}
                {:op :def-relation :relation "rdfs/subClassOf" :doc "subclass"}
                {:op :def-type :name "Service" :spec {:kind :code :has-docstring? true}}
                {:op :def-type :name "Store" :spec {:kind :code :has-docstring? true}}]))

(defn- follow!
  "Brings the database of `view` up to `d`, as its next query would."
  [view d]
  (gq/refresh! view d)
  (gq/q view '[:find ?p . :where [?p :prop/r "none"]]))

(defn- held
  "Every datom of the database of `view`, as `[id attribute value]`."
  [view]
  (set (database/q '{:find [?id ?attr ?v]
                     :where [[?e :kimun.graph-query/eid ?id] [?e ?a ?v] [?a :db/ident ?attr]]}
                   (database/db (:conn @(:state view))))))

(defn- fresh [d]
  (let [view (gq/open)]
    (try (follow! view d)
         (held view)
         (finally (gq/close! view)))))

(deftest a-view-followed-through-random-edits-equals-a-fresh-one
  (let [ways (atom {:appended 0 :whole 0})
        shortcut (atom false)
        with-appended @#'core/with-appended]
    (with-redefs [core/with-appended (fn [& args]
                                       (let [r (apply with-appended args)]
                                         (reset! shortcut (some? r))
                                         r))]
      (doseq [seed [7 42 1234]]
        (testing (str "seed " seed)
          (let [rnd (java.util.Random. seed)
                view (gq/open)]
            (try
              (loop [step 0, previous nil, d base]
                (reset! shortcut false)
                (follow! view d)
                (when (and previous (not (identical? previous d)))
                  (swap! ways update (if @shortcut :appended :whole) inc))
                (when (zero? (mod step 10))
                  (let [followed (held view)
                        rebuilt (fresh d)]
                    (is (= rebuilt followed) (str "diverged at step " step))))
                (when (< step 400)
                  (recur (inc step) d (random-step rnd d step))))
              (finally (gq/close! view)))))))
    (is (< 100 (:appended @ways)) (str "the shortcut was taken: " @ways))
    (is (< 100 (:whole @ways)) (str "the whole difference was taken: " @ways))))
