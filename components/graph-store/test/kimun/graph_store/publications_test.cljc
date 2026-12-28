(ns kimun.graph-store.publications-test
  "The publications of a store: which there are, what the project said at one and what
   changed between two, told as statements and files."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.graph-store.core :as core]
            [kimun.graph-store.interface :as graph-store]
            [kimun.graph-store.publications :as publications]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.test-util.interface :as ktu]))

;; A service that two environments run, as two files say it: the README, one section
;; each, and the configuration of each. Every source gives the fact and who says it.

(def ^:private mode "despliegue/modo-de-autenticacion")

(defn- said
  "`db` with what `file` says of `context`: the service uses `modo`."
  [db context file locator modo]
  (let [fact {:op :assert :r mode :a 'api-de-pagos :b modo :context context
              :how :observed :by "reader" :source {:path file} :at {:file (str "kimun/" context ".clj") :line 1}}
        db (db/transact db host/host [fact])
        id (:id (first (filter #(and (= mode (:r %)) (= context (:context %)) (= {:term (str modo)} (:b %)))
                               (:propositions db))))]
    (db/transact db host/host
                 [{:op :assert :r "despliegue/dice" :a {:anchor {:path file :locator locator}} :b {:proposition id}
                   :context context :how :observed :by "reader" :source {:path file}
                   :at {:file (str "kimun/" context ".clj") :line 2}}])))

(defn- project
  "The db of the project when the README says `readme-qa` of QA and its configuration `config-qa`."
  [readme-qa config-qa]
  (-> (db/transact (db/empty-db) host/host
                   [{:op :def-relation :relation "modo-de-autenticacion" :context "despliegue" :doc "A se autentica con B"}
                    {:op :def-relation :relation "dice" :context "despliegue" :doc "A dice B"}
                    {:op :assert :r "despliegue/dice" :a 'nadie :b 'nada :context "despliegue"
                     :how :declared :at {:file "kimun/despliegue.clj" :line 9}}])
      (said "qa" "README.md" [["API" "QA"] {:type :paragraph :n 1}] readme-qa)
      (said "qa" "config/qa.yaml" [] config-qa)
      (said "produccion" "README.md" [["API" "Producción"] {:type :paragraph :n 1}] 'OAuth)
      (said "produccion" "config/produccion.yaml" [] 'OAuth)))

(def ^:private revisions
  "What each revision says, the commit it is and the mark of each file it has."
  [{:db (project 'OAuth 'OAuth) :head "e399e11aaaaaaaaa" :files {"README.md" "m1" "config/qa.yaml" "q1" "config/produccion.yaml" "p1"}}
   {:db (project 'OAuth 'SAML) :head "1223a84bbbbbbbbb" :files {"README.md" "m1" "config/qa.yaml" "q2" "config/produccion.yaml" "p1"}}
   {:db (project 'SAML 'SAML) :head "450986cccccccccc" :files {"README.md" "m2" "config/qa.yaml" "q2" "config/produccion.yaml" "p1"}}])

(defn- with-published
  "`(f store)` over a store where each of `revs` was published, in order."
  [revs f]
  (let [dir (str (ktu/temp-dir "kimun-publications-"))
        store (graph-store/open-store {:dir dir})]
    (try
      (doseq [{:keys [db head files]} revs]
        (graph-store/enqueue! store db {:full-sync? true
                                        :watermark {:head head :files files :merkle-root (pr-str files) :decl-fp "d"}})
        ;; each one written before the next is given
        (graph-store/publications store))
      (f store)
      (finally
        (graph-store/release-store! store)
        (fs/delete-tree dir)))))

(defn- qa [modo] (str "(" mode " api-de-pagos " modo ")"))

(defn- by-statement [statements]
  (into {} (map (juxt :statement identity)) statements))

(deftest the-publications-are-listed-in-order
  (with-published revisions
    (fn [store]
      (let [pubs (graph-store/publications store)]
        (is (= [1 2 3] (map :n pubs)))
        (is (= (map :head revisions) (map :commit pubs)))
        (is (every? #(re-matches #"\d{4}-\d\d-\d\dT.*Z" (:at %)) pubs))
        (is (= 3 (count (distinct (map :batch pubs)))))
        (is (= #{:n :at :commit :batch} (set (mapcat keys pubs))))))))

(deftest what-the-project-said-at-a-publication
  (with-published revisions
    (fn [store]
      (let [{:keys [publication statements contexts]} (graph-store/said-at store 2 {:context "qa"})
            told (by-statement statements)]
        (is (= 2 (:n publication)))
        (is (= "1223a84bbbbbbbbb" (:commit publication)))
        (testing "each mode with the file that said it"
          (is (= ["README.md"] (:sources (told (qa "OAuth")))))
          (is (= ["config/qa.yaml"] (:sources (told (qa "SAML")))))
          (is (= "qa" (:context (told (qa "OAuth")))))
          (is (= ["kimun/qa.clj:1"] (:declared-at (told (qa "OAuth"))))))
        (testing "a statement about another one writes it out, and the part of the file as a declaration does"
          (is (contains? told (str "(despliegue/dice (at \"README.md\" [\"API\" \"QA\"] {:type :paragraph, :n 1}) "
                                   (qa "OAuth") ")")))
          (is (contains? told (str "(despliegue/dice (at \"config/qa.yaml\") " (qa "SAML") ")"))))
        (is (= 4 (count statements)) "only those of the context asked for")
        (is (= {"despliegue" 1 "produccion" 3 "qa" 4} contexts) "the contexts count all there is"))
      (testing "the first one said one mode, from both files"
        (let [told (by-statement (:statements (graph-store/said-at store 1 {:context "qa"})))]
          (is (= ["README.md" "config/qa.yaml"] (:sources (told (qa "OAuth")))))
          (is (not (contains? told (qa "SAML"))))))
      (testing "about a name: a term, a relation with or without its context, or a file"
        (let [about #(set (map :statement (:statements (graph-store/said-at store 2 {:about % :context "qa"}))))]
          (is (= 2 (count (about "SAML"))) "the fact and who says it")
          (is (= 4 (count (about "api-de-pagos"))))
          (is (= 4 (count (about "modo-de-autenticacion"))))
          (is (= (about mode) (about "modo-de-autenticacion")))
          (is (= 2 (count (about "config/qa.yaml"))) "what names the file and what was read from it")
          (is (= #{} (about "Kerberos")))))
      (testing "with nothing asked for, what was read from the files"
        (let [{:keys [statements]} (graph-store/said-at store 3 {})]
          (is (= 6 (count statements)))
          (is (every? (comp seq :sources) statements))
          (is (not-any? #(str/includes? (:statement %) "nadie") statements)))))))

(deftest what-changed-between-two-publications
  (with-published revisions
    (fn [store]
      (testing "the configuration of QA changed: a mode appears, the other loses a file"
        (let [{:keys [from to files-changed declarations-changed appeared disappeared changed]}
              (graph-store/changes-between store 1 2 {})]
          (is (= [1 2] [(:n from) (:n to)]))
          (is (= "1223a84bbbbbbbbb" (:commit to)))
          (is (= ["config/qa.yaml"] files-changed))
          (is (false? declarations-changed))
          (is (= #{(qa "SAML") (str "(despliegue/dice (at \"config/qa.yaml\") " (qa "SAML") ")")}
                 (set (map :statement appeared))))
          (is (= ["config/qa.yaml"] (:sources ((by-statement appeared) (qa "SAML")))))
          (is (= [(str "(despliegue/dice (at \"config/qa.yaml\") " (qa "OAuth") ")")]
                 (map :statement disappeared)))
          (is (= [(qa "OAuth")] (map :statement changed)))
          (is (= {:sources ["README.md"] :sources-lost ["config/qa.yaml"] :context "qa"}
                 (select-keys (first changed) [:sources :sources-lost :sources-gained :context])))
          (is (not-any? #(= "produccion" (:context %)) (concat appeared disappeared changed))
              "the other environment did not change")))
      (testing "the README changed: a mode disappears, the other gains a file"
        (let [{:keys [files-changed appeared disappeared changed]} (graph-store/changes-between store 2 3 {})]
          (is (= ["README.md"] files-changed))
          (is (contains? (set (map :statement disappeared)) (qa "OAuth")))
          (is (not (contains? (set (map :statement appeared)) (qa "SAML"))) "it was already said")
          (is (= [(qa "SAML")] (map :statement changed)))
          (is (= ["README.md"] (:sources-gained (first changed))))
          (is (= ["README.md" "config/qa.yaml"] (:sources (first changed))))
          (is (not-any? #(= "produccion" (:context %)) (concat appeared disappeared changed)))))
      (testing "backwards, what appeared is what disappears"
        (let [there (graph-store/changes-between store 1 2 {})
              back (graph-store/changes-between store 2 1 {})]
          (is (= (set (map :statement (:appeared there))) (set (map :statement (:disappeared back)))))
          (is (= (set (map :statement (:disappeared there))) (set (map :statement (:appeared back)))))
          (is (= ["config/qa.yaml"] (:sources-gained (first (:changed back)))))))
      (testing "only what is asked for"
        (is (= {:appeared [] :disappeared [] :changed []}
               (select-keys (graph-store/changes-between store 1 3 {:context "produccion"})
                            [:appeared :disappeared :changed])))
        (let [gone (map :statement (:disappeared (graph-store/changes-between store 1 3 {:about "OAuth" :context "qa"})))]
          (is (= 3 (count gone)) "the fact and the two that said it")
          (is (= (qa "OAuth") (first gone)))))
      (testing "a publication against itself changed nothing"
        (is (= {:files-changed [] :appeared [] :disappeared [] :changed []}
               (select-keys (graph-store/changes-between store 2 2 {})
                            [:files-changed :appeared :disappeared :changed])))))))

(deftest the-changes-are-the-difference-between-the-two-as-they-were
  ;; what the history says was written between two publications is only where to look:
  ;; the answer is the same as comparing every proposition of one with the other
  (with-published revisions
    (fn [store]
      (let [found @#'core/found
            value-at @#'core/value-at
            db-of @#'core/db-of]
        (doseq [[a b] [[1 2] [2 3] [1 3] [3 1] [2 2]]]
          (testing (str a " to " b)
            (is (= (publications/changes (db-of (value-at store (found store a)))
                                         (db-of (value-at store (found store b)))
                                         nil {})
                   (select-keys (graph-store/changes-between store a b {})
                                [:appeared :disappeared :changed])))))))))

(deftest a-publication-is-named-by-its-number-its-batch-or-its-commit
  (with-published (conj revisions (assoc (first revisions) :head "450986cccccccccc"))
    (fn [store]
      (let [pubs (graph-store/publications store)
            n-of #(:n (:publication (graph-store/said-at store % {})))
            failure #(try (graph-store/said-at store % {}) nil
                          (catch clojure.lang.ExceptionInfo e e))]
        (is (= [1 2 3 4] (map n-of [1 "2" " 3 " 4])))
        (is (= 2 (n-of (:batch (second pubs)))))
        (is (= 2 (n-of (subs (:batch (second pubs)) 0 8))))
        (is (= 1 (n-of "e399e11")))
        (is (= 2 (n-of "1223A84")) "a commit is written in either case")
        (testing "a name nothing has says the ones there are"
          (doseq [unknown ["7" "0" "r2" "deadbeef" "" "e3"]]
            (let [e (failure unknown)]
              (is (= :publication/unknown (:type (ex-data e))) unknown)
              (is (= pubs (:publications (ex-data e))))
              (is (str/includes? (ex-message e) "4 publications: 1 (") unknown)
              (is (str/includes? (ex-message e) "commit 1223a84") unknown))))
        (testing "a commit two publications saw names neither"
          (let [e (failure "450986c")]
            (is (= :publication/ambiguous (:type (ex-data e))))
            (is (= [3 4] (map :n (:publications (ex-data e)))))))))))

(deftest a-database-without-publications-says-so
  (let [dir (str (ktu/temp-dir "kimun-publications-"))
        store (graph-store/open-store {:dir dir})]
    (try
      (is (= [] (graph-store/publications store)))
      (let [e (try (graph-store/said-at store 1 {}) nil (catch clojure.lang.ExceptionInfo e e))]
        (is (= :publication/unknown (:type (ex-data e))))
        (is (str/includes? (ex-message e) "no publication yet")))
      (finally
        (graph-store/release-store! store)
        (fs/delete-tree dir)))))

(defn- id-of
  "The id of the statement `text` among those of context QA at publication `n`."
  [store n text]
  (:id ((by-statement (:statements (graph-store/said-at store n {:context "qa"}))) text)))

(deftest since-when-a-statement-is-said
  (with-published (conj revisions (assoc (first revisions) :head "0000000dddddddd"))
    (fn [store]
      (let [saml (id-of store 3 (qa "SAML"))
            oauth (id-of store 1 (qa "OAuth"))
            readme-saml (id-of store 3 (str "(despliegue/dice (at \"README.md\" [\"API\" \"QA\"] {:type :paragraph, :n 1}) " (qa "SAML") ")"))
            config-saml (id-of store 3 (str "(despliegue/dice (at \"config/qa.yaml\") " (qa "SAML") ")"))
            never (apply str (repeat 64 "0"))
            h (graph-store/statement-history store [saml oauth readme-saml config-saml never])
            n-of (comp :n :publication)]
        (testing "one no publication said is absent"
          (is (= #{saml oauth readme-saml config-saml} (set (keys h)))))
        (testing "each backing statement since the publication that first said it"
          (is (= 3 (:n (:said-since (h readme-saml)))))
          (is (= "450986cccccccccc" (:commit (:said-since (h readme-saml)))))
          (is (= 2 (:n (:said-since (h config-saml)))))
          (is (= "1223a84bbbbbbbbb" (:commit (:said-since (h config-saml))))))
        (testing "one that stopped: the last that said it, the first that did not, and what it was read from"
          (let [{:keys [said-now said-since last-said stopped-at history statement context]} (h saml)]
            (is (false? said-now))
            (is (= (qa "SAML") statement))
            (is (= "qa" context))
            (is (= [2 3 4] (map :n [said-since last-said stopped-at])))
            (is (= [[2 true ["config/qa.yaml"]] [3 true ["README.md" "config/qa.yaml"]] [4 false nil]]
                   (map (juxt n-of :said :sources) history)))))
        (testing "one said again after it stopped: since the publication it came back at"
          (let [{:keys [said-now said-since history] :as o} (h oauth)]
            (is (true? said-now))
            (is (= 4 (:n said-since)))
            (is (not (contains? o :stopped-at)))
            (is (= [[1 true ["README.md" "config/qa.yaml"]] [2 true ["README.md"]] [3 false nil]
                    [4 true ["README.md" "config/qa.yaml"]]]
                   (map (juxt n-of :said :sources) history)))))
        (testing "asked one by one it is the same"
          (is (= (h oauth) (get (graph-store/statement-history store [oauth]) oauth))))
        (is (= {} (graph-store/statement-history store [])))
        (is (= {} (graph-store/statement-history store [never])))))))

(deftest the-history-of-a-statement-from-what-each-publication-said
  (let [pubs (mapv #(hash-map :n %) [1 2 3 4])
        st (fn [& sources] {:id "x" :statement "(r a b)" :context "c" :sources (vec sources)})]
    (is (nil? (publications/history pubs [nil nil nil nil])))
    (is (= {:id "x" :statement "(r a b)" :context "c" :said-now true :said-since {:n 2}
            :history [{:publication {:n 2} :said true :sources ["f"]}]}
           (publications/history pubs [nil (st "f") (st "f") (st "f")])))
    (is (= {:said-now false :said-since {:n 1} :last-said {:n 2} :stopped-at {:n 3}}
           (select-keys (publications/history pubs [(st "f") (st "f") nil nil])
                        [:said-now :said-since :last-said :stopped-at])))
    (testing "a file more or less is a step, and does not move since when it is said"
      (let [h (publications/history pubs [(st "f") (st "f" "g") (st "g") (st "g")])]
        (is (= {:n 1} (:said-since h)))
        (is (= [1 2 3] (map (comp :n :publication) (:history h))))))))
