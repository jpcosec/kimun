(ns kimun.shacl.core-test
  "Tests for `kimun.shacl.core`, `def-type` -> SHACL projection, direct
   `(sh/NodeShape ...)` syntax, SDK `(validate-shapes)`, `:shacl` in
   `(check-types)`/`(type-report)`, and `:before-write` `:reject` hook using
   `(shape-violations ctx shape-name)`."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-session.interface :as project-session]
            [kimun.project-writer.interface.sdk :as project-writer-sdk]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.shacl.interface.sdk :as shacl-sdk]
            [kimun.test-util.interface :as ktu]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [project-writer-sdk/group shacl-sdk/group] []))

(deftest def-type-and-direct-nodeshape-validate-with-pyshacl
  (let [dir (ktu/temp-dir "kimun-shapes-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "docs/good.md")) "# Good Task\n\nDetailed description here.\n")
    (spit (str (fs/path dir "docs/short.md")) "tiny")
    (spit (str (fs/path dir "kimun/shapes.clj"))
          (str "(ns demo.shapes\n"
               "  (:require [vocab.sh :as sh]))\n"
               "(def-type GoodTask {:kind :markdown :non-blank? true :min-length 10})\n"
               "(type-of (at \"docs/good.md\") GoodTask)\n"
               "(type-of (at \"docs/short.md\") GoodTask)\n"
               "(sh/NodeShape DirectDocShape\n"
               "  {sh/targetClass DirectDoc\n"
               "   sh/property [{sh/path kimun/text sh/minCount 1 sh/pattern \"^# \"}]})\n"
               "(type-of (at \"docs/good.md\") DirectDoc)\n"
               "(type-of (at \"docs/short.md\") DirectDoc)\n"))
    (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
      (try
        (testing "validate-shapes reports pyshacl ValidationResult findings with Kimun refs"
          (let [res (:value (session/eval! s "(validate-shapes)"))
                by-shape (group-by :source-shape (:results res))]
            (is (str/starts-with? (str (:engine res)) "pyshacl "))
            (is (false? (:conforms res)))
            (is (= #{"GoodTask.shape" "DirectDocShape"} (set (keys by-shape))))
            (doseq [r (:results res)]
              (is (= "sh:ValidationResult" (:type r)))
              (is (= "at:docs/short.md" (:focus r)))
              (is (= "kimun:text" (:path r)))
              (is (= "sh:Violation" (:severity r)))
              (is (str/starts-with? (str (:constraint r)) "sh:")))))

        (testing "(validate-shapes shape-name) filters to the requested shape"
          (let [r1 (:value (session/eval! s "(validate-shapes \"DirectDocShape\")"))]
            (is (false? (:conforms r1)))
            (is (= ["DirectDocShape"] (mapv :source-shape (:results r1))))))

        (testing "check-types and type-report keep existing keys and include :shacl"
          (let [ct (:value (session/eval! s "(check-types)"))
                tr (:value (session/eval! s "(type-report)"))]
            (is (contains? ct :ok?))
            (is (contains? ct :shacl))
            (is (false? (get-in ct [:shacl :conforms])))
            (is (contains? (:validation tr) :shacl))))

        (testing "fixing the violating file makes validate-shapes conform"
          (spit (str (fs/path dir "docs/short.md")) "# Fixed Task\n\nNow long enough to pass.\n")
          (let [res (:value (session/eval! s "(validate-shapes)"))]
            (is (true? (:conforms res)))
            (is (= [] (:results res)))))
        (finally
          (session/close! s))))))

(deftest shape-violations-hook-rejects-write-while-absence-of-hook-permits
  (let [dir (ktu/temp-dir "kimun-shape-hook-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "docs/task.md")) "# Initial Task Spec\n")
    (spit (str (fs/path dir "kimun/task_shape.clj"))
          (str "(ns demo.task\n"
               "  (:require [vocab.sh :as sh]))\n"
               "(def-type TaskShape {:kind :markdown :non-blank? true :min-length 12})\n"
               "(type-of (at \"docs/task.md\") TaskShape)\n"))

    (testing "without a :reject hook, SHACL shapes never block writes"
      (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
        (try
          (session/eval! s "(write-file! \"docs/task.md\" \"bad\")")
          (is (= "bad" (slurp (str (fs/path dir "docs/task.md")))))
          (is (false? (:conforms (:value (session/eval! s "(validate-shapes \"TaskShape\")")))))
          (finally (session/close! s)))))

    (testing "with an adopted :before-write :reject hook calling shape-violations, invalid write fails"
      (spit (str (fs/path dir "docs/task.md")) "# Initial Task Spec\n")
      (spit (str (fs/path dir "kimun/task_guard.clj"))
            (str "(ns demo.guard)\n"
                 "(def-hook guard-task-shape\n"
                 "  \"Reject writes violating TaskShape.\"\n"
                 "  {:on #{:before-write}\n"
                 "   :effect :reject\n"
                 "   :scope :calculate\n"
                 "   :run (fn [ctx]\n"
                 "          (when-let [v (seq (shape-violations ctx \"TaskShape\"))]\n"
                 "            {:reject (str (count v) \" violaciones\")}))})\n"))
      (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
        (try
          (let [err (try (session/eval! s "(write-file! \"docs/task.md\" \"bad\")") nil
                         (catch clojure.lang.ExceptionInfo e (ex-data e)))]
            (is (= :action/rejected (:type err)))
            (is (= "1 violaciones" (:reason err)))
            (is (= "# Initial Task Spec\n" (slurp (str (fs/path dir "docs/task.md"))))))
          (session/eval! s "(write-file! \"docs/task.md\" \"# Valid Long Task Spec\\n\")")
          (is (= "# Valid Long Task Spec\n" (slurp (str (fs/path dir "docs/task.md")))))
          (finally (session/close! s)))))))

(deftest a-failing-sh-node-reports-only-the-outer-shape
  (let [dir (ktu/temp-dir "kimun-shapes-node-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun/pieces.clj"))
          (str "(ns demo.pieces\n"
               "  (:require [vocab.owl :as owl] [vocab.sh :as sh]))\n"
               "(relation depends-on \"Depends on\" {:kind :object})\n"
               "(sh/NodeShape PieceNotDeprecated\n"
               "  {sh/not {sh/property [{sh/path owl/deprecated sh/hasValue true}]}})\n"
               "(sh/NodeShape NoDependencyOnADeprecatedPiece\n"
               "  {sh/targetSubjectsOf depends-on\n"
               "   sh/property [{sh/path depends-on sh/node PieceNotDeprecated}]})\n"
               "(depends-on piece-backend piece-legacy)\n"
               "(owl/deprecated piece-legacy true)\n"))
    (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
      (try
        (let [res (:value (session/eval! s "(validate-shapes)"))]
          (is (false? (:conforms res)))
          (is (= [["piece-backend" "piece-legacy" "NoDependencyOnADeprecatedPiece"]]
                 (mapv (juxt :focus :value :source-shape) (:results res)))))
        (finally (session/close! s))))))

(deftest a-files-pattern-with-a-class-is-judged-file-by-file
  (let [dir (ktu/temp-dir "kimun-shapes-pattern-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "docs/good.md")) "# Good\n\nDetailed description here.\n")
    (spit (str (fs/path dir "docs/short.md")) "tiny")
    (spit (str (fs/path dir "kimun/shapes.clj"))
          (str "(ns demo.shapes\n"
               "  (:require [vocab.rdf :as rdf] [vocab.sh :as sh]))\n"
               "(relation nombre \"Name\" {:kind :datatype})\n"
               "(def-type LongDoc {:kind :markdown :min-length 10})\n"
               "(def-type DocsGlob {:kind :files :pattern \"^docs/\"})\n"
               "(isa (files \"docs/*.md\") LongDoc)\n"
               "(isa (files \"docs/s*.md\") DocsGlob)\n"
               "(sh/NodeShape Named {sh/targetClass Named sh/property [{sh/path nombre sh/minCount 1}]})\n"
               "(rdf/type (files \"docs/g*.md\") Named)\n"))
    (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
      (try
        (testing "the files that match are judged, the pattern never, and it stays declared"
          (is (= #{"at:docs/short.md" "at:docs/good.md"}
                 (set (map :focus (:results (:value (session/eval! s "(validate-shapes)")))))))
          (is (= ["at:docs/good.md"]
                 (mapv :focus (:results (:value (session/eval! s "(validate-shapes \"Named\")"))))))
          (is (= #{["at:docs/short.md" "LongDoc"]}
                 (into #{} (comp (remove :valid?) (map (fn [r] [(str "at:" (get-in r [:target :anchor :path])) (last (re-seq #"\w+" (:type r)))])))
                       (:results (:value (session/eval! s "(check-types)")))))
              "check-types agrees; a type of patterns still describes the pattern")
          (is (= #{{:files "docs/*.md"} {:files "docs/g*.md"} {:files "docs/s*.md"}}
                 (into #{} (comp (map :a) (filter :files)) (:propositions (:db (session/snapshot s)))))))
        (finally (session/close! s))))))

(deftest validate-shapes-reads-only-the-standing-propositions
  ;; Advancing a state writes a proposition that :replaces the previous one, which
  ;; stays declared (principle 7): only the new one counts for sh:maxCount.
  (let [dir (ktu/temp-dir "kimun-shapes-standing-")
        file (str (fs/path dir "kimun/domain.clj"))
        base (str "(ns demo.domain\n"
                  "  (:require [vocab.sh :as sh]))\n"
                  "(relation estado \"State\" {:kind :object})\n"
                  "(sh/NodeShape OneState\n"
                  "  {sh/targetSubjectsOf estado\n"
                  "   sh/property [{sh/path estado sh/maxCount 1}]})\n"
                  "(estado op-ok por-implementar)\n")
        in-session (fn [f]
                     (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
                       (try (f s) (finally (session/close! s)))))]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit file base)
    (let [old (in-session (fn [s]
                            (->> (:propositions (:db (session/snapshot s)))
                                 (filter #(= {:term "por-implementar"} (:b %)))
                                 first :id)))]
      (is (string? old))
      (testing "two standing values violate maxCount"
        (spit file (str base "(estado op-ok implementado)\n"))
        (is (= ["op-ok"] (in-session #(mapv :focus (:results (:value (session/eval! % "(validate-shapes)"))))))))
      (testing "a replaced value does not count"
        (spit file (str base "^{:reason \"implement\" :replaces " (pr-str old) "}\n(estado op-ok implementado)\n"))
        (is (= {:conforms true :results []}
               (in-session #(select-keys (:value (session/eval! % "(validate-shapes)")) [:conforms :results]))))))))

(deftest logical-constraints-and-paths-take-rdf-lists-of-anonymous-shapes
  (let [focuses (fn [shape]
                  (let [dir (ktu/temp-dir "kimun-shapes-lists-")]
                    (fs/create-dirs (fs/path dir "kimun"))
                    (spit (str (fs/path dir "kimun/domain.clj"))
                          (str "(ns demo.domain\n"
                               "  (:require [vocab.rdf :as rdf] [vocab.sh :as sh]))\n"
                               "(relation nombre \"Name\" {:kind :datatype})\n"
                               "(relation codigo \"Code\" {:kind :datatype})\n"
                               "(relation apoda \"Nicknames\" {:kind :object})\n"
                               "(rdf/type nada Cosa)\n"
                               "(rdf/type uno Cosa)\n(codigo uno \"c1\")\n"
                               "(rdf/type ambos Cosa)\n(codigo ambos \"c2\")\n(nombre ambos \"n2\")\n"
                               "(apoda ana nada)\n"
                               "(sh/NodeShape S {sh/targetClass Cosa " shape "})\n"))
                    (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
                      (try (set (map :focus (:results (:value (session/eval! s "(validate-shapes)")))))
                           (finally (session/close! s))))))
        two "[{sh/property [{sh/path nombre sh/minCount 1}]} {sh/property [{sh/path codigo sh/minCount 1}]}]"]
    (is (= #{"nada"} (focuses (str "sh/or " two))) "one of them is enough")
    (is (= #{"nada" "uno"} (focuses (str "sh/and " two))) "both are needed")
    (is (= #{"nada" "ambos"} (focuses (str "sh/xone " two))) "exactly one")
    (testing "a list of terms and maps: an alternative path with an inverse one"
      (is (= #{"uno"}
             (focuses "sh/property [{sh/path {sh/alternativePath [nombre {sh/inversePath apoda}]} sh/minCount 1}]"))
          "ambos has a name and nada is nicknamed by ana"))))
