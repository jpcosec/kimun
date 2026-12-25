(ns kimun.command.commands.pdf-test
  "The `kimun pdf` group over the pdf component's 2-page fixture: `blocks`
   extracts read-only, `ingest` writes `<name>.pdf.md` next to the PDF
   through the activity funnel and leaves the PDF byte-identical, a missing
   FILE is a usage error (exit 6)."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.test-util.interface :as ktu]
            [kimun.pdf.interface.extract :as pdfx]))

(def ^:private fixture "components/pdf/test/kimun/pdf/fixtures/minimal.pdf")

(defn- git! [dir & args]
  (let [r (apply process/process {:dir (str dir) :out :string :err :string} "git" args)
        {:keys [exit err]} @r]
    (is (zero? exit) (str "git " (str/join " " args) ": " err))))

(defn- project []
  (let [dir (ktu/temp-dir "kimun-pdf-cli-")]
    (git! dir "init" "-q")
    (git! dir "config" "user.email" "t@example.test")
    (git! dir "config" "user.name" "t")
    (fs/copy fixture (fs/path dir "doc.pdf"))
    dir))

(defn- run [dir & argv]
  (:envelope (command/run (vec argv) {} (str dir) test-sdk/base)))

(deftest pdf-blocks-is-read-only-and-pdf-ingest-writes-the-projection
  (if-not (pdfx/available?)
    (is true "extractor pod not available here; pdf assertions skipped")
    (let [dir (project)
          pdf (fs/path dir "doc.pdf")
          before (pdfx/blocks (str pdf))]
      (testing "blocks answers the extraction and writes nothing"
        (let [e (run dir "pdf" "blocks" "doc.pdf")]
          (is (true? (:ok e)) (pr-str e))
          (is (= "pdf blocks" (:command e)))
          (is (= 2 (get-in e [:data :pages])))
          (is (some #(str/includes? (:text %) "Kimun PDF Title") (get-in e [:data :blocks]))))
        (is (not (fs/exists? (fs/path dir "doc.pdf.md")))))
      (testing "ingest writes the projection through the funnel; the PDF is untouched"
        (let [e (run dir "pdf" "ingest" "doc.pdf")
              target (fs/path dir "doc.pdf.md")]
          (is (true? (:ok e)) (pr-str e))
          (is (= (str target) (get-in e [:data :projection])))
          (is (some? (get-in e [:data :activity])) "the write is a recorded activity")
          (is (fs/exists? target))
          (let [md (slurp (str target))]
            (is (str/includes? md "# Page 1"))
            (is (str/includes? md "# Page 2"))
            (is (str/includes? md "Second page body text."))))
        (is (= (:sha256 before) (:sha256 (pdfx/blocks (str pdf))))
            "the source PDF is byte-identical after ingest"))
      (testing "no FILE is a usage error"
        (let [e (run dir "pdf" "blocks")]
          (is (= 6 (:exit e)) (pr-str e))
          (is (= :cli/usage (keyword (get-in e [:error :type])))))))))
