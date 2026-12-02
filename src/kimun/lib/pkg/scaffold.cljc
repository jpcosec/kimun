(ns kimun.lib.pkg.scaffold
  "Pure per-ring package scaffold generator (`kimun pkg new --ring <1|2|3|4> <id>`),
   emitting `pkg.edn` with valid `:sha256`, Ring-specific starter source file(s),
   and minimal executable contract tests using `kimun.lib.pkg.contracts`."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.kernel.base.err :as err]
            [kimun.lib.pkg.manifest :as manifest]))

(defn- normalize-pkg-id
  "Validates qualified package symbol `id` (`ns/name`) and returns `{:id :ns-str :name-str :slug}`."
  [raw-id]
  (let [sym (cond
              (symbol? raw-id) raw-id
              (string? raw-id) (when (not (str/blank? raw-id)) (symbol (str/trim raw-id)))
              :else nil)]
    (when-not (and (symbol? sym)
                   (some? (namespace sym))
                   (not (str/blank? (name sym)))
                   (re-matches #"^[a-z][a-z0-9-]*$" (namespace sym))
                   (re-matches #"^[a-z][a-z0-9-]*$" (name sym)))
      (err/raise :pkg/invalid-id
                 (str "package id must be a lowercase qualified symbol `pkg/name`, got " (pr-str raw-id))
                 {:id (pr-str raw-id)}))
    (let [ns-part (namespace sym)
          nm-part (name sym)
          clj-ns (str (str/replace ns-part "-" "_") "." (str/replace nm-part "-" "_"))]
      {:id sym
       :ns-part ns-part
       :name-part nm-part
       :clj-ns clj-ns
       :file-stem (str (str/replace ns-part "-" "_") "/" (str/replace nm-part "-" "_"))})))

(defn- ring1-sources
  "Builds starter ontology source + contract test for Ring 1."
  [{:keys [id ns-part name-part iri prefix clj-ns entry-path test-path]}]
  (let [vocab-ns (str ns-part "." name-part)
        entry-src (str "(ns " vocab-ns "\n"
                       "  \"Ring 1 ontology package " id ".\"\n"
                       "  {:iri " (pr-str iri) " :how :declared :by " (pr-str ns-part) "}\n"
                       "  (:require [vocab.rdf :as rdf]\n"
                       "            [vocab.rdfs :as rdfs]\n"
                       "            [vocab.dcterms :as dcterms]))\n\n"
                       "(relation item-note \"Domain note attached to item A.\" {:kind :datatype})\n\n"
                       "(rdf/type " vocab-ns "/Item rdfs/Class)\n")
        sha (manifest/sha256-str entry-src)
        manifest-map {:id id
                      :ring 1
                      :version "0.1.0"
                      :default-prefix prefix
                      :iri iri
                      :requires {'vocab/dcterms "1.0.0"}
                      :provides {:ontologies [id]}
                      :entry entry-path
                      :sha256 sha}
        test-src (str "(ns " clj-ns "-test\n"
                      "  \"Contract test for Ring 1 package " id ".\"\n"
                      "  (:require [clojure.edn :as edn]\n"
                      "            [clojure.test :refer [deftest is]]\n"
                      "            [kimun.lib.pkg.contracts :as contracts]))\n\n"
                      "(deftest ring-1-contract-test\n"
                      "  (let [manifest (edn/read-string " (pr-str (pr-str manifest-map)) ")\n"
                      "        res (contracts/verify-ring1-package\n"
                      "             {:manifest manifest\n"
                      "              :sources [{:file " (pr-str entry-path) "\n"
                      "                         :text " (pr-str entry-src) "}]})]\n"
                      "    (is (true? (:ok res)) (pr-str (:findings res)))))\n")]
    {:manifest manifest-map
     :files {"pkg.edn" (str (pr-str manifest-map) "\n")
             entry-path entry-src
             test-path test-src}}))

(defn- ring2-sources
  "Builds starter derived-engine source + rebuild-from-db test for Ring 2."
  [{:keys [id clj-ns entry-path test-path]}]
  (let [entry-src (str "(ns " clj-ns "\n"
                       "  \"Ring 2 derived engine package " id " following `contracts/DerivedEngine`.\"\n"
                       "  (:require [kimun.lib.pkg.contracts :as contracts]))\n\n"
                       "(defn create-engine\n"
                       "  \"Instantiates a disposable Ring 2 `DerivedEngine` backed by Datalog.\"\n"
                       "  []\n"
                       "  (contracts/make-datalog-engine))\n")
        sha (manifest/sha256-str entry-src)
        manifest-map {:id id
                      :ring 2
                      :version "0.1.0"
                      :requires {'vocab/dcterms "1.0.0"}
                      :provides {:engines [id]}
                      :entry entry-path
                      :sha256 sha}
        test-src (str "(ns " clj-ns "-test\n"
                      "  \"Rebuild-from-db contract test for Ring 2 package " id ".\"\n"
                      "  (:require [clojure.test :refer [deftest is]]\n"
                      "            [kimun.kernel.graph.db :as db]\n"
                      "            [kimun.kernel.ports.default :as host]\n"
                      "            [kimun.lib.pkg.contracts :as contracts]\n"
                      "            [" clj-ns " :as eng]))\n\n"
                      "(deftest ring-2-contract-test\n"
                      "  (let [d (-> (db/empty-db)\n"
                      "              (db/transact host/host\n"
                      "                           [{:op :def-relation :relation \"r\" :context \"app\" :doc \"rel\" :at nil}\n"
                      "                            {:op :assert :r \"app/r\" :a {:term \"app/A\"} :b {:term \"app/B\"}\n"
                      "                             :context \"app\" :how :declared :at nil}]))\n"
                      "        res (contracts/verify-ring2-engine (eng/create-engine) d '[:find [?b ...] :where [?p :prop/r \"app/r\"] [?p :prop/b-id ?b]])]\n"
                      "    (is (true? (:ok res)) (pr-str (:findings res)))))\n")]
    {:manifest manifest-map
     :files {"pkg.edn" (str (pr-str manifest-map) "\n")
             entry-path entry-src
             test-path test-src}}))

(defn- ring3-sources
  "Builds starter Ring 3 projection source + uniform envelope/roundtrip test for Ring 3."
  [{:keys [id clj-ns entry-path test-path]}]
  (let [entry-src (str "(ns " clj-ns "\n"
                       "  \"Ring 3 domain projection package " id " emitting `{:data :projection :lost :looked :empty-reason}`.\"\n"
                       "  (:require [kimun.lib.pkg.contracts :as contracts]))\n\n"
                       "(defn project\n"
                       "  \"Projects propositions of canonical `db` under the uniform Ring 3 envelope.\"\n"
                       "  [db _opts]\n"
                       "  (let [items (->> (:propositions db)\n"
                       "                   (map (fn [p] {:r (:r p) :a (:a p) :b (:b p)}))\n"
                       "                   (sort-by (comp pr-str (juxt :r :a :b)))\n"
                       "                   vec)]\n"
                       "    (contracts/ring3-envelope\n"
                       "     {:data (when (seq items) items)\n"
                       "      :projection {:id '" id "\n"
                       "                   :rules \"sorted (R A B) triple projection\"\n"
                       "                   :conserves :part\n"
                       "                   :check :roundtrip\n"
                       "                   :lost [:provenance-ids :lines]}\n"
                       "      :lost [:provenance-ids :lines]\n"
                       "      :looked {:propositions (count items)}\n"
                       "      :empty-reason (when (empty? items) \"grafo-vacio\")})))\n\n"
                       "(def descriptor\n"
                       "  \"Ring 3 executable projection descriptor.\"\n"
                       "  {:id '" id "\n"
                       "   :requires-ontologies []\n"
                       "   :rules \"sorted (R A B) triple projection\"\n"
                       "   :keeps [:r :a :b]\n"
                       "   :project project\n"
                       "   :read-back (fn [_db out _opts] (set (map (juxt :r :a :b) (:data out))))\n"
                       "   :check-roundtrip (fn [db out opts]\n"
                       "                      {:ok (= (:data out) (:data (project db opts)))\n"
                       "                       :lost (:lost out)})})\n")
        sha (manifest/sha256-str entry-src)
        manifest-map {:id id
                      :ring 3
                      :version "0.1.0"
                      :requires {'vocab/dcterms "1.0.0"}
                      :provides {:projections [id]}
                      :entry entry-path
                      :sha256 sha}
        test-src (str "(ns " clj-ns "-test\n"
                      "  \"Uniform contract test for Ring 3 package " id ".\"\n"
                      "  (:require [clojure.test :refer [deftest is]]\n"
                      "            [kimun.kernel.graph.db :as db]\n"
                      "            [kimun.kernel.ports.default :as host]\n"
                      "            [kimun.lib.pkg.contracts :as contracts]\n"
                      "            [" clj-ns " :as proj]))\n\n"
                      "(deftest ring-3-contract-test\n"
                      "  (let [d (-> (db/empty-db)\n"
                      "              (db/transact host/host\n"
                      "                           [{:op :def-relation :relation \"r\" :context \"app\" :doc \"rel\" :at nil}\n"
                      "                            {:op :assert :r \"app/r\" :a {:term \"app/A\"} :b \"ok\" :context \"app\" :how :declared :at nil}]))\n"
                      "        res (contracts/verify-ring3-projection proj/descriptor d (db/empty-db) {})]\n"
                      "    (is (true? (:ok res)) (pr-str (:findings res)))))\n")]
    {:manifest manifest-map
     :files {"pkg.edn" (str (pr-str manifest-map) "\n")
             entry-path entry-src
             test-path test-src}}))

(defn- ring4-sources
  "Builds starter Ring 4 face/quarantine command source + envelope test for Ring 4."
  [{:keys [id clj-ns entry-path test-path quarantine? retire-when]}]
  (let [entry-src (str "(ns " clj-ns "\n"
                       "  \"Ring 4 face/quarantine package " id " returning `kimun.ops.envelope` values.\"\n"
                       "  (:require [kimun.ops.envelope :as envelope]))\n\n"
                       "(defn run-command\n"
                       "  \"Executes Ring 4 command returning an `ops.envelope` map.\"\n"
                       "  [{:keys [fail?]}]\n"
                       "  (if fail?\n"
                       "    (envelope/failure :pkg/bad-input \"rejected invalid input\" {:pkg " (pr-str (str id)) "} 2)\n"
                       "    (envelope/ok " (pr-str (str id)) " {:data {:status \"ok\"}})))\n")
        sha (manifest/sha256-str entry-src)
        manifest-map (cond-> {:id id
                              :ring 4
                              :version "0.1.0"
                              :requires {'vocab/dcterms "1.0.0"}
                              :provides {:faces [id]}
                              :entry entry-path
                              :sha256 sha}
                       quarantine? (assoc :quarantine? true :retire-when retire-when))
        test-src (str "(ns " clj-ns "-test\n"
                      "  \"Envelope and quarantine contract test for Ring 4 package " id ".\"\n"
                      "  (:require [clojure.edn :as edn]\n"
                      "            [clojure.test :refer [deftest is]]\n"
                      "            [kimun.lib.pkg.contracts :as contracts]\n"
                      "            [" clj-ns " :as face]))\n\n"
                      "(deftest ring-4-contract-test\n"
                      "  (let [manifest (edn/read-string " (pr-str (pr-str manifest-map)) ")\n"
                      "        res (contracts/verify-ring4-face\n"
                      "             {:manifest manifest\n"
                      "              :ok-response (face/run-command {:fail? false})\n"
                      "              :error-response (face/run-command {:fail? true})})]\n"
                      "    (is (true? (:ok res)) (pr-str (:findings res)))))\n")]
    {:manifest manifest-map
     :files {"pkg.edn" (str (pr-str manifest-map) "\n")
             entry-path entry-src
             test-path test-src}}))

(defn scaffold-files
  "Generates the pure package file map `{rel-path content}` and parsed `:manifest`
   for `opts` (`:ring`, `:id`, optional `:prefix`, `:iri`, `:quarantine?`, `:retire-when`).
   Raises `:pkg/ring-zero-closed`, `:pkg/invalid-ring`, `:pkg/invalid-id`, or `:pkg/*`
   on invalid manifest options."
  [{:keys [ring id prefix iri quarantine? retire-when]}]
  (let [r (cond
            (integer? ring) (long ring)
            (string? ring) (try (Long/parseLong (str/trim ring)) (catch Exception _ nil))
            :else nil)]
    (when (= 0 r)
      (err/raise :pkg/ring-zero-closed "Ring 0 (canonical kernel) is closed to packages" {:ring 0}))
    (when-not (contains? manifest/valid-rings r)
      (err/raise :pkg/invalid-ring (str ":ring must be 1, 2, 3, or 4; got " (pr-str ring)) {:ring ring}))
    (when (and quarantine? (not= 4 r))
      (err/raise :pkg/quarantine-outside-ring-4
                 (str "`:quarantine? true` is only permitted in Ring 4, got Ring " r)
                 {:ring r}))
    (let [{:keys [id ns-part name-part clj-ns file-stem]} (normalize-pkg-id id)
          pfx (or prefix ns-part)
          eff-iri (or iri (str "urn:kimun:pkg:" ns-part ":" name-part ":"))
          ext (if (= 1 r) ".clj" ".cljc")
          entry-path (str "src/" file-stem ext)
          test-path (str "test/" file-stem "_test.cljc")
          built (case r
                  1 (ring1-sources {:id id :ns-part ns-part :name-part name-part
                                    :iri eff-iri :prefix pfx :clj-ns clj-ns
                                    :entry-path entry-path :test-path test-path})
                  2 (ring2-sources {:id id :clj-ns clj-ns
                                    :entry-path entry-path :test-path test-path})
                  3 (ring3-sources {:id id :clj-ns clj-ns
                                    :entry-path entry-path :test-path test-path})
                  4 (ring4-sources {:id id :clj-ns clj-ns
                                    :entry-path entry-path :test-path test-path
                                    :quarantine? (boolean quarantine?)
                                    :retire-when retire-when}))
          findings (manifest/validate-manifest (:manifest built))]
      (when (seq findings)
        (let [first-f (first findings)]
          (err/raise (:code first-f) (:message first-f) {:findings findings})))
      (assoc built :ring r :id id :entry entry-path :test test-path))))
