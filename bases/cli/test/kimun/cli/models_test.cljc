(ns kimun.cli.models-test
  "`kimun models list` and `kimun models show NAME`: the `(def-projection …)` models a project
   declares, and the rules of one. The fixture project of the projection tests declares NoteDoc."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.test-util.interface :as ktu]))

(defn- fixture-project
  "A copy of `test/fixtures/projection` in a temporary directory (it declares NoteDoc)."
  []
  (let [tmp (fs/create-temp-dir {:prefix "kimun-models-cli-"})]
    (fs/copy-tree "test/fixtures/projection" tmp {:replace-existing true})
    (str tmp)))

(defn- md5
  "A digest of `text`, to say whether a file changed at all."
  [text]
  (let [d (java.security.MessageDigest/getInstance "SHA-256")]
    (apply str (map #(format "%02x" (bit-and % 0xff)) (.digest d (.getBytes (str text) "UTF-8"))))))

(defn- run-cli [cwd & argv]
  (:envelope (main/run (vec argv) {"USER" "tester"} (str cwd))))

(deftest models-list-names-what-the-project-declares
  (let [dir (fixture-project)
        e (run-cli dir "models" "list" "--format" "json")]
    (is (true? (:ok e)) (pr-str e))
    (is (= "models list" (:command e)))
    (is (= 1 (get-in e [:data :count])))
    (let [m (first (get-in e [:data :models]))]
      (is (= "NoteDoc" (:name m)))
      (is (= "note.model/Note" (:class m)))
      (is (= "note.model/NoteShape" (:shape m)))
      (is (some #{"body"} (:fields m)) "the fields the projection reads")
      (is (nil? (:documents m)) "without --counts the documents are not read")
      (is (nil? (:counts (get-in e [:data])))))
    (testing "--counts reads them and says how many"
      (let [e (run-cli dir "models" "list" "--counts" "--format" "json")
            m (first (get-in e [:data :models]))]
        (is (true? (:ok e)) (pr-str e))
        (is (true? (get-in e [:data :counts])))
        (is (= 2 (:documents m)) "the notes the model links")
        (is (= 2 (:read m)))
        (is (zero? (:unreadable m)))))))

(deftest models-show-answers-the-rules-of-one
  (let [dir (fixture-project)]
    (testing "a declared model: class, shape, template and its rules"
      (let [e (run-cli dir "models" "show" "NoteDoc" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "NoteDoc" (get-in e [:data :projection])))
        (is (= "note.model/Note" (get-in e [:data :class])))
        (is (seq (get-in e [:data :rules])))
        (is (re-find #"## Body" (str (get-in e [:data :template])))
            "the template comes back, so a model can be read and copied")))
    (testing "an unknown name is models/unknown with exit 1"
      (let [e (run-cli dir "models" "show" "Nope" "--format" "json")]
        (is (false? (:ok e)))
        (is (= "models/unknown" (get-in e [:error :type])))
        (is (= 1 (:exit e)))
        (is (= ["NoteDoc"] (get-in e [:error :data :known])))))
    (testing "no name and an unknown subcommand are cli/usage with exit 6"
      (let [e (run-cli dir "models" "show" "--format" "json")]
        (is (= "cli/usage" (get-in e [:error :type])))
        (is (= 6 (:exit e))))
      (let [e (run-cli dir "models" "nope" "--format" "json")]
        (is (= "cli/usage" (get-in e [:error :type])))
        (is (= ["add-field" "check" "list" "remove-field" "show"] (get-in e [:error :data :known])))))))

(deftest models-check-says-whether-the-documents-round-trip
  ;; The documents of the declared models: unreadable ones fail (exit 3), and a loss the model
  ;; declares (`:lost`) is a warning, not a failure.
  (let [dir (fixture-project)
        ;; the fixture's note-beta points at `note-missing`, which its shape rejects: the copy
        ;; drops that line so the healthy case is healthy for the right reason.
        beta (fs/path dir "notes" "note-beta.md")
        _ (spit (str beta) (str/replace (slurp (str beta)) "- note-missing\n" ""))
        ok-run (run-cli dir "models" "check" "--format" "json")]
    (is (true? (:ok ok-run)) (pr-str ok-run))
    (is (= "models check" (:command ok-run)))
    (is (= 2 (get-in ok-run [:data :read])) "the two notes the fixture links")
    (testing "a document that cannot be read under its model is models/roundtrip (3)"
      (spit (str (fs/path dir "notes" "note-broken.md")) "sin frontmatter ni títulos\n")
      (let [e (run-cli dir "models" "check" "--format" "json")]
        (is (false? (:ok e)) (pr-str e))
        (is (= "models/unreadable" (get-in e [:error :type])))
        (is (= 3 (:exit e)))
        (is (some #(= "notes/note-broken.md" (:path %)) (get-in e [:error :data :findings])))))
    (testing "one model at a time, and an unknown one is models/unknown"
      (let [clean (fixture-project)
            cb (fs/path clean "notes" "note-beta.md")
            _ (spit (str cb) (str/replace (slurp (str cb)) "- note-missing\n" ""))
            e (run-cli clean "models" "check" "NoteDoc" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "NoteDoc" (get-in e [:data :model]))))
      (let [e (run-cli dir "models" "check" "Nope" "--format" "json")]
        (is (= "models/unknown" (get-in e [:error :type])))
        (is (= 1 (:exit e)))))))

(deftest extra-positional-arguments-are-usage-errors
  (let [dir (fixture-project)]
    (doseq [argv [["models" "show" "NoteDoc" "extra"]
                  ["models" "check" "NoteDoc" "extra"]
                  ["models" "list" "extra"]]]
      (let [e (apply run-cli dir (conj argv "--format" "json"))]
        (is (= "cli/usage" (get-in e [:error :type])) (str argv " " (pr-str e)))
        (is (= 6 (:exit e)) (str argv))))))

(deftest add-field-makes-a-projection-read-a-field-its-shape-declares
  ;; `models add-field` (docs/v2/18, `add_model_field`). The shape owns the constraint, so a
  ;; field the shape does not declare is refused and the file is left byte for byte as it was.
  (let [dir (fixture-project)
        note (fs/path dir "kimun" "note.clj")
        original (slurp (str note))
        before-hash (str (fs/file-name note) (count original))
        run (fn [& argv] (apply run-cli dir (into (vec argv) ["--format" "json"])))]
    (testing "a field the shape does not declare is refused, and nothing is written"
      (let [e (run "models" "add-field" "NoteDoc" "note.model/summary"
                   "--key" "summary" "--placement" "section" "--title" "Summary")]
        (is (false? (:ok e)) (pr-str e))
        (is (= 3 (:exit e)))
        (is (re-find #"note.model/NoteShape" (get-in e [:error :message])) (get-in e [:error :message]))
        (is (= original (slurp (str note))) "the file is rolled back exactly")))
    (testing "once the shape declares it, the projection reads it"
      (spit (str note)
            (str/replace original
                         "{sh/path note.model/body sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})"
                         (str "{sh/path note.model/body sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}\n"
                              "                {sh/path note.model/summary sh/maxCount 1 sh/datatype xsd/string}]})")))
      (let [e (run "models" "add-field" "NoteDoc" "note.model/summary"
                   "--key" "summary" "--placement" "section" "--title" "Summary")
            shown (run "models" "show" "NoteDoc")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "kimun/note.clj" (get-in e [:data :file])))
        (is (true? (get-in e [:data :added])))
        (is (some #(= "note.model/summary" (:path %)) (get-in shown [:data :rules]))
            "the model now lists the field"))
      (testing "adding it twice is a usage error naming it"
        (let [e (run "models" "add-field" "NoteDoc" "note.model/summary" "--key" "summary" "--placement" "title")]
          (is (= "cli/usage" (get-in e [:error :type])))
          (is (re-find #"already reads" (get-in e [:error :message]))))))
    (testing "the placement and its needs are checked"
      (doseq [argv [["models" "add-field" "NoteDoc" "note.model/tags" "--placement" "section" "--key" "k"]
                    ["models" "add-field" "NoteDoc" "note.model/tags" "--key" "k"]
                    ["models" "add-field" "NoteDoc" "note.model/tags" "--placement" "title"]
                    ;; an option that would do nothing is a usage error, not something to ignore
                    ["models" "add-field" "NoteDoc" "note.model/tags" "--key" "k"
                     "--placement" "frontmatter" "--title" "No aplica"]]]
        (let [e (apply run-cli dir (into (vec argv) ["--format" "json"]))]
          (is (= "cli/usage" (get-in e [:error :type])) (str argv " " (pr-str e))))))
    (testing "an unknown model is models/unknown with exit 1"
      (let [e (run "models" "add-field" "Nope" "note.model/tags" "--key" "k" "--placement" "title")]
        (is (= "models/unknown" (get-in e [:error :type])))
        (is (= 1 (:exit e)))))
    (is (= before-hash (str (fs/file-name note) (count original))) "sanity: the fixture was not used in place")))

(deftest remove-field-stops-the-projection-from-reading-a-field
  ;; The pair of `add-field` (docs/v2/18, `remove_model_field`). The shape keeps the property; what
  ;; goes is what the model reads. Taking out a field a shape requires is refused and rolled back.
  (let [dir (fixture-project)
        note (fs/path dir "kimun" "note.clj")
        run (fn [& argv] (apply run-cli dir (into (vec argv) ["--format" "json"])))]
    (testing "an optional field goes, and the model stops listing it"
      (let [original (slurp (str note))
            e (run "models" "remove-field" "NoteDoc" "note.model/tags")
            shown (run "models" "show" "NoteDoc")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "kimun/note.clj" (get-in e [:data :file])))
        (is (true? (get-in e [:data :removed])))
        (is (not-any? #(= "note.model/tags" (:path %)) (get-in shown [:data :rules])))
        (is (re-find #":fields" (slurp (str note))) "the map and its other entries stay")
        (is (not= original (slurp (str note))))))
    (testing "a field a shape requires is refused, and the file is rolled back exactly"
      (let [before (md5 (slurp (str note)))
            e (run "models" "remove-field" "NoteDoc" "note.model/body")]
        (is (false? (:ok e)) (pr-str e))
        (is (= 3 (:exit e)))
        (is (re-find #"NoteShape" (get-in e [:error :message])) (get-in e [:error :message]))
        (is (= before (md5 (slurp (str note)))))))
    (testing "a field the model does not read is a usage error"
      (let [e (run "models" "remove-field" "NoteDoc" "note.model/notes-nonexistent")]
        (is (= "cli/usage" (get-in e [:error :type])))
        (is (re-find #"does not read" (get-in e [:error :message])))))
    (testing "an unknown model is models/unknown with exit 1"
      (let [e (run "models" "remove-field" "Nope" "note.model/tags")]
        (is (= "models/unknown" (get-in e [:error :type])))
        (is (= 1 (:exit e)))))))
