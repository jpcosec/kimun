(ns kimun.sldb-v1.core-test
  "SLDB v1 ingest (docs/v2/12 `RS1`, owner 2026-12-12): kimun reads a v1 `.sldb` store without
   touching it. The fixture under `test/fixtures/v1-store/` is a trimmed sample of
   `SLDB_1/deskops/.sldb` shapes (envelope keys, `field_hashes`, `semantic_tags`, `provenance`)
   plus one case per loss reason, so the emit shape and the closed vocabulary are pinned here."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.sldb-v1.core :as ingest]))

(def fixture
  "The trimmed v1 store checked into the repo."
  "test/fixtures/v1-store")

(defn- result [] (ingest/ingest fixture))

(defn- doc [r id] (first (filter #(= id (:id %)) (:documents r))))
(defn- lost-for [r id] (filterv #(= id (:id %)) (:lost r)))

(deftest the-input-set-is-every-payload-under-core-documents
  (let [r (result)
        files (->> (fs/glob (fs/path fixture "core/documents") "**.yaml") (map fs/path) (sort-by str) vec)]
    (is (= 4 (count files)) "the fixture ships four payloads")
    (is (= (count files) (get-in r [:summary :input]))
        "every *.yaml is an input: nothing is skipped for being empty or unattributable")
    (testing "counts add up: each input is an emitted document or a document-level loss"
      (is (= (get-in r [:summary :input])
             (+ (get-in r [:summary :documents]) (get-in r [:summary :lost-documents])))))))

(deftest a-document-emits-the-one-record-shape
  (let [d (doc (result) "20261201-140437-unclear-fixture")]
    (is (= #{:id :model :path :fields :hashes} (set (keys d))))
    (is (= "InboxNoteDoc" (:model d)))
    (is (= "desk/inbox/20261201-140437-unclear-fixture.md" (:path d))
        "the payload's path is recorded as v1 wrote it, never resolved against a repo")
    (is (= "a8c198593fdbb31020c9eb8f84bbdcbc210310b87123618949136a6a58f43970"
           (get-in d [:hashes :source])))
    (is (= "e9c0f8536b219ffbbde8a8721a14d8d2139a8e8e256c8c197d37991eeb58cae5"
           (get-in d [:hashes :content])))
    (is (= #{"kind" "title" "body"} (set (keys (get-in d [:hashes :fields]))))
        "field_hashes come through as written")
    (testing "v1's own keys are lifted, not repeated as fields"
      (is (= {} (:fields d)) "this payload carries only envelope keys: it has no field values"))))

(deftest scalar-vector-and-flat-map-fields-are-emitted
  (let [d (doc (result) "20261201-140500-with-fields")]
    (is (= {"kind" "unclear" "status" "open" "count" 3
            "tags_list" ["alfa" "beta"]
            "meta" {"sender" "deskops" "target" "kimun"}}
           (:fields d))
        "scalars, vectors of scalars and flat maps; the nested list of maps is not a field")
    (is (not (contains? (:fields d) "attachments")) "a list of maps is not carried")))

(deftest a-field-v1-does-not-account-for-is-a-loss-not-a-guess
  (let [r (result)
        lost (lost-for r "20261201-140500-with-fields")]
    (is (= [:unknown-field :unsupported-field-type] (mapv :reason lost))
        "one entry per dropped field, in the fixed vocabulary")
    (is (every? #(= "desk/inbox/20261201-140500-with-fields.md" (:path %)) lost))
    (is (str/includes? (:detail (first lost)) "mystery")
        "the unaccounted key is named")
    (is (str/includes? (:detail (second lost)) "attachments")
        "the unsupported field is named")))

(deftest an-unattributable-model-is-a-document-loss-and-the-walk-continues
  (let [r (result)
        lost (lost-for r "20261201-140700-ghost")]
    (is (= 1 (count lost)))
    (is (= :unmappable-model (:reason (first lost))))
    (is (str/includes? (:detail (first lost)) "GhostDoc")
        "the model the store never declared is named")
    (is (some? (doc r "20261201-140437-unclear-fixture"))
        "a per-document loss never stops the ingest")))

(deftest an-empty-payload-is-a-missing-payload
  (let [lost (lost-for (result) "20261201-140600-empty")]
    (is (= [:missing-payload] (mapv :reason lost)))
    (is (str/includes? (:detail (first lost)) "20261201-140600-empty.yaml"))))

(deftest only-the-loss-vocabulary-is-used
  (let [r (result)]
    (is (every? #{:unmappable-model :unknown-field :missing-payload :unsupported-field-type}
                (map :reason (:lost r))))
    (is (= (count (:lost r)) (reduce + 0 (vals (get-in r [:summary :by-reason]))))
        "the summary counts every loss by reason")))

(deftest an-unreadable-store-is-the-only-hard-error
  (testing "no directory"
    (is (= :ingest/unreadable-store
           (:type (ex-data (try (ingest/ingest "test/fixtures/does-not-exist") nil
                               (catch clojure.lang.ExceptionInfo e e)))))))
  (testing "a directory without store.yaml"
    (let [dir (fs/create-temp-dir {:prefix "v1-nostore"})]
      (is (= :ingest/unreadable-store
             (:type (ex-data (try (ingest/ingest (str dir)) nil
                                 (catch clojure.lang.ExceptionInfo e e))))))))
  (testing "a store.yaml that is not a mapping"
    (let [dir (fs/create-temp-dir {:prefix "v1-badyaml"})]
      (spit (str (fs/path dir "store.yaml")) "- just\n- a list\n")
      (is (= :ingest/unreadable-store
             (:type (ex-data (try (ingest/ingest (str dir)) nil
                                 (catch clojure.lang.ExceptionInfo e e)))))))))

(deftest ingest-writes-nothing-under-the-store
  (let [before (->> (fs/glob (fs/path fixture) "**") (map str) sort vec)]
    (result)
    (is (= before (->> (fs/glob (fs/path fixture) "**") (map str) sort vec))
        "read-only: no file created, changed, moved or deleted")))
