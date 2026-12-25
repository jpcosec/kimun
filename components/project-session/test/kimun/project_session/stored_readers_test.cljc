(ns kimun.project-session.stored-readers-test
  "Every way a session is opened from the database leaves the declared readers known,
   without reading the documents that did not change."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-session.core :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(deftest a-session-from-the-database-knows-its-readers
  (let [tmp (str (ktu/temp-dir "kimun-stored-readers-"))
        note (str (fs/path tmp "notes" "a.md"))
        opened (fn []
                 (project-session/with-project-session tmp {}
                   (fn [{:keys [session readers-cache]}]
                     {:mode (:engine-mode @(:state session))
                      :readers (mapv :pattern (:readers @readers-cache))})))]
    (try
      (fs/create-dirs (fs/path tmp "kimun"))
      (fs/create-dirs (fs/path tmp "notes"))
      (spit (str (fs/path tmp "kimun" "notes.clj"))
            (str "(ns notes)\n(relation has-title \"Title.\" {:kind :datatype})\n"
                 "(reading (files \"notes/*.md\") (fn [doc] (has-title a (:path doc))))\n"))
      (spit note "# A\n")
      (doseq [[step mode] [["first" :rebuild] ["unchanged" :noop] ["edited" :incremental-files]]]
        (testing step
          (when (= :incremental-files mode) (spit note "# A, edited\n"))
          (is (= {:mode mode :readers ["notes/*.md"]} (opened)))))
      (testing "a document deleted and nothing else to read"
        (fs/delete note)
        (is (= {:mode :incremental-files :readers ["notes/*.md"]} (opened))))
      (finally (fs/delete-tree tmp)))))
