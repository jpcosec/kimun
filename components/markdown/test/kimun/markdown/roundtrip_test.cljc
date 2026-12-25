(ns kimun.markdown.roundtrip-test
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.kernel.test-util :refer [defspec]]
            [clojure.string :as str]
            [clojure.test.check.generators :as gen]
            [clojure.test.check.properties :as prop]
            [clojure.edn :as edn]
            [kimun.host.interface :as ports]
            [kimun.markdown.ast :as ast]
            [kimun.markdown.inline :as inline]
            [kimun.markdown.render :as render]
            #?(:clj [clojure.java.io :as io])))

(def h ports/host)
(def ^:private md-alphabet
  ["a" "b" "c" "x" "y" "z" "é" "0" "1" "9" "\\" "*" "_" "[" "]" "`" "<" "|" "#" ">" "-" "+" "~" "." "!" "(" ")" "=" ":" "{" "}" "👨‍👩‍👧"])
(def ^:private gen-md-word (gen/fmap #(apply str %) (gen/vector (gen/elements md-alphabet) 1 6)))
(def ^:private gen-md-text (gen/fmap #(str/join " " %) (gen/vector gen-md-word 1 6)))
(defn- graphemes [s] (ports/graphemes (ports/segmenter h) s))
(defn- nonspace-at? [gs i] (and (< -1 i (count gs)) (not= " " (nth gs i))))
(defn- gen-marks-for [gs]
  (let [n (count gs)
        kinds [:emphasis :strong :code :link]
        mk (fn [k s e] (if (= k :link) [:link s e "u"] [k s e]))]
    (if (< n 1)
      (gen/return [])
      (gen/let [count-outer (gen/choose 0 3)
                spec (gen/vector (gen/tuple (gen/choose 0 (dec n)) (gen/choose 1 4) (gen/elements kinds)
                                            gen/boolean (gen/elements kinds) (gen/choose 0 3) (gen/choose 1 3))
                                 count-outer)]
        (let [marks (loop [items (sort-by first spec) cursor 0 acc []]
                      (if (empty? items)
                        acc
                        (let [[s len k inner? ik ioff ilen] (first items)
                              s (max s cursor) e (min n (+ s len))]
                          (if (or (>= s e) (not (nonspace-at? gs s)) (not (nonspace-at? gs (dec e)))
                                  (and (= k :code) (or (= "`" (nth gs s)) (= "`" (nth gs (dec e))))))
                            (recur (rest items) cursor acc)
                            (let [outer (mk k s e)
                                  is (+ s ioff) ie (min e (+ is ilen))
                                  inner (when (and inner? (not= k :code) (not= ik k)
                                                   (not (and (= k :link) (= ik :link)))
                                                   (< is ie) (nonspace-at? gs is) (nonspace-at? gs (dec ie))
                                                   (not (and (= is s) (= ie e) (= ik :code)))
                                                   (not (and (= k :emphasis) (= ik :strong) (or (= is s) (= ie e))))
                                                   (not (and (= ik :code) (or (= "`" (nth gs is)) (= "`" (nth gs (dec ie)))))))
                                          (mk ik is ie))]
                              (recur (rest items) (inc e) (cond-> (conj acc outer) inner (conj inner))))))))]
          (gen/return (vec (sort-by inline/mark-key marks))))))))
(def ^:private gen-md-inline
  (gen/let [text gen-md-text marks (gen-marks-for (graphemes text))] {:text text :marks marks}))
(def ^:private gen-md-heading
  (gen/let [level (gen/choose 1 6) inl (gen/one-of [gen-md-inline (gen/return {:text "" :marks []})])]
    {:type :heading :attrs {:level level :marks (:marks inl)} :text (:text inl)}))
(def ^:private gen-md-paragraph
  (gen/fmap (fn [{:keys [text marks]}] {:type :paragraph :attrs {:marks marks} :text text}) gen-md-inline))
(def ^:private gen-md-code
  (gen/let [lines (gen/vector (gen/elements ["x = 1" "```" "````" "" "  indented" "~~~" "print(\"a\")"]) 0 4)
            lang (gen/elements [nil "python" "clj"])]
    {:type :code :attrs (if lang {:lang lang} {}) :text (str/join "\n" lines)}))
(def ^:private gen-md-opaque
  (gen/elements [{:type :opaque :format "markdown/html" :blob "<div class=\"w\">\n**x**\n</div>"}
                 {:type :opaque :format "markdown/table" :blob "| a | b |\n|---|---|"}
                 {:type :opaque :format "markdown/unparsed" :blob "see <b>bold</b> here"}
                 {:type :opaque :format "markdown/unparsed" :blob "ref [x][1] link"}]))
(def ^:private gen-md-break (gen/return {:type :thematic-break :attrs {}}))
(defn- no-adjacent-same-lists [blocks]
  (reduce (fn [acc b]
            (let [prev (peek acc)]
              (if (and prev (= :list (:type prev)) (= :list (:type b)) (= (get-in prev [:attrs :ordered]) (get-in b [:attrs :ordered])))
                acc
                (conj acc b))))
          [] blocks))
(def ^:private gen-md-block
  (gen/recursive-gen
   (fn [inner]
     (gen/one-of
      [(gen/fmap (fn [kids] {:type :quote :attrs {} :children (no-adjacent-same-lists kids)})
                 (gen/vector inner 1 3))
       (gen/let [ordered? gen/boolean start (gen/choose 1 12)
                 items (gen/vector (gen/tuple (gen/one-of [gen-md-paragraph gen-md-heading gen-md-code gen-md-opaque])
                                              (gen/vector inner 0 2))
                                   1 3)]
         {:type :list
          :attrs (if ordered? {:ordered true :start start} {:ordered false})
          :children (mapv (fn [[first-block more]] {:type :item :attrs {} :children (no-adjacent-same-lists (into [first-block] more))}) items)})]))
   (gen/one-of [gen-md-heading gen-md-paragraph gen-md-code gen-md-opaque gen-md-break])))
(def ^:private gen-ast
  (gen/fmap (fn [blocks] {:type :document :attrs {} :children (no-adjacent-same-lists blocks)})
            (gen/vector gen-md-block 0 6)))

(defn- parse [s] (ast/parse h s))
(defn- render [a] (render/render h a))
(defn- read-fixture [f] #?(:clj (edn/read-string (slurp (io/file f)))))
(defn- slurp-fixture [f] #?(:clj (slurp (io/file f))))

(defspec parse-render-identity 150
  (prop/for-all [a gen-ast]
    (= a (parse (render a)))))

(defspec render-is-idempotent 100
  (prop/for-all [a gen-ast]
    (let [r (render a)] (= r (render (parse r))))))

(deftest escapes-round-trip
  (doseq [text ["a*b" "a\\b" "[x]" "`t`" "a<b" "a|b" "a_b" "_x" "#" "x #" "- x" "1. x" "---" "***" "> q" "```" "~~~" "<x" "+ x" "10. y"]]
    (testing text
      (let [a {:type :document :attrs {} :children [{:type :paragraph :attrs {:marks []} :text text}]}]
        (is (= a (parse (render a))) (pr-str (render a))))
      (let [a {:type :document :attrs {} :children [{:type :heading :attrs {:level 2 :marks []} :text text}]}]
        (is (= a (parse (render a))) (pr-str (render a)))))))

(deftest canonical-spellings
  (is (= "# T\n\npara\n" (render (parse "#   T   #\n\n\npara\n\n"))))
  (is (= "- a\n- b\n" (render (parse "* a\n* b"))))
  (is (= "3. a\n4. b\n" (render (parse "3. a\n7. b"))))
  (is (= "a b\n" (render (parse "a\nb"))) "soft breaks become spaces")
  (is (= "> a\n>\n> b\n" (render (parse ">a\n>\n>b"))))
  (is (= "```\n``\n```\n" (render (parse "````\n``\n````"))))
  (is (= "" (render (parse ""))))
  (is (= "- a\n  \n  b\n- c\n" (render (parse "- a\n\n  b\n- c"))) "blank lines inside an item are indented"))

(deftest golden-profile
  (let [md (slurp-fixture "test/fixtures/markdown/profile.md")
        expected (read-fixture "test/fixtures/markdown/profile.ast.edn")
        a (parse md)]
    (is (= expected a) "profile.md parses to the frozen AST")
    (is (= md (render a)) "and renders back byte-for-byte (profile.md is canonical)")))

(deftest tilde-fence-info-may-hold-a-backtick
  ;; Shrunk from render-is-idempotent, seed 1797341820385 (CI, 2026-12-15): a paragraph
  ;; reading `~~~ aa`a` must be escaped, because a tilde fence's info string may hold a
  ;; backtick and the pod reads that line as a fence.
  (let [a {:type :document :attrs {}
           :children [{:type :list :attrs {:ordered false}
                       :children [{:type :item :attrs {}
                                   :children [{:type :paragraph :attrs {:marks []} :text "a"}
                                              {:type :quote :attrs {}
                                               :children [{:type :list :attrs {:ordered false}
                                                           :children [{:type :item :attrs {}
                                                                       :children [{:type :paragraph :attrs {:marks []}
                                                                                   :text "~~~ aa`a"}]}]}]}]}]}]}
        r (render a)]
    (is (= r (render (parse r))) "render is idempotent")
    (is (= a (parse r)) "and the paragraph reads back as a paragraph")))

(deftest an-item-is-never-read-as-a-thematic-break
  ;; Shrunk from parse-render-identity, seed 1798085140795: `- --` reads as a break.
  (let [para (fn [t] {:type :paragraph :attrs {:marks []} :text t})
        lst (fn [ordered? & kids]
              {:type :list :attrs (if ordered? {:ordered true :start 1} {:ordered false})
               :children [{:type :item :attrs {} :children (vec kids)}]})]
    (doseq [text ["--" "-- --" "---" "-"]
            block [(lst false (para text)) (lst true (para text))
                   (lst false (para "a") (lst false (para text)))]
            :let [a {:type :document :attrs {} :children [block]}]]
      (is (= a (parse (render a))) (pr-str (render a))))))
