(ns kimun.project-session.unstorable-test
  "A declaration or a reader that says a value the database could not read back."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is]]
            [kimun.project-session.core :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(defn- with-project
  "`(f root)` over a project holding the `files`, `{path text}`."
  [files f]
  (let [tmp (str (ktu/temp-dir "kimun-unstorable-"))]
    (try
      (doseq [[path text] files]
        (fs/create-dirs (fs/parent (fs/path tmp path)))
        (spit (str (fs/path tmp path)) text))
      (f tmp)
      (finally (fs/delete-tree tmp)))))

(defn- thrown-data [f]
  (try (f) nil
       (catch clojure.lang.ExceptionInfo e (ex-data e))))

(def ^:private relation "(ns mal \"prueba\")\n(relation nota \"x\")\n")

(deftest a-declaration-is-refused-with-its-file-and-line
  ;; a symbol that is a node becomes a term, a string; inside a spec it stays a symbol
  (doseq [value ["(nota \"cosa\" (keyword \"con espacio\"))"
                 "(def-type T {:kind :string :extra [(symbol \"con espacio\")]})"]]
    (with-project {"kimun/mal.clj" (str relation value "\n")}
      (fn [root]
        (let [d (thrown-data #(project-session/with-project-session root {:memory true} (fn [_] nil)))]
          (is (= :declare/unstorable-value (:type d)) value)
          (is (= ["kimun/mal.clj" 3] [(:file d) (:line d)]) value))))))

(deftest a-regex-in-a-spec-is-refused
  (with-project {"kimun/mal.clj" "(ns mal \"prueba\")\n(def-type T {:kind :string :extra #\"a+\"})\n"}
    (fn [root]
      (let [d (thrown-data #(project-session/with-project-session root {:memory true} (fn [_] nil)))]
        (is (= :declare/unstorable-value (:type d)))
        (is (= "#\"a+\"" (:value d)))))))

(deftest what-a-reader-emits-is-a-finding-of-its-document
  (with-project {"kimun/mal.clj" (str relation
                                      "(nota \"cosa\" \"bien\")\n"
                                      "(reading (files \"notes/*.md\")\n"
                                      "  (fn [doc] (nota (:path doc) (if (= \"notes/b.md\" (:path doc)) (keyword \"con espacio\") :ok))))\n")
                 "notes/a.md" "# A\n"
                 "notes/b.md" "# B\n"}
    (fn [root]
      (project-session/with-project-session root {:memory true}
        (fn [{:keys [session reading-errors]}]
          (is (= [["notes/b.md" :declare/unstorable-value]] (map (juxt :path :type) reading-errors)))
          (is (re-find #"kimun/mal.clj:\d+: the value :con espacio cannot be stored"
                       (str (:message (first reading-errors)))))
          (is (= #{"bien" :ok} (set (map :b (:propositions (:db (session/snapshot session))))))))))))
