(ns kimun.service.lent-sessions-test
  "The commands that only read borrow a warm session of the service: what they answer is what
   the files say now, whatever changed them, and nothing a user evaluates reaches it."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.core :as service]
            [kimun.project-session.interface :as project-session]
            [kimun.service-link.interface :as link]
            [kimun.test-util.interface :as ktu]))

(defn- ask
  "The answer of the service at `socket` to the request `req`, waiting for it to listen."
  [socket req]
  (let [deadline (+ (System/currentTimeMillis) 30000)]
    (loop []
      (or (try (link/send-request (str socket) req)
               (catch Exception e
                 (when (< deadline (System/currentTimeMillis)) (throw e))))
          (do (Thread/sleep 20) (recur))))))

(defn- with-service
  "Calls `(f run)` over a copy of the projection fixture, a git repository, with a service of it
   up; `run` answers the envelope of an argv."
  [f]
  (let [root (ktu/temp-dir "kimun-lent-")
        rdir (ktu/temp-dir "kl-")
        socket (str (fs/path rdir "s"))]
    (fs/copy-tree "test/fixtures/projection" root {:replace-existing true})
    (process/shell {:dir (str root)} "git init -q -b main")
    (let [running (future (service/serve-loop {:root (str root) :socket-path socket
                                               :lock-path (str (fs/path rdir "l"))
                                               :idle-ms 60000 :build "test"}))
          run (fn [& argv]
                (json/parse-string
                 (:output (ask socket {:op "run" :cwd (str root) :env {"USER" "tester"} :argv (vec argv)}))
                 true))]
      (try
        (f root run)
        (finally
          (ask socket {:op "stop"})
          (deref running 30000 :still-running)
          (fs/delete-tree rdir)
          (fs/delete-tree root))))))

(defn- git! [root & args]
  (apply process/shell {:dir (str root)} "git" "-c" "user.name=t" "-c" "user.email=t@t" args))

(defn- edit! [root rel from to]
  (let [f (str (fs/path root rel))]
    (spit f (str/replace (slurp f) from to))))

(defn- linked
  "How many documents the model links, as `models list --counts` says."
  [run]
  (get-in (run "models" "list" "--counts") [:data :models 0 :documents]))

(defn- literals
  "The nodes of the graph of the session that hold `text`."
  [run text]
  (get-in (run "graph" "find" text) [:data :count]))

(deftest a-borrowed-session-follows-the-documents
  (with-service
   (fn [root run]
     (is (= 1 (literals run "First note content")))
     (testing "an edited document"
       (edit! root "notes/note-alpha.md" "First note content." "Second note content.")
       (is (= 1 (literals run "Second note content")))
       (is (= 0 (literals run "First note content")))
       (is (= "2" (str (get-in (run "fields" "get" "notes/note-alpha.md" "priority") [:data :value])))))
     (testing "a new one, a renamed one and a deleted one"
       (is (= 2 (linked run)))
       (spit (str (fs/path root "notes" "note-gamma.md"))
             "---\nid: note-gamma\nstatus: draft\n---\n\n# Gamma\n\n## Body\n\nThird.\n")
       (is (= 3 (linked run)))
       (fs/move (fs/path root "notes" "note-gamma.md") (fs/path root "notes" "note-delta.md"))
       (is (= 3 (linked run)))
       (is (true? (:ok (run "fields" "get" "notes/note-delta.md" "status"))))
       (is (= "docs/missing" (get-in (run "fields" "get" "notes/note-gamma.md" "status") [:error :type])))
       (fs/delete (fs/path root "notes" "note-delta.md"))
       (is (= 2 (linked run))))
     (testing "another branch"
       (git! root "add" "-A")
       (git! root "commit" "-q" "-m" "one")
       (git! root "checkout" "-q" "-b" "other")
       (edit! root "notes/note-alpha.md" "Second note content." "Content of the other branch.")
       (git! root "commit" "-q" "-am" "two")
       (is (= 1 (literals run "other branch")))
       (git! root "checkout" "-q" "main")
       (is (= 0 (literals run "other branch")))
       (is (= 1 (literals run "Second note content")))))))

(deftest a-borrowed-session-follows-the-declarations
  (with-service
   (fn [root run]
     (let [decls (str (fs/path root "kimun" "note.clj"))
           hand (str (fs/path root "kimun" "hand.clj"))
           written #(literals run "Written by hand")
           added #(literals run "Added by the service")]
       (is (= 0 (written)))
       (spit hand "(ns hand (:require [note.model :refer [body]]))\n(body by-hand \"Written by hand\")\n")
       (is (= 1 (written)))
       (testing "added and removed through the service"
         (is (true? (get-in (run "declare" "add" "--to" "kimun/hand.clj" "(body by-hand \"Added by the service\")")
                            [:data :added])))
         (is (= 1 (added)))
         (is (true? (get-in (run "declare" "remove" "--to" "kimun/hand.clj" "(body by-hand \"Added by the service\")")
                            [:data :removed])))
         (is (= 0 (added))))
       (testing "a broken one is an error, not the answer from before"
         (let [good (slurp decls)]
           (spit decls (str good "\n(oops"))
           (is (false? (:ok (run "graph" "data"))))
           (spit decls good)
           (is (= 1 (written)))))
       (fs/delete hand)
       (is (= 0 (written)) "a deleted declaration file")))))

(deftest what-a-user-evaluates-does-not-reach-the-borrowed-session
  (with-service
   (fn [_ run]
     (is (= 2 (linked run)))
     (is (true? (:ok (run "eval" "(def projections (fn [] []))" "--memory" "--read-only"))))
     (is (= 2 (linked run))))))

(deftest writes-and-reads-at-once-leave-the-session-whole
  (with-service
   (fn [_ run]
     (let [priority #(str (get-in (run "fields" "get" "notes/note-alpha.md" "priority") [:data :value]))
           writers (future (doseq [n (range 3 7)]
                             (is (true? (:ok (run "fields" "set" "notes/note-alpha.md" "priority" (str n)))))))
           readers (doall (for [_ (range 4)]
                            (future (vec (repeatedly 4 #(vector (linked run) (priority)))))))]
       @writers
       (doseq [[documents p] (mapcat deref readers)]
         (is (= 2 documents))
         (is (contains? #{"2" "3" "4" "5" "6"} p)))
       (is (= "6" (priority)))
       (is (<= 1 (literals run "lit:6")) "the graph has what was written last")
       (is (= 0 (literals run "lit:2")) "and not what it replaced")))))

(defn- follows-git-ignoring
  "Ignores `notes/note-beta.md` with `line` in the ignore file `rel` and takes the line out again,
   checking that a borrowed command and `eval` answer without it and with it."
  [root run rel line]
  (let [f (fs/path root rel)
        before (if (fs/exists? f) (slurp (str f)) "")
        bodies #(get-in (run "eval" "(count (q {:r 'note.model/body}))") [:data :value])]
    (is (= [2 2] [(linked run) (bodies)]) (str rel " before"))
    (fs/create-dirs (fs/parent f))
    (spit (str f) (str before line "\n"))
    (is (= [1 1] [(linked run) (bodies)]) (str rel " ignores it"))
    (spit (str f) before)
    (is (= [2 2] [(linked run) (bodies)]) (str rel " no longer does"))))

(deftest what-git-ignores-leaves-the-answer
  (with-service
   (fn [root run]
     ;; directories git ignores, with ignore files of their own, must not make sessions resync
     (spit (str (fs/path root ".gitignore")) "vendor/\n")
     (doseq [[rel text] [["vendor/.gitignore" "x\n"] ["vendor/a/b.txt" "b\n"]
                         ["tools/venv/.gitignore" "*\n"] ["tools/venv/lib/.gitignore" "y\n"]]]
       (fs/create-dirs (fs/parent (fs/path root rel)))
       (spit (str (fs/path root rel)) text))
     (follows-git-ignoring root run ".gitignore" "notes/note-beta.md")
     (follows-git-ignoring root run "notes/.gitignore" "note-beta.md")
     (follows-git-ignoring root run ".git/info/exclude" "notes/note-beta.md")
     (testing "requests with nothing changed open and sync nothing"
       (run "models" "list" "--counts")
       (run "eval" "1")
       (let [syncs (atom 0)
             open project-session/open-project-session
             apply! project-session/apply-incremental-files!]
         (with-redefs [project-session/open-project-session (fn [& args] (swap! syncs inc) (apply open args))
                       project-session/apply-incremental-files! (fn [& args] (swap! syncs inc) (apply apply! args))]
           (dotimes [_ 2]
             (is (= 2 (linked run)))
             (run "eval" "1")))
         (is (zero? @syncs)))))))
