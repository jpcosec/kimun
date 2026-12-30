(ns kimun.project-session.stored-readers-test
  "Every way a session is opened from the database leaves known what the declared readers
   read, without reading the documents that did not change; with nothing changed, without
   running the declarations."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-session.core :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(deftest what-a-declared-source-says-survives-opening-again
  ;; the stored database was compared with the files under the root only, so a folder
  ;; declared in `:sources` looked deleted and its facts went away without a word
  (let [tmp (str (ktu/temp-dir "kimun-stored-source-"))
        ext (str (ktu/temp-dir "kimun-stored-source-ext-"))
        note (str (fs/path ext "a.md"))
        opened (fn []
                 (project-session/with-project-session tmp {}
                   (fn [{:keys [session]}]
                     {:mode (:engine-mode @(:state session))
                      :said (mapv (comp :path :source)
                                  (filter #(= "observed" (name (:how % :none)))
                                          (:propositions (:db (session/snapshot session)))))})))]
    (try
      (fs/create-dirs (fs/path tmp "kimun"))
      (spit (str (fs/path tmp "kimun.include.edn"))
            (pr-str {:include/version 1 :models [] :documents [] :sources {"ext" ext}}))
      (spit (str (fs/path tmp "kimun" "notes.clj"))
            (str "(ns notes)\n(relation has-title \"Title.\" {:kind :datatype})\n"
                 "(reading (files \"@ext/*.md\") (fn [doc] (has-title a (:path doc))))\n"))
      (spit note "# A\n")
      (is (= {:mode :rebuild :said ["@ext/a.md"]} (opened)))
      (is (= {:mode :noop :said ["@ext/a.md"]} (opened)) "nothing changed")
      (spit note "# A, edited\n")
      (is (= {:mode :incremental-files :said ["@ext/a.md"]} (opened)))
      (fs/delete note)
      (is (= {:mode :incremental-files :said []} (opened)))
      (finally (fs/delete-tree tmp) (fs/delete-tree ext)))))

(deftest a-session-from-the-database-knows-its-readers
  (let [tmp (str (ktu/temp-dir "kimun-stored-readers-"))
        note (str (fs/path tmp "notes" "a.md"))
        opened (fn []
                 (project-session/with-project-session tmp {}
                   (fn [{:keys [session readers-cache]}]
                     (let [{:keys [patterns readers]} @readers-cache]
                       {:mode (:engine-mode @(:state session))
                        :patterns (or patterns (mapv :pattern readers))
                        :compiled (some? readers)}))))]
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
          (is (= {:mode mode :patterns ["notes/*.md"] :compiled (not= :noop mode)} (opened)))))
      (testing "a document deleted and nothing else to read"
        (fs/delete note)
        (is (= {:mode :incremental-files :patterns ["notes/*.md"] :compiled true} (opened))))
      (finally (fs/delete-tree tmp)))))
