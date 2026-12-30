(ns kimun.project-files.grep-test
  "Tests of the SDK `grep` (kimun.project-files.grep): regex vs literal, ignore-case,
   context at the file edges, kimun globs, gitignore and binary skipping over a
   real git project, :limit/:truncated, empty results and the typed usage
   error on a bad regex; plus its presence in the SDK catalog."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-files.grep :as grep]
            [kimun.project-files.interface.sdk :as files-sdk]))

(defn- err-of
  "Runs `f`, returning the ex-data of the ExceptionInfo it raises (or ::no-error)."
  [f]
  (try (f) ::no-error
       (catch clojure.lang.ExceptionInfo e {:type (:type (ex-data e)) :data (ex-data e) :msg (ex-message e)})))

(def ^:private docs
  [{:path "b.txt" :text "Alpha beta\nsecond line\nBETA again\nlast Beta\n"}
   {:path "a.md" :text "# Title\nneedle here\ntail\n"}
   {:path "sub/c.txt" :text "no match in this one\n"}])

(deftest regex-by-default-and-deterministic-order
  (let [res (grep/search-docs docs "beta|needle" {:ignore-case true})]
    (is (= [["a.md" 2] ["b.txt" 1] ["b.txt" 3] ["b.txt" 4]]
           (mapv (juxt :path :line) (:matches res)))
        "path, then line, whatever the input order")
    (is (false? (:truncated res)))
    (is (= 3 (:files-searched res)))
    (let [m (first (filter #(= "b.txt" (:path %)) (:matches res)))]
      (is (= 7 (:column m)) "1-based column of the first match in the line")
      (is (= "Alpha beta" (:text m))))))

(deftest literal-is-not-a-regex
  (let [docs* [{:path "a.txt" :text "a.c literal\naXc regex bait\n"}]
        lit (grep/search-docs docs* "a.c" {:literal true})
        rx (grep/search-docs docs* "a.c" {})]
    (is (= [1] (mapv :line (:matches lit))) "literal: only the dotted line")
    (is (= [1 2] (mapv :line (:matches rx))) "regex: . matches any character")))

(deftest ignore-case-off-by-default
  (is (= 1 (count (:matches (grep/search-docs docs "BETA" {})))) "case-sensitive: only line 3")
  (is (= 3 (count (:matches (grep/search-docs docs "BETA" {:ignore-case true})))))
  (is (= 3 (count (:matches (grep/search-docs docs "beta" {:ignore-case true})))))
  (is (= 3 (count (:matches (grep/search-docs docs "beta" {:literal true :ignore-case true}))))))

(deftest context-clips-at-the-file-edges
  (let [res (grep/search-docs docs "needle" {:context 5})
        m (first (:matches res))]
    (is (= ["# Title"] (:before m)) "no lines before the first line")
    (is (= ["tail"] (:after m)) "no lines after the last line"))
  (let [m (first (:matches (grep/search-docs docs "last" {:context 2})))]
    (is (= ["second line" "BETA again"] (:before m)))
    (is (= [] (:after m))))
  (let [m (first (:matches (grep/search-docs docs "Alpha" {:context 1})))]
    (is (= [] (:before m)))
    (is (= ["second line"] (:after m))))
  (let [m (first (:matches (grep/search-docs docs "Alpha" {})))]
    (is (= [] (:before m)) "no :context means empty before/after")
    (is (= [] (:after m)))))

(deftest glob-filtering-uses-kimun-glob-syntax
  (is (= ["a.md"] (mapv :path (:matches (grep/search-docs docs "needle" {:glob "*.md"}))))
      "a bare * stays in one segment")
  (is (= 1 (:files-searched (grep/search-docs docs "beta" {:glob "*.txt"})))
      "only b.txt is searched: * does not cross into sub/")
  (let [res (grep/search-docs docs "e" {:glob ["**/*.txt" "*.md"]})]
    (is (= 3 (:files-searched res)) "several globs are a union")
    (is (seq (:matches res))))
  (let [res (grep/search-docs docs "match" {:glob "sub/*.txt"})]
    (is (= [["sub/c.txt" 1]] (mapv (juxt :path :line) (:matches res))))
    (is (= 1 (:files-searched res)))))

(deftest limit-truncates-and-says-so
  (let [res (grep/search-docs docs "beta" {:ignore-case true :limit 2})]
    (is (= 2 (count (:matches res))))
    (is (true? (:truncated res))))
  (let [res (grep/search-docs docs "beta" {:ignore-case true :limit 3})]
    (is (= 3 (count (:matches res))))
    (is (false? (:truncated res)) "all matches fit: not truncated")))

(deftest empty-result-is-an-answer-not-an-error
  (let [res (grep/search-docs docs "zzz-absent" {})]
    (is (= {:matches [] :files-searched 3 :truncated false} res))))

(deftest binary-documents-are-skipped-not-searched
  (let [bin-docs (conj docs {:path "bin.dat"
                             :bytes (.getBytes (str "needle\u0000hidden") "UTF-8")})
        res (grep/search-docs bin-docs "needle" {})]
    (is (= ["a.md"] (mapv :path (:matches res))) "the NUL-bearing file never matches")
    (is (= 3 (:files-searched res)) "binary files do not count as searched"))
  (let [res (grep/search-docs [{:path "bin.dat" :bytes (.getBytes "plain text needle" "UTF-8")}] "needle" {})]
    (is (= 1 (count (:matches res))) "ordinary bytes are text")))

(deftest bad-input-is-a-typed-usage-error
  (doseq [[label f] [["bad regex" #(grep/search-docs docs "(" {})]
                     ["blank pattern" #(grep/search-docs docs "  " {})]
                     ["non-string pattern" #(grep/search-docs docs 42 {})]
                     ["zero limit" #(grep/search-docs docs "x" {:limit 0})]
                     ["negative context" #(grep/search-docs docs "x" {:context -1})]
                     ["blank glob" #(grep/search-docs docs "x" {:glob ""})]
                     ["non-boolean literal" #(grep/search-docs docs "x" {:literal "yes"})]]]
    (let [e (err-of f)]
      (is (= :cli/usage (:type e)) label)
      (is (not= ::no-error (:type e)) label))))

;; ------------------------------------------------------------ over a project

(defn- git!
  "Runs git `args` in `dir`, asserting success."
  [dir & args]
  (let [r (apply process/process {:dir (str dir) :out :string :err :string} "git" args)
        {:keys [exit err]} @r]
    (is (zero? exit) (str "git " (str/join " " args) ": " err))))

(defn- sample-project
  "A temp git project: a tracked-ish text file, an untracked one, a gitignored
   one and a binary one, all holding the needle."
  []
  (let [dir (fs/create-temp-dir {:prefix "kimun-grep-"})]
    (git! dir "init" "-q")
    (spit (str (fs/path dir ".gitignore")) "ignored.txt\n")
    (fs/create-dirs (fs/path dir "src"))
    (spit (str (fs/path dir "src" "a.clj")) "(ns a)\n;; the needle here\n")
    (spit (str (fs/path dir "notes.md")) "a needle in prose\n")
    (spit (str (fs/path dir "ignored.txt")) "needle in an ignored file\n")
    (fs/write-bytes (fs/path dir "blob.bin")
                    (.getBytes (str "needle\u0000\u0001 binary") "UTF-8"))
    dir))

(deftest grep-project-honors-gitignore-and-skips-binary
  (let [dir (sample-project)]
    (try
      (let [res (grep/grep-project (str dir) "needle" {})]
        (is (= [["notes.md" 1] ["src/a.clj" 2]]
               (mapv (juxt :path :line) (:matches res)))
            "untracked non-ignored files are searched, in path order")
        (is (not-any? #{"ignored.txt" "blob.bin"} (map :path (:matches res)))
            "gitignored and binary files are skipped")
        (is (= 3 (:files-searched res))
            ".gitignore itself, notes.md and src/a.clj are the searched text files")
        (is (false? (:truncated res))))
      (let [res (grep/grep-project (str dir) "needle" {:glob "src/**"})]
        (is (= ["src/a.clj"] (mapv :path (:matches res))))
        (is (= 1 (:files-searched res))))
      (finally (fs/delete-tree dir)))))

(deftest grep-answers-where-it-searched-and-what-it-left-out
  (let [dir (sample-project)]
    (try
      (let [res (grep/grep-project (str dir) "needle" {})]
        (is (= (str dir) (:root res)))
        (is (= [] (:globs res)) "no --glob: no globs applied")
        (is (= {} (:sources res)) "no :sources declared")
        (is (= {:by-glob 0 :binary 1} (:skipped res))
            "every listed file matched; blob.bin is the only binary, skipped with reason")
        (is (= :not-searched (:git-ignored res))
            "git-ignored files are not in the list: said as not looked at, not counted")
        (is (= 3 (:files-searched res)) "the old fields are unchanged"))
      (let [res (grep/grep-project (str dir) "needle" {:glob "*.md"})]
        (is (= ["*.md"] (:globs res)))
        (is (= {:by-glob 3 :binary 0} (:skipped res))
            "three listed files did not match the glob; no binary among the matching")
        (is (= 1 (:files-searched res))))
      (finally (fs/delete-tree dir)))))

(deftest grep-names-the-included-source-folders
  (let [root (str (fs/create-temp-dir {:prefix "kimun-grep-scope-"}))
        ext (str (fs/create-temp-dir {:prefix "kimun-grep-scope-ext-"}))]
    (try
      (spit (str (fs/path root "kimun.include.edn"))
            (pr-str {:include/version 1 :models [] :documents []
                     :sources {"ext" ext "gone" "/no/such/dir"}}))
      (spit (str (fs/path ext "a.md")) "needle\n")
      (let [res (grep/grep-project root "needle" {})]
        (is (= {"ext" ext} (:sources res))
            "the declared source folders that exist, by name and declared path; the missing one is not included"))
      (finally (fs/delete-tree root) (fs/delete-tree ext)))))

(deftest grep-is-in-the-sdk-catalog
  (let [entry (first (filter #(= "grep" (:name %)) (:catalog files-sdk/group)))]
    (is (some? entry))
    (is (true? (:read-only entry)))
    (is (str/includes? (:signature entry) "grep"))))

(deftest grep-reads-the-files-of-a-declared-source
  ;; they were in the file list and opened under the root, so none was ever searched
  (let [root (str (fs/create-temp-dir {:prefix "kimun-grep-source-"}))
        ext (str (fs/create-temp-dir {:prefix "kimun-grep-source-ext-"}))]
    (try
      (spit (str (fs/path root "kimun.include.edn"))
            (pr-str {:include/version 1 :models [] :documents [] :sources {"ext" ext}}))
      (spit (str (fs/path ext "a.md")) "before\nneedle\nafter\n")
      (doseq [engine [:clojure :auto]]
        (is (= [{:path "@ext/a.md" :line 2 :column 1 :text "needle" :before ["before"] :after ["after"]}]
               (:matches (grep/grep-project root "needle" {:engine engine :context 1 :glob "@ext/**"})))
            (str engine)))
      (finally (fs/delete-tree root) (fs/delete-tree ext)))))
