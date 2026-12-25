(ns kimun.pdf.extract-test
  "The pdf component over the committed 2-page fixture (uncompressed
   Helvetica, generated once and kept as bytes): blocks carry page, bbox,
   kind and text; the projection names the source hash and keeps the pages."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.pdf.extract :as extract]))

(def ^:private fixture "components/pdf/test/kimun/pdf/fixtures/minimal.pdf")

(deftest blocks-carry-page-bbox-kind-and-text
  (if-not (extract/available?)
    (is true "extractor pod not available here; extraction assertions skipped")
    (let [res (extract/blocks fixture)
          texts (mapv :text (:blocks res))]
      (is (= 2 (:pages res)))
      (is (re-matches #"[0-9a-f]{64}" (:sha256 res)))
      (is (<= 3 (count texts)))
      (is (some #(str/includes? % "Kimun PDF Title") texts))
      (when (= :pymupdf (:backend res))
        (is (= :heading (:kind (first (filter #(str/includes? (:text %) "Kimun PDF Title")
                                              (:blocks res)))))
            "with PyMuPDF the 20pt title is a heading; pdftotext fallback reports paragraphs"))
      (is (some #(str/includes? % "provenance") texts))
      (is (some #(str/includes? % "Second page body text") texts))
      (testing "every block is anchored to its page with a numeric bbox"
        (doseq [b (:blocks res)]
          (is (#{1 2} (:page b)))
          (is (= 4 (count (:bbox b))))
          (is (every? number? (:bbox b)))
          (is (contains? #{:paragraph :heading} (:kind b)))
          (is (not (str/blank? (:text b)))))))))

(deftest projection-md-keeps-pages-and-names-the-source
  (if-not (extract/available?)
    (is true "extractor pod not available here; projection assertions skipped")
    (let [md (extract/projection-md (extract/blocks fixture))]
      (is (str/includes? md "kimun:pdf-projection"))
      (is (str/includes? md "# Page 1"))
      (is (str/includes? md "# Page 2"))
      (is (str/includes? md "Second page body text.")))))

(deftest missing-file-is-typed
  (is (= :pdf/not-found
         (try (extract/blocks "components/pdf/test/kimun/pdf/fixtures/nope.pdf")
              (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))))
