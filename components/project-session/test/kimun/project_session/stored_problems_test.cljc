(ns kimun.project-session.stored-problems-test
  "What is kept of documents with problems counts only for the state of the database it
   was written with."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-session.core :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(deftest the-rows-of-another-state-of-the-database-are-not-believed
  (let [tmp (str (ktu/temp-dir "kimun-stored-problems-"))
        note (str (fs/path tmp "notes" "a.md"))
        saved #(first (fs/glob (project-session/database-dir tmp) "problems-*"))
        opened (fn []
                 (project-session/with-project-session tmp {}
                   (fn [{:keys [session] :as info}]
                     {:mode (:engine-mode @(:state session))
                      :warned (count (project-session/warnings info))})))]
    (try
      (fs/create-dirs (fs/path tmp "kimun"))
      (fs/create-dirs (fs/path tmp "notes"))
      (spit (str (fs/path tmp "kimun" "notes.clj"))
            (str "(ns notes)\n(relation has-title \"Title.\" {:kind :datatype})\n"
                 "(reading (files \"notes/*.md\") (fn [doc] (has-title a (:path doc))))\n"))
      (spit note "---\nid: [mal\n---\n# A\n")
      (is (= {:mode :rebuild :warned 1} (opened)))
      (is (= {:mode :noop :warned 1} (opened)))
      (testing "as left by a process that died before writing it: rows of an older state"
        (let [file (str (saved))]
          (spit file (pr-str (assoc (edn/read-string (slurp file))
                                    :state {:merkle-root "older"} :reading [] :findings [])))
          (is (= {:mode :rebuild :warned 1} (opened)))
          (is (= {:mode :noop :warned 1} (opened)))))
      (testing "half a file"
        (spit (str (saved)) "{:state ")
        (is (= {:mode :rebuild :warned 1} (opened))))
      (is (= 1 (count (fs/list-dir (fs/path (project-session/database-dir tmp)) "problems-*")))
          "no temporary file is left")
      (finally (fs/delete-tree tmp)))))

(deftest a-document-only-a-reader-fails-on-is-warned-of
  (let [tmp (str (ktu/temp-dir "kimun-reader-problems-"))
        warned #(project-session/with-project-session tmp {:memory true}
                  (fn [info] (count (project-session/warnings info))))]
    (try
      (fs/create-dirs (fs/path tmp "kimun"))
      (fs/create-dirs (fs/path tmp "notes"))
      (spit (str (fs/path tmp "kimun" "notes.clj"))
            (str "(ns notes)\n(relation has-title \"Title.\" {:kind :datatype})\n"
                 "(reading (files \"notes/*.md\") (fn [doc] (has-title a (:path doc))))\n"))
      (spit (str (fs/path tmp "notes" "a.md")) "---\nid: [mal\n---\n# A\n")
      (is (= 1 (warned)))
      (finally (fs/delete-tree tmp)))))
