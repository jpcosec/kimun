(ns kimun.cli.guia-wiki-test
  "docs/guia-wiki.md runs as written: its blocks are the project, and it answers what the guide says."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.service.in-process :as main]
            [kimun.surface.interface :as surface]
            [kimun.test-util.interface :as ktu]))

(def ^:private env {"USER" "tester" "KIMUN_AUTHOR" "Ana"})

(defn- run-cli [cwd & argv]
  (:envelope (host/call-with env (str cwd) #(main/run (vec argv) env (str cwd)))))

(defn- block-of
  "The first fenced block of `text` after the line that names `path` and ends in a colon."
  [text path]
  (let [tick (str (char 96))
        fence (str tick tick tick)
        after (second (str/split text (re-pattern (java.util.regex.Pattern/quote (str "\n" tick path tick ":\n"))) 2))
        body (second (str/split after (re-pattern (str fence "\\w+\n")) 2))]
    (first (str/split body (re-pattern fence) 2))))

(deftest the-guide-runs-as-written
  (let [guide (slurp "docs/guia-wiki.md")
        dir (ktu/temp-dir "kimun-guia-")
        rows (fn [view] (get-in (run-cli dir "eval" (str "(:rows (view-data \"" view "\"))")) [:data :value]))]
    (doseq [path ["wiki/riego.md" "wiki/tablero.md" "kimun/wiki.clj"]]
      (fs/create-dirs (fs/parent (fs/path dir path)))
      (spit (str (fs/path dir path)) (block-of guide path)))
    (testing "without the package the error says how to mount it"
      (is (str/includes? (get-in (run-cli dir "declare" "read") [:error :message]) "kimun.lock.edn")))
    (spit (str (fs/path dir "kimun.lock.edn"))
          (pr-str [{:id 'wiki/core :path (str (fs/absolutize "kimun/packages/wiki/core"))}]))
    (testing "the only clash is the affirmed against the denied of the same scope"
      (is (= [["term:riego.encendido" "term:tablero.encendido"]]
             (mapv (fn [[x _ y _]] [x y]) (rows "wiki-clashes")))))
    (testing "the only scope mix is the actual against the prototype"
      (is (= [["term:riego.encendido" "term:wiki.core/actual" "term:tablero.maqueta" "term:wiki.core/prototype"]]
             (mapv (fn [[x scx _ y scy _]] [x scx y scy]) (rows "wiki-scope-mixes")))))
    (is (= [] (vec (rows "wiki-missing"))))
    (testing "check finds nothing wrong (the rules need the Python of the engine: they may stay unchecked here)"
      (let [answer (run-cli dir "check")
            findings (get-in (or (:error answer) answer) [:data :findings])]
        (is (seq findings) (pr-str answer))
        (is (empty? (filter #(= :error (:severity %)) findings)) (pr-str findings))))))

(deftest the-help-leads-to-the-guide
  (is (str/includes? (surface/help ["start"]) "docs/guia-wiki.md")))
