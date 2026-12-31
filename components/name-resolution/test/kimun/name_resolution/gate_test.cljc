(ns kimun.name-resolution.gate-test
  "Unit tests for `kimun.name-resolution.gate/scan-canon-usage`: a canonical name
   (`title`, `subject`, ...) used as a local parameter or binding does not count
   as a use of `vocab.canon`; a free use still does."
  (:require [babashka.fs :as fs]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [kimun.name-resolution.gate :as gate]
            [kimun.name-resolution.resolve :as resolve]))

(defn- uses? [text] (:uses-canon? (gate/scan-canon-usage text)))

(deftest local-bindings-are-not-canon-uses
  (testing "function parameters, destructuring and let/for bindings"
    (is (false? (uses? "(defn f [title subject] (str title subject))")))
    (is (false? (uses? "(defn- f [{:keys [title]}] title)")))
    (is (false? (uses? "(fn [{:strs [label] :as comment}] [label comment])")))
    (is (false? (uses? "(let [title 1 [subject & more] [2 3]] (+ title subject))")))
    (is (false? (uses? "(for [creator [1 2] :let [label (inc creator)] :when label] label)")))
    (is (false? (uses? "(if-let [title (first [1])] title nil)")))
    (is (false? (uses? "(letfn [(title [x] x)] (title 1))")))
    (is (false? (uses? "(as-> 1 subject (inc subject))"))))
  (testing "a free canonical name is still a use"
    (is (true? (uses? "(title doc \"Kimun\")")))
    (is (true? (uses? "(defn f [x] (subject x))")))
    (is (true? (uses? "(let [x title] x)")))
    (is (true? (uses? "(if-let [x 1] x title)"))
        "the else branch does not see the if-let binding")
    (is (true? (uses? "(defn f [{:keys [x] :or {x title}}] x)"))
        "an :or default is evaluated outside the binding"))
  (testing "a local def shadows the canonical name"
    (is (false? (uses? "(defn title [x] x) (title 1)")))
    (is (false? (uses? "(defn- subject [x] x) (subject 1)")))))

(deftest sources-edn-is-read-once-and-a-change-on-disk-is-seen
  (let [dir (fs/create-dir (fs/path (System/getProperty "java.io.tmpdir")
                                    (str "gate-src-" (System/nanoTime))))
        f (fs/file dir "sources.edn")
        url (io/as-url f)]
    (try
      (spit f (pr-str '{rdf "http://www.w3.org/1999/02/22-rdf-syntax-ns#"}))
      (with-redefs [io/resource (fn [path] (when (= "kimun/vocab/sources.edn" path) url))]
        (reset! @#'gate/sources-edn-cache nil)
        (let [first (gate/vocab-sources)]
          (is (= '{rdf "http://www.w3.org/1999/02/22-rdf-syntax-ns#"} first))
          (testing "while the file does not change it is read once"
            (is (identical? first (gate/vocab-sources)))
            (is (= {"vocab.rdf" "rdf"} (resolve/load-default-prefixes)))
            (is (= #{"rdf"} (gate/vocab-prefixes-set))))
          (testing "a change on disk is seen by the next call"
            (spit f (pr-str '{rdf "urn:x" skos "urn:y"}))
            (.setLastModified f (+ (.lastModified f) 5000))
            (is (= '{rdf "urn:x" skos "urn:y"} (gate/vocab-sources)))
            (is (= #{"rdf" "skos"} (gate/vocab-prefixes-set)))
            (is (= {"vocab.rdf" "rdf" "vocab.skos" "skos"}
                   (resolve/load-default-prefixes))))))
      (finally
        (reset! @#'gate/sources-edn-cache nil)
        (fs/delete-tree dir)))))
