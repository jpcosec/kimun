(ns kimun.declaration.forms-test
  "`(clojure-forms text)` in the vocabulary of a declaration file (docs/v2/drafts/diseno-leer.md):
   the top-level forms of a Clojure source as data, with their lines and metadata, or the
   error with its line when the file does not read. The minimum case of legos
   (rama lector-declarado, runs/medidas/2026-12-30-lector/caso) read through a declared
   reader: envuelta, metodo and link-to come out, interno is known private, the docstring of
   con-meta is read; a broken file gives its error and does not affect the others."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.declaration.core :as declare]))

(def ^:private forms-fn @#'kimun.declaration.core/forms-fn)

(def ^:private caso-a
  "The minimum case of legos (codigo/a.clj)."
  (str "(ns caso.a \"Un caso.\")\n"
       "\n"
       "(def ^:private interno 1)\n"
       "\n"
       "(def ^{:doc \"con metadata\"} con-meta 2)\n"
       "\n"
       "(when true\n"
       "  (defn envuelta \"Definida dentro de una forma.\" [] interno))\n"
       "\n"
       "(defprotocol P\n"
       "  (metodo [_] \"Metodo de protocolo.\"))\n"
       "\n"
       "(defmacro defelem [n & cuerpo]\n"
       "  `(defn ~n ~@cuerpo))\n"
       "\n"
       "(defelem link-to \"Definida por una macro del proyecto.\" [url] [:a {:href url}])\n"
       "\n"
       "(defn usa [xs] (map #(inc %) xs))\n"))

(deftest top-level-forms-come-with-lines-and-metadata
  (let [{:keys [forms]} (forms-fn (str "(ns a \"doc ns\")\n"
                                        "\n"
                                        "(def ^:private x \"d\" 1)\n"
                                        "\n"
                                        "^:foo (def ^{:doc \"m\"} y\n"
                                        "  \"dy\"\n"
                                        "  2)\n"))]
    (is (= 3 (count forms)))
    (is (= [[0 1] [2 3] [4 7]] (mapv :lines forms)) "0-based half-open, same as the :lines of :code")
    (is (= '(ns a "doc ns") (:form (first forms))))
    (is (= '(def x "d" 1) (:form (second forms))))
    (testing "the metadata of the forms is kept"
      (is (true? (:private (meta (second (:form (second forms)))))) "^:private on the name")
      (is (= "m" (:doc (meta (second (:form (nth forms 2)))))) "^{:doc …} on the name")
      (is (true? (:foo (meta (:form (nth forms 2)))))) "^:foo on the whole form")))

(deftest nothing-of-the-text-is-evaluated-or-expanded
  (let [{:keys [forms]} (forms-fn (str "#=(+ 1 2)\n"
                                      "#foo/bar [1 2]\n"
                                      "::a/k a/b #js {:a 1} #\"re\"\n"
                                      "#?(:clj :clj-branch :cljs :cljs-branch)\n"))]
    (is (= '(edamame.core/read-eval (+ 1 2)) (:form (first forms))) "#= comes back as data, not evaluated")
    (is (= '(edamame.core/tagged-literal foo/bar [1 2]) (:form (second forms))) "unknown tag does not throw")
    (is (= [:a/k 'a/b '(edamame.core/tagged-literal js {:a 1}) "re"]
           (mapv #(if (instance? java.util.regex.Pattern (:form %)) (str (:form %)) (:form %))
                 (take 4 (drop 2 forms))))
        "alias symbols, #js and regex stay data (a regex has no value equality: compared as text)")
    (is (= [:clj-branch] (mapv :form (drop 6 forms))) "the :clj branch of a reader conditional is taken")))

(deftest a-splicing-conditional-gives-its-clj-forms
  (is (= '[(do (def a 1) (def b 2)) (def c 3)]
         (mapv :form (:forms (forms-fn "(do #?@(:clj [(def a 1) (def b 2)] :cljs [(def z 0)]))\n#?(:cljs (def y 0))\n(def c 3)"))))))

(deftest a-text-that-does-not-read-answers-error-with-line
  (let [r (forms-fn "(ns a)\n\n\n(def broken")]
    (is (string? (:error r)))
    (is (= 3 (:line r)) "0-based line of the error"))
  (is (= {:forms []} (forms-fn "")) "an empty file reads as no forms")
  (is (= {:forms []} (forms-fn "  \n ; comment\n")))
  (is (thrown-with-msg? clojure.lang.ExceptionInfo #"`clojure-forms` needs the text"
                       (forms-fn 42))))

(deftest the-minimum-case-of-legos-through-a-declared-reader
  (let [decl (str "(ns caso)\n"
                  "(relation ve \"Lo que el lector saca del archivo A.\")\n"
                  "(reading (files \"@codigo/**/*.clj\")\n"
                  "  (fn [doc]\n"
                  "    (let [fs (:forms (clojure-forms (:text doc)))\n"
                  "          def-heads '#{def defn defn- defmacro defprotocol defonce defelem}\n"
                  "          walk (fn walk [f]\n"
                  "                 (cond\n"
                  "                   (and (seq? f) (= 'defprotocol (first f)))\n"
                  "                   (into [{:name (str (second f)) :private false :doc nil}]\n"
                  "                         (comp (filter seq?)\n"
                  "                               (keep (fn [m] (when (symbol? (first m)) {:name (str (first m)) :private false :doc nil}))))\n"
                  "                         (drop 2 f))\n"
                  "                   (and (seq? f) (contains? def-heads (first f)) (symbol? (second f)))\n"
                  "                   [{:name (str (second f))\n"
                  "                     :private (boolean (:private (meta (second f))))\n"
                  "                     :doc (:doc (meta (second f)))}]\n"
                  "                   (seq? f) (mapcat walk f)\n"
                  "                   (coll? f) (mapcat walk f)\n"
                  "                   :else []))\n"
                  "          defs (mapcat walk fs)]\n"
                  "      (ve (:path doc) (pr-str defs)))))")
        rs (declare/read-project [{:file "kimun/caso.clj" :text decl}])
        r (first (declare/readers rs))
        ps (declare/collect "kimun/caso.clj" 1000 (fn [] ((:fn r) {:path "codigo/a.clj" :text caso-a}))
                             (declare/reading-by r))
        defs (read-string (:b (first ps)))]
    (is (= 1 (count ps)))
    (is (= ["interno" "con-meta" "envuelta" "P" "metodo" "defelem" "link-to" "usa"]
           (mapv :name defs))
        "envuelta (inside when), metodo (a protocol method) and link-to (defined by a project macro) come out")
    (is (true? (:private (some #(when (= "interno" (:name %)) %) defs))) "interno is known private")
    (is (= "con metadata" (:doc (some #(when (= "con-meta" (:name %)) %) defs)))
        "the docstring of con-meta is read from its metadata")))

(deftest a-broken-file-gives-its-error-and-does-not-affect-the-others
  (let [decl (str "(ns caso)\n"
                  "(relation ve \"d\")\n"
                  "(reading (files \"codigo/*.clj\")\n"
                  "  (fn [doc] (let [r (clojure-forms (:text doc))]\n"
                  "              (if (:error r)\n"
                  "                (ve (:path doc) (str \"error line \" (:line r)))\n"
                  "                (ve (:path doc) (str \"forms \" (count (:forms r))))))))")
        rs (declare/read-project [{:file "kimun/caso.clj" :text decl}])
        r (first (declare/readers rs))
        run (fn [path text] (declare/collect "kimun/caso.clj" 1000
                                             (fn [] ((:fn r) {:path path :text text}))
                                             (declare/reading-by r)))
        good (run "codigo/a.clj" "(def ok 1)\n")
        bad (run "codigo/roto.clj" "(ns x)\n\n(def roto")]
    (is (= ["forms 1"] (mapv :b good)))
    (is (= ["error line 2"] (mapv :b bad)) "the error carries its 0-based line and nothing throws")))

(deftest a-project-that-defines-forms-itself-still-evaluates
  (let [r (declare/read-declarations (str "(ns t)\n"
                                          "(relation ve \"d\")\n"
                                          "(def clojure-forms 42)\n"
                                          "(ve a b)\n")
                                      "d.clj")]
    (is (= 1 (count (:propositions r)))
        "a project may define the name `clojure-forms`; from that form on the vocabulary word is shadowed in its namespace")))
