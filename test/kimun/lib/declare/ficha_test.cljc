(ns kimun.lib.declare.ficha-test
  "Stage 4 of `plan-producto.md`: a ficha is a term with content and no anchor of its
   own; related to an anchored region through a declared relation it is found from both
   sides. Pins `propositions/about` and `about-path` over the declarations (no readers)."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.anchoring.interface.declared :as declared]
            [kimun.ports.interface.default :as host]
            [kimun.lib.declare.declare :as declare]
            [kimun.lib.declare.propositions :as props]
            [kimun.languages.interface.languages :as languages]
            [kimun.rdf.interface.turtle :as turtle]))

(def ^:private doc-text
  "# Visita\n\nLa enfermera vino.\n")

(def ^:private src
  "(ns fichas)

(relation about \"A is about B.\")
(relation title \"A is titled B.\")
(relation note \"A says B.\")

(title visita-ficha \"Visita de la enfermera\")
(note visita-ficha \"La enfermera vino.\")
(about (at \"doc.md\" [\"Visita\"]) visita-ficha)")

(defn- propositions []
  (vec (mapcat :propositions (declare/read-project host/host
                                                   [{:file "kimun/ficha.clj" :text src}]))))

(deftest a-ficha-is-a-term-with-content-and-no-anchor
  (let [ps (propositions)
        rows (:results (props/about ps "visita-ficha"))
        by-rel (fn [r] (filter #(= r (get-in % [:proposition :r])) rows))
        content (concat (by-rel "fichas/title") (by-rel "fichas/note"))
        linked (by-rel "fichas/about")]
    (is (= 3 (count rows)) "two content propositions and one relation to the region")
    (is (= 2 (count content)) "the content names the ficha")
    (testing "the ficha has no anchor of its own"
      (is (every? (fn [row]
                    (let [p (:proposition row)]
                      (not-any? #(and (map? %) (:anchor %)) [(:a p) (:b p)])))
                  content)))
    (testing "the relation carries the anchored region on the other side"
      (is (= 1 (count linked)))
      (let [p (:proposition (first linked))]
        (is (= :b (:side (first linked))))
        (is (= "fichas/about" (:r p)))
        (is (= {:term "visita-ficha"} (:b p)))
        (is (= "doc.md" (get-in p [:a :anchor :path])))))))

(deftest the-region-finds-the-ficha-and-the-anchor-resolves
  (let [ps (propositions)
        row (first (filter #(= :anchor (:via %))
                           (:results (props/about-path ps "doc.md"))))]
    (is (= {:term "visita-ficha"} (:other row))
        "asked from the file, the anchored proposition names the ficha")
    (testing "the region anchors on the heading, not on the ficha"
      (let [states (declared/states host/host ps
                                    {:read-now #(when (= % "doc.md") doc-text)
                                     :languages languages/default})
            heading (first states)
            res (turtle/resolved-anchors states {"doc.md" doc-text})]
        (is (= :resolved (:status heading)))
        (is (= [0 3] (:lines heading)))
        (is (= "# Visita\n\nLa enfermera vino.\n"
               (:exact (get res (:ref heading))))
            "the heading anchor resolves to the region's source lines")))))
