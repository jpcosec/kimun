(ns kimun.service.documents-test
  "What a warm service answers is what the files say now: documents a `(reading …)`
   reads, edited, created and deleted, whether its sessions were opened from the
   database or not."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.core :as service]
            [kimun.service-link.interface :as link]
            [kimun.test-util.interface :as ktu]))

(def ^:private declarations
  (str "(ns notes \"Notes.\" {:iri \"urn:notes:\" :how :declared :by \"test\"})\n"
       "(relation has-title \"Title of note A.\" {:kind :datatype})\n"
       "(reading (files \"notes/*.md\")\n"
       "  (fn [doc]\n"
       "    (when-let [f (:front doc)]\n"
       "      (has-title (symbol (get f \"id\")) (get f \"title\")))))\n"))

(def ^:private titles-query
  "(sort (map (fn [p] (str (:b p))) (q {:r 'notes/has-title})))")

(defn- ask
  "The answer of the service at `socket` to the request `req`, waiting for it to listen."
  [socket req]
  (let [deadline (+ (System/currentTimeMillis) 30000)]
    (loop []
      (or (try (link/send-request (str socket) req)
               (catch Exception e
                 (when (< deadline (System/currentTimeMillis)) (throw e))))
          (do (Thread/sleep 20) (recur))))))

(defn- command
  "The parsed envelope of `argv` run by the service at `socket` on `root`."
  [socket root argv]
  (let [ran (ask socket {:op "run" :cwd (str root) :env {} :argv (vec argv)})]
    (is (= 0 (:exit ran)) (str argv " " (:output ran)))
    (json/parse-string (:output ran) true)))

(defn- with-service
  "Calls `(f run)` with a service of `root` up, `run` answering the envelope of an argv,
   and stops it: the next one finds what this one left on disk."
  [root f]
  (let [rdir (ktu/temp-dir "kd-")
        socket (str (fs/path rdir "s"))
        running (future (service/serve-loop {:root (str root) :socket-path socket
                                             :lock-path (str (fs/path rdir "l"))
                                             :idle-ms 60000 :build "test"}))]
    (try
      (f (fn [& argv] (command socket root argv)))
      (finally
        (ask socket {:op "stop"})
        (deref running 30000 :still-running)
        (fs/delete-tree rdir)))))

(defn- note!
  "Writes note `id` titled `title`."
  [root id title]
  (spit (str (fs/path root "notes" (str id ".md")))
        (str "---\nid: " id "\ntitle: " title "\n---\n# " id "\n")))

(defn- with-project [f]
  (let [root (ktu/temp-dir "kimun-documents-")]
    (try
      (fs/create-dirs (fs/path root "kimun"))
      (fs/create-dirs (fs/path root "notes"))
      (spit (str (fs/path root "kimun" "notes.clj")) declarations)
      (note! root "a" "Alpha")
      (process/shell {:dir (str root)} "git init -q")
      (f root)
      (finally (fs/delete-tree root)))))

(defn- titles
  "The titles `eval` answers, with the options `flags`."
  [run & flags]
  (get-in (apply run "eval" titles-query flags) [:data :value]))

(defn- follows-the-documents
  "Edits, creates and deletes a note, checking that `answer` shows each."
  [root answer]
  (note! root "a" "Alpha edited")
  (is (= ["Alpha edited"] (answer)) "edited")
  (note! root "b" "Beta")
  (is (= ["Alpha edited" "Beta"] (answer)) "created")
  (fs/delete (fs/path root "notes" "b.md"))
  (is (= ["Alpha edited"] (answer)) "deleted")
  (note! root "a" "Alpha")
  (is (= ["Alpha"] (answer)) "back"))

(deftest a-session-from-the-database-follows-the-documents
  (with-project
   (fn [root]
     (with-service root (fn [run] (is (= ["Alpha"] (titles run)))))
     (testing "nothing changed since it was kept"
       (with-service root
         (fn [run]
           (is (= ["Alpha"] (titles run)))
           (follows-the-documents root #(titles run)))))
     (testing "a document changed since it was kept"
       (note! root "a" "Alpha while down")
       (with-service root
         (fn [run]
           (is (= ["Alpha while down"] (titles run)))
           (follows-the-documents root #(titles run)))))
     (testing "a declaration changed since it was kept"
       (spit (str (fs/path root "kimun" "more.clj")) "(ns more)\n")
       (with-service root
         (fn [run]
           (is (= ["Alpha"] (titles run)))
           (follows-the-documents root #(titles run))))))))

(deftest sessions-that-read-differently-do-not-hide-files-from-each-other
  (with-project
   (fn [root]
     (with-service root (fn [run] (titles run)))
     (with-service root
       (fn [run]
         (is (= ["Alpha"] (titles run)))
         (is (= ["Alpha"] (titles run "--memory")))
         (is (= [] (titles run "--no-reading")))
         (doseq [flags [[] ["--memory"]]]
           (follows-the-documents root #(apply titles run flags))
           ;; one that reads nothing opens and syncs between two edits
           (titles run "--no-reading")
           (follows-the-documents root #(apply titles run flags))))))))

(deftest a-session-that-reads-nothing-alone-does-not-freeze-declare-read
  (with-project
   (fn [root]
     (with-service root
       (fn [run]
         (let [read-titles (fn [] (sort (map :b (get-in (run "declare" "read") [:data :read-propositions]))))]
           (titles run "--no-reading")
           (is (= ["Alpha"] (read-titles)))
           (follows-the-documents root read-titles)))))))

(deftest a-session-that-reads-nothing-follows-the-declarations
  (with-project
   (fn [root]
     (with-service root
       (fn [run]
         (let [count-b (fn [] (get-in (run "eval" "(count (q {:r 'notes/has-title}))" "--no-reading") [:data :value]))]
           (is (= 0 (count-b)))
           (spit (str (fs/path root "kimun" "hand.clj"))
                 "(ns hand (:require [notes :refer [has-title]]))\n(has-title h \"By hand\")\n")
           (is (= 1 (count-b)))))))))

(deftest a-reading-declared-while-the-service-runs-is-followed
  (with-project
   (fn [root]
     (fs/create-dirs (fs/path root "extra"))
     (spit (str (fs/path root "extra" "x.md")) "---\nid: x\ntitle: Extra\n---\n")
     (with-service root (fn [run] (titles run)))
     (with-service root
       (fn [run]
         (is (= ["Alpha"] (titles run)))
         (run "declare" "add" "--to" "kimun/notes.clj"
              "(reading (files \"extra/*.md\") (fn [doc] (when-let [f (:front doc)] (has-title (symbol (get f \"id\")) (get f \"title\")))))")
         (is (= ["Alpha" "Extra"] (titles run)))
         (spit (str (fs/path root "extra" "x.md")) "---\nid: x\ntitle: Extra edited\n---\n")
         (is (= ["Alpha" "Extra edited"] (titles run))))))))
