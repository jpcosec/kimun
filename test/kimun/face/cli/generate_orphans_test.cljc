(ns kimun.face.cli.generate-orphans-test
  "Tests orphan generated-file detection in `declare generate [--check]` across
   both git `HEAD` histories and `.kimun/generated-manifest.edn`."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [kimun.face.cli.main :as main]
            [kimun.test-util :as ktu]))

(def env {"USER" "tester"})

(defn- run [cwd & argv]
  (:envelope (main/run (vec argv) env (str cwd))))

(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)} "git" args)]
    (when-not (zero? (:exit r))
      (throw (ex-info (str "git failed: " (:err r)) {:args args})))))

(deftest detects-orphans-via-git-head-without-auto-deleting
  (let [dir (fs/real-path (ktu/temp-dir "kimun-orphan-git-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "views.clj"))
          "(ns p.views)\n(generated \"docs/keep.md\" (fn [_] \"# Keep\\n\"))\n(generated \"docs/drop.md\" (fn [_] \"# Drop\\n\"))\n")
    (git! dir "init" "-q")
    (git! dir "config" "user.email" "t@e")
    (git! dir "config" "user.name" "t")
    (is (true? (:ok (run dir "declare" "generate"))))
    (git! dir "add" "-A")
    (git! dir "commit" "-qm" "both generated")
    ;; Remove docs/drop.md recipe in working tree while keeping generated file on disk
    (spit (str (fs/path dir "kimun" "views.clj"))
          "(ns p.views)\n(generated \"docs/keep.md\" (fn [_] \"# Keep\\n\"))\n")
    (let [chk (run dir "declare" "generate" "--check")
          gen (run dir "declare" "generate")]
      (is (false? (:ok chk)))
      (is (= 3 (:exit chk)))
      (is (= "declare/generated-differs" (get-in chk [:error :type])))
      (is (= ["docs/drop.md"] (get-in chk [:error :data :orphans])))
      (is (true? (:ok gen)))
      (is (= ["docs/drop.md"] (get-in gen [:data :orphans])))
      (is (some #(= {:path "docs/drop.md" :status :orphan} (select-keys % [:path :status]))
                (get-in gen [:data :files])))
      (is (fs/regular-file? (fs/path dir "docs" "drop.md")) "orphans are never deleted automatically"))))

(deftest detects-orphans-via-manifest-when-store-exists-without-git
  (let [dir (fs/real-path (ktu/temp-dir "kimun-orphan-store-"))]
    (is (true? (:ok (run dir "stores" "init" "--name" "demo"))))
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "views.clj"))
          "(ns p.views)\n(generated \"out/a.md\" (fn [_] \"# A\\n\"))\n(generated \"out/b.md\" (fn [_] \"# B\\n\"))\n")
    (is (true? (:ok (run dir "declare" "generate"))))
    (let [mf (edn/read-string (slurp (str (fs/path dir ".kimun" "generated-manifest.edn"))))]
      (is (= ["out/a.md" "out/b.md"] (:generated mf))))
    (spit (str (fs/path dir "kimun" "views.clj"))
          "(ns p.views)\n(generated \"out/a.md\" (fn [_] \"# A\\n\"))\n")
    (let [chk (run dir "declare" "generate" "--check")]
      (is (= 3 (:exit chk)))
      (is (= ["out/b.md"] (get-in chk [:error :data :orphans])))
      (is (fs/regular-file? (fs/path dir "out" "b.md"))))))
