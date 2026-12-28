(ns kimun.service.bad-documents-test
  "A document that cannot be read or converted is said, and the rest of the project
   answers."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.core :as service]
            [kimun.service-link.interface :as link]
            [kimun.test-util.interface :as ktu]))

(def ^:private reading
  (str "(ns seen \"Titles.\" {:iri \"urn:seen:\" :how :declared :by \"test\"})\n"
       "(relation seen-title \"Title read from A.\" {:kind :datatype})\n"
       "(reading (files \"notes/*.md\")\n"
       "  (fn [doc]\n"
       "    (when-let [f (:front doc)]\n"
       "      (seen-title (symbol (get f \"id\")) (get f \"id\")))))\n"))

(defn- ask [socket req]
  (let [deadline (+ (System/currentTimeMillis) 30000)]
    (loop []
      (or (try (link/send-request (str socket) req)
               (catch Exception e
                 (when (< deadline (System/currentTimeMillis)) (throw e))))
          (do (Thread/sleep 20) (recur))))))

(defn- with-service
  "Calls `(f run)` with a service of `root` up, `run` answering the envelope of an argv."
  [root f]
  (let [rdir (ktu/temp-dir "kd-")
        socket (str (fs/path rdir "s"))
        running (future (service/serve-loop {:root (str root) :socket-path socket
                                             :lock-path (str (fs/path rdir "l"))
                                             :idle-ms 60000 :build "test"}))]
    (try
      (f (fn [& argv]
           (json/parse-string (:output (ask socket {:op "run" :cwd (str root) :env {} :argv (vec argv)}))
                              true)))
      (finally
        (ask socket {:op "stop"})
        (deref running 30000 :still-running)
        (fs/delete-tree rdir)))))

(defn- with-project [f]
  (let [root (ktu/temp-dir "kimun-bad-")]
    (try
      (fs/copy-tree "test/fixtures/projection" root)
      (spit (str (fs/path root "kimun" "seen.clj")) reading)
      (process/shell {:dir (str root)} "git init -q")
      (f root)
      (finally (fs/delete-tree root)))))

(def ^:private statuses
  "(count (q {:r 'note.model/status}))")

(def ^:private alpha "notes/note-alpha.md")
(def ^:private gamma "notes/note-gamma.md")

(defn- edit! [root rel from to]
  (let [file (str (fs/path root rel))]
    (spit file (str/replace (slurp file) from to))))

(defn- answers
  "The value of `eval` of `code`, checking that it is ok and what its warnings say."
  [run code documents]
  (let [env (run "eval" code)]
    (is (:ok env) (pr-str env))
    (if (zero? documents)
      (is (empty? (:warnings env)))
      (is (re-find (re-pattern (str "^" documents " documents? ha")) (str (first (:warnings env))))
          (pr-str (:warnings env))))
    (get-in env [:data :value])))

(defn- rows
  "`[path type field]` of every row `declare read` reports."
  [run]
  (let [env (run "declare" "read")]
    (is (:ok env) (pr-str env))
    (into (sorted-set)
          (map (juxt :path :type #(str (:field %))))
          (get-in env [:data :reading-errors]))))

(deftest a-value-that-does-not-fit-leaves-only-its-field-out
  (with-project
   (fn [root]
     (edit! root alpha "status: active" "status: inventado")
     (with-service root
       (fn [run]
         (is (= 1 (answers run statuses 1)) "the status of beta")
         (is (= #{[alpha "graph/bad-object-kind" "status"]} (rows run)))
         (let [env (run "fields" "get" "notes/note-beta.md" "status")]
           (is (:ok env) (pr-str env))
           (is (re-find #"^1 document has" (str (first (:warnings env)))) (pr-str env)))))
     (testing "from the database, nothing read again, the same is said"
       (with-service root
         (fn [run]
           (is (= 1 (answers run statuses 1)))
           (testing "a new bad value is refused, the right one fixes the note"
             (is (false? (:ok (run "fields" "set" alpha "status" "otro"))))
             (is (str/includes? (slurp (str (fs/path root alpha))) "status: inventado"))
             (is (:ok (run "fields" "set" alpha "status" "draft")))
             (is (= 2 (answers run statuses 0)))
             (is (= #{} (rows run)))))))
     (with-service root (fn [run] (is (= 2 (answers run statuses 0))))))))

(deftest broken-and-unreadable-documents-are-said
  (with-project
   (fn [root]
     (let [text (slurp (str (fs/path root alpha)))
           hidden (fs/path root gamma)]
       (spit (str (fs/path root "notes" "plain.md")) "# No frontmatter\n")
       (spit (str hidden) (str/replace text "note-alpha" "note-gamma"))
       (with-service root
         (fn [run]
           (is (= 3 (answers run statuses 0)) "no frontmatter is no error")
           (edit! root alpha "id: note-alpha" "id: [mal")
           (fs/set-posix-file-permissions hidden "---------")
           (is (= 1 (answers run statuses 2)))
           (let [found (rows run)]
             (is (contains? found [alpha "document/bad-frontmatter" ""]) (pr-str found))
             (is (contains? found [gamma "declare/unreadable" ""]) (pr-str found))
             (is (contains? found [gamma "projection/unreadable" ""]) (pr-str found)))
           (testing "check and doctor go on"
             (is (not= "cli/unexpected" (get-in (run "check") [:error :type])))
             (is (not= "cli/unexpected" (get-in (run "doctor") [:error :type]))))))
       (with-service root
         (fn [run]
           (is (= 1 (answers run statuses 2)) "kept with the database")
           (fs/set-posix-file-permissions hidden "rw-r--r--")
           (is (= 2 (answers run statuses 1)) "the permission back is seen")
           (spit (str (fs/path root alpha)) text)
           (is (= 3 (answers run statuses 0)))))))))
