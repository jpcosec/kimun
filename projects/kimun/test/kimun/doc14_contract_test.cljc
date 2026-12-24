(ns kimun.doc14-contract-test
  "Contract checks for `docs/v2/14-juego-del-lenguaje.md`: its thematic
   structure, the principles P1-P15, the owner's D0 guards and the decisions
   that are still under review. It pins no retired mechanism."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]))

(defn- read-doc14
  "Read `docs/v2/14-juego-del-lenguaje.md` from the active working tree."
  []
  (slurp (str (fs/path (System/getProperty "user.dir") "docs" "v2" "14-juego-del-lenguaje.md"))))

(defn- section-slice
  "Return the substring starting at heading `h` up to the next `## ` heading (or EOF)."
  [doc heading]
  (when-let [idx (str/index-of doc heading)]
    (let [after (+ idx (count heading))
          next-h (str/index-of doc "\n## " after)]
      (if next-h
        (subs doc idx next-h)
        (subs doc idx)))))

(deftest doc14-thematic-structure-and-sections
  (let [doc (read-doc14)]
    (testing "the five thematic parts are present"
      (doseq [theme ["# Tema I —" "# Tema II —" "# Tema III —" "# Tema IV —" "# Tema V —"]]
        (is (str/includes? doc theme) (str "Missing theme header: " theme))))
    (testing "the numbered sections other docs cite are present"
      (doseq [n [1 2 3 4 5 6 7 8 9 11 12 13 14 15 16 18 19 21]
              :let [prefix (str "\n## " n ". ")]]
        (is (str/includes? doc prefix) (str "Missing section heading prefix: " prefix))))
    (testing "every §18 subpoint 1.-9. is preserved"
      (let [s18 (section-slice doc "## 18. ")]
        (is (some? s18))
        (doseq [k (range 1 10)]
          (is (re-find (re-pattern (str "(?m)^" k "\\. ")) s18)
              (str "Missing §18." k)))))))

(deftest doc14-principles-and-d0-guards
  (let [doc (read-doc14)]
    (testing "principles P1-P12 and P14-P15 are integrated in §1 (P13 was retired; numbers are not reused)"
      (let [s1 (section-slice doc "## 1. ")]
        (is (some? s1))
        (doseq [n (remove #{13} (range 1 16))]
          (is (re-find (re-pattern (str "\\*\\*P" n " —")) s1)
              (str "Missing P" n " in §1")))))
    (testing "the owner's directions stay intact; D0 is the council's contract, not a pending question"
      (doseq [phrase ["no es el hash ni su anclaje estructural en la topología"
                      "no aprueba CAS, UUID ni otra codificación"
                      "Autopoiesis y VSM aplican al sistema, no a la unidad"
                      "D0 no es una pregunta pendiente al dueño"
                      "D0: contrato S–M derivado"]]
        (is (str/includes? doc phrase) (str "Missing owner/D0 guard: " phrase)))
      (is (not (str/includes? doc "D0 ABIERTO")) "the obsolete block is gone"))))

(deftest doc14-keeps-the-decisions-under-review-marked
  (let [doc (read-doc14)
        s5 (section-slice doc "## 5. ")
        s12 (section-slice doc "## 12. ")]
    (is (str/includes? (section-slice doc "## 1. ") "sin idioma fijo ni"))
    (is (str/includes? (section-slice doc "## 7. ") "modelo **multilingüe**"))
    (is (str/includes? s5 "EN REVISIÓN (`D-G`"))
    (is (re-find #"(?m)^\| 31 \|.*EN REVISIÓN" s12))))
