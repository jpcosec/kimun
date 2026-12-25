(ns kimun.package-contract.core-protocols-test
  "Tests the reusable Ring 0 service protocol conformance suites in
   `kimun.package-contract.core` for `ParserPort`, `WorkspaceIO`, `LanguageReader`,
   and `CapabilityProvider` (present and degraded/unavailable modes)."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.package-contract.core :as contracts]
            [kimun.contract.interface :as pc]
            [kimun.tree-sitter.interface :as ts]
            [kimun.versioned-write.interface.write :as write]))

(deftest parser-port-contract-present-and-unavailable
  (testing "real tree-sitter pod parser satisfies ParserPort contract"
    (let [parser (ts/make-parser)
          res (contracts/check-parser-port-contract parser {:lang :markdown :sample "# Hello\n"})]
      (is (true? (:ok res)) (pr-str res))
      (is (empty? (:failures res)))))
  (testing "unavailable ParserPort stub degrades explicitly"
    (let [stub (reify pc/ParserPort
                 (parser-available? [_] false)
                 (parser-version [_] nil)
                 (parse-source [_ _ _]
                   (throw (ex-info "parser unavailable" {:type :parser/unavailable})))
                 (query-source [_ _ _ _]
                   (throw (ex-info "parser unavailable" {:type :parser/unavailable}))))
          res (contracts/check-parser-port-contract stub)]
      (is (true? (:ok res)) (pr-str res))
      (is (false? (:available? res))))))

(deftest workspace-io-contract-with-minimal-impl
  (let [files (atom {"a.md" "hello\n"})
        ws (reify pc/WorkspaceIO
             (io-read-file [_ rel-path]
               (when-let [c (get @files rel-path)]
                 {:path rel-path :content c :content-hash (write/content-hash (.getBytes c "UTF-8"))}))
             (io-list-files [_ _] (vec (sort (keys @files))))
             (io-grep [_ _ _] {:matches [] :files-searched (count @files) :truncated false})
             (io-apply-edits! [_ _ _ _] {:ok true})
             (io-merge3 [_ base ours theirs]
               (let [bl (str/split-lines base)
                     ol (str/split-lines ours)
                     tl (str/split-lines theirs)
                     merged (map (fn [b o t]
                                   (cond (= o t) o
                                         (= b o) t
                                         (= b t) o
                                         :else ::conflict))
                                 bl ol tl)
                     conflict? (boolean (some #{::conflict} merged))]
                 (if conflict?
                   {:text nil :conflict? true :conflicts [:line-conflict]}
                   {:text (str (str/join "\n" merged) "\n") :conflict? false :conflicts []})))
             (io-record-write! [_ _ _] {:activity "act-1"})
             (io-revert! [_ _ _] {:reverted ["act-1"]}))
        res (contracts/check-workspace-io-contract ws {:read-path "a.md"})]
    (is (true? (:ok res)) (pr-str res))
    (is (empty? (:failures res)))))

(deftest language-reader-contract-with-minimal-impl
  (let [reader (reify pc/LanguageReader
                 (reader-id [_] :stub-md)
                 (reader-accepts? [_ path] (str/ends-with? (str path) ".md"))
                 (reader-doc [_ path text] {:path path :text text :sections [] :tables []})
                 (reader-parts [_ _ _] nil))
        res (contracts/check-language-reader-contract reader {:path "note.md" :sample "# Note\n"})]
    (is (true? (:ok res)) (pr-str res))
    (is (empty? (:failures res)))))

(deftest capability-provider-contract-with-minimal-impl
  (let [provider (reify pc/CapabilityProvider
                   (provider-capabilities [_]
                     [{:name "demo/ping"
                       :doc "Returns pong."
                       :read-only? true
                       :effect :read
                       :input-schema [:map]
                       :output-schema [:map [:ok :boolean]]}])
                   (invoke-capability [_ cap-name _ _]
                     (when (= cap-name "demo/ping")
                       {:ok true})))
        res (contracts/check-capability-provider-contract provider {:cap-name "demo/ping" :args {} :ctx {}})]
    (is (true? (:ok res)) (pr-str res))
    (is (empty? (:failures res)))))
