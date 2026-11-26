(ns kimun.surface.clojure-anchors
  "Structural anchors of Clojure source (`.clj` and `.cljc`) as EVIDENCE, with
   no identity: a definition selected by name, its exact text and its half-open
   line range. The namespace is pure over the CST: it reads no file and writes
   nothing; `definitions` asks the tree-sitter pod for the CST (the same
   `parse-lang` used by the Markdown and Python adapters) and then only walks
   the nodes of the grammar.

   A DEFINITION is a direct top-level list whose operator is `defn`, `defn-` or
   `defmacro`; its name is the symbol after the operator, metadata included
   (`(defn ^:private foo …)` is `foo`). Forms that are discarded (`#_`), quoted
   (`'…`) or inside a reader conditional (`#?`, `#?@`) are not definitions, and
   neither is a `defn` nested inside another form: only the children of the
   root are considered. A metadata wrapper around the whole list (`^:x (defn …)`)
   is still a direct form and is kept as the definition's exact text.

   The hash is `kimun.kernel.canon/digest` of the exact source text of the
   definition (the whole direct form, metadata wrapper included); the lines are
   `[start end)` counted from 0 exactly as `kimun.surface.markdown.anchors`
   does. A name may occur more than once: `resolve` returns every definition
   and never chooses one.

   The selector is exactly `{:defn \"name\"}` with a non-blank string and no
   other key; `selector` returns that name or nil."
  (:require [clojure.string :as str]
            [kimun.host.hash :as hash]
            [kimun.host.treesitter :as ts]
            [kimun.kernel.canon :as canon]))

(def ^:private definition-forms #{"defn" "defn-" "defmacro"})
(def ^:private metadata-types #{"meta_lit" "old_meta_lit"})

(defn selector
  "The definition name of `locator` when it is exactly `{:defn \"name\"}` with
   a non-blank string, else nil."
  [locator]
  (when (and (map? locator)
             (= #{:defn} (set (keys locator)))
             (string? (:defn locator))
             (not (str/blank? (:defn locator))))
    (:defn locator)))

(defn- value-child
  "The child in field `value`, or nil."
  [node]
  (some (fn [c] (when (= "value" (:field c)) c)) (:children node)))

(defn- unmeta
  "`node` with any metadata wrappers around it removed (outermost first)."
  [node]
  (loop [n node]
    (if (and n (contains? metadata-types (:type n)) (value-child n))
      (recur (value-child n))
      n)))

(defn- simple-symbol-name
  "The text of the `sym_name` of a simple symbol node (no namespace), or nil."
  [node]
  (let [n (unmeta node)]
    (when (and (= "sym_lit" (:type n))
               (not (some #(= "sym_ns" (:type %)) (:children n))))
      (some (fn [c] (when (= "sym_name" (:type c)) (:text c))) (:children n)))))

(defn- value-nodes
  "The children of a list in field `value`, in source order."
  [node]
  (filterv #(= "value" (:field %)) (:children node)))

(defn- root-children
  "The direct children of the CST root, accepting either `[root]` or `root`."
  [cst]
  (let [root (if (and (vector? cst) (= 1 (count cst))) (first cst) cst)]
    (if (= "source" (:type root)) (:children root) [])))

(defn- span-lines
  "The half-open `[start end)` line range of `node`, 0-based."
  [node]
  (let [[sr _] (:start_point node)
        [er ec] (:end_point node)]
    [sr (if (zero? ec) er (inc er))]))

(defn- utf8-bytes
  "The UTF-8 bytes of `text`. CLJS uses `TextEncoder` when the host has it and
   otherwise the existing Node helper; it never falls back to character indexes."
  [text]
  #?(:clj (.getBytes ^String text java.nio.charset.StandardCharsets/UTF_8)
     :cljs (if (exists? js/TextEncoder)
             (.encode (js/TextEncoder.) text)
             (hash/utf8-bytes text))))

(defn- utf8-slice
  "The substring of `bytes` covering UTF-8 bytes `[start end)`."
  [bytes start end]
  #?(:clj (String. ^bytes bytes (int start) (int (- end start))
                   java.nio.charset.StandardCharsets/UTF_8)
     :cljs (let [view (.subarray bytes (int start) (int end))]
             (if (exists? js/TextDecoder)
               (.decode (js/TextDecoder. "utf-8") view)
               (.toString view "utf8")))))

(defn- definition-of
  "The definition a direct CST node holds, or nil when it is not a top-level
   `defn`, `defn-` or `defmacro`."
  [outer]
  (let [form (unmeta outer)]
    (when (= "list_lit" (:type form))
      (let [[op & args] (value-nodes form)
            op-name (simple-symbol-name op)
            name (when (contains? definition-forms op-name) (simple-symbol-name (first args)))]
        (when (and op-name name)
          {:name name :form op-name :node outer})))))

(defn- definition-anchor
  "The anchor of the definition `d`, slicing the already encoded UTF-8 `bytes`."
  [host bytes d]
  (let [node (:node d)
        start (:start_byte node)
        end (:end_byte node)]
    {:name (:name d)
     :form (:form d)
     :kind :definition
     :locator {:defn (:name d)}
     :lines (span-lines node)
     :bytes [start end]
     :hash (canon/digest host (utf8-slice bytes start end))}))

(defn definitions
  "All top-level Clojure definitions of `text`, in source order, as
   `[{:name :form :kind :locator :lines :bytes :hash}]`. `cst` is the
   `parse-lang` result `[root]`; without it the tree-sitter pod is asked for the
   Clojure CST. Only direct `defn`, `defn-` and `defmacro` forms are selected;
   discarded, quoted, reader-conditional and nested forms are not."
  ([host text] (definitions host text (ts/parse-lang text "clojure")))
  ([host text cst]
   (let [bytes (utf8-bytes text)]
     (into []
           (keep (fn [node]
                   (when-let [d (definition-of node)]
                     (definition-anchor host bytes d))))
           (root-children cst)))))

(defn matching
  "The definitions of `defs` whose name is the selector's, in source order."
  [defs selector-map]
  (if-let [name (selector selector-map)]
    (filterv #(= name (:name %)) defs)
    []))

(defn resolve
  "Resolves `selector-map` against `defs`: `{:status :unresolved}`, or
   `{:status :resolved :definition d}`, or `{:status :ambiguous :candidates
   [d …]}` with every definition of that name (none is chosen)."
  [defs selector-map]
  (let [found (matching defs selector-map)]
    (cond
      (empty? found) {:status :unresolved}
      (= 1 (count found)) {:status :resolved :definition (first found)}
      :else {:status :ambiguous :candidates found})))
