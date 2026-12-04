(ns code.symbols
  "The symbols and command-line commands of source code, read by tree-sitter
   (SLDB_1/sala/2026-12-02-migracion-kimun/como-funciona.md §4 point 2): the facts
   sldb's `PythonSymbolDoc` and `CliCommandDoc` held, as propositions. The
   readers see the `:code` of `kimun.lib.declare.reading/doc-of` (the generic
   adapter `kimun.lib.code.anchors` and, for Python, `kimun.lib.code.cli`).

   A symbol is not named by a new identity: it IS its anchor,
   `(at path {:symbol \"Class.method\"})`, and the file is `(at path)`. Standard
   terms carry what they can: `dcterms/isPartOf` (member → container, top-level
   symbol → file, subcommand → command), `dcterms/description` (docstring, help),
   `dcterms/identifier` (qualified name, command path), `dcterms/requires`
   (module → imported module name). A command is the term
   `cmd-<program>-<dashed path>` (sldb's `CliCommandDoc` id convention).

   Lines are `[start end)` from 0 in the anchors; sldb's `source_span` and the
   file hash are what the anchor's fingerprint and git already give."
  {:iri "urn:kimun:pkg:code:symbols:" :vocab vocab.dcterms :how :declared :by "kimun code"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.dcterms :as dcterms]))

(relation language "The programming language (grammar id) of source file A.")
(relation signature "The syntactic signature of callable symbol A, as written.")
(relation decorator "A decorator applied to symbol A, as written (without `@`).")
(relation handled-by "Command A runs symbol B (the function bound to it).")
(relation handler "Command A runs the function named B, not a symbol of its file.")
(relation receiver "Command A was registered on the parser object named B, which its file does not create: its path starts there, not at the program.")
(relation has-argument "Command A takes argument or option B.")
(relation flag "Argument A is written with option string B.")
(relation required "Whether argument A is required.")
(relation default "The default value of argument A, as written.")
(relation choice "Argument A accepts value B (one of its choices).")
(relation action "The parser action of argument A (`store_true`, `append`, …).")

(rdf/type code.symbols/Module rdfs/Class)
(rdf/type code.symbols/Class rdfs/Class)
(rdf/type code.symbols/Function rdfs/Class)
(rdf/type code.symbols/Method rdfs/Class)
(rdf/type code.symbols/Interface rdfs/Class)
(rdf/type code.symbols/Type rdfs/Class)
(rdf/type code.symbols/Enum rdfs/Class)
(rdf/type code.symbols/Table rdfs/Class)
(rdf/type code.symbols/Column rdfs/Class)
(rdf/type code.symbols/View rdfs/Class)
(rdf/type code.symbols/Index rdfs/Class)
(rdf/type code.symbols/Command rdfs/Class)
(rdf/type code.symbols/Argument rdfs/Class)

(def kind-class
  "Symbol kind of `kimun.lib.code.grammars` → its class."
  {:class 'code.symbols/Class :function 'code.symbols/Function :method 'code.symbols/Method
   :interface 'code.symbols/Interface :type 'code.symbols/Type :enum 'code.symbols/Enum
   :table 'code.symbols/Table :column 'code.symbols/Column :view 'code.symbols/View
   :index 'code.symbols/Index})

(defn read-symbols
  "Emits the module and symbol facts of the `doc` of one code file."
  [doc]
  (when-let [code (:code doc)]
    (let [path (:path doc)
          file (at path)
          lang (name (:language code))
          mod-class 'code.symbols/Module]
      (rdf/type file mod-class)
      (language file lang)
      (when-let [d (:docstring code)] (dcterms/description file d))
      (doseq [i (:imports code)] (dcterms/requires file i))
      (doseq [s (:symbols code)]
        (let [a (at path {:symbol (:path s)})
              cls (get kind-class (:kind s))
              whole (if (:parent s) (at path {:symbol (:parent s)}) file)
              qual (:path s)]
          (when cls (rdf/type a cls))
          (dcterms/identifier a qual)
          (dcterms/isPartOf a whole)
          (when-let [sig (:signature s)] (signature a sig))
          (when-let [d (:docstring s)] (dcterms/description a d))
          (doseq [dec (:decorators s)] (decorator a dec)))))))

(defn command-term
  "The term of command `path` of program `prog`: `cmd-<prog>-<dashed path>`."
  [prog path]
  (symbol (clojure.string/join "-" (concat ["cmd" prog] (mapcat #(clojure.string/split % #"\s+") path)))))

(defn- program-of
  "The program name the commands of `doc` belong to: the `prog` of the root
   parser, else the root group function, else the file name without extension."
  [doc cmds]
  (or (some #(when (:root %) (or (:prog %) (when (= :click (:framework %)) (:handler %)))) cmds)
      (-> (:path doc) (clojure.string/split #"/") last (clojure.string/replace #"\.[^.]+$" ""))))

(defn read-commands
  "Emits the command facts of the `doc` of one Python file."
  [doc]
  (when-let [cmds (seq (get-in doc [:code :commands]))]
    (let [path (:path doc)
          prog (program-of doc cmds)
          symbols (set (map :path (get-in doc [:code :symbols])))
          cmd-class 'code.symbols/Command
          arg-class 'code.symbols/Argument]
      (doseq [c cmds :when (seq (:path c))]
        (let [t (command-term prog (:path c))]
          (rdf/type t cmd-class)
          (dcterms/identifier t (clojure.string/join " " (:path c)))
          (dcterms/isPartOf t (if (> (count (:path c)) 1) (command-term prog (pop (:path c))) (at path)))
          (when-let [h (:help c)] (dcterms/description t h))
          (when-let [r (:receiver c)] (receiver t r))
          (when-let [h (:handler c)]
            (if (contains? symbols h) (handled-by t (at path {:symbol h})) (handler t h)))
          (doseq [a (:arguments c) :when (seq (:names a))]
            (let [an (symbol (str t "--" (clojure.string/replace (first (:names a)) #"^-+" "")))]
              (rdf/type an arg-class)
              (has-argument t an)
              (dcterms/identifier an (first (:names a)))
              (doseq [n (:names a)] (flag an n))
              (when-let [h (:help a)] (dcterms/description an h))
              (when (contains? a :required) (required an (boolean (:required a))))
              (when (some? (:default a)) (default an (str (:default a))))
              (when (string? (:action a)) (action an (:action a)))
              (doseq [ch (when (sequential? (:choices a)) (:choices a))] (choice an (str ch))))))))))

(reading (files "**/*.py") (fn [doc] (read-symbols doc) (read-commands doc)))
(reading (files "**/*.pyi") read-symbols)
(reading (files "**/*.js") read-symbols)
(reading (files "**/*.mjs") read-symbols)
(reading (files "**/*.cjs") read-symbols)
(reading (files "**/*.jsx") read-symbols)
(reading (files "**/*.ts") read-symbols)
(reading (files "**/*.mts") read-symbols)
(reading (files "**/*.cts") read-symbols)
(reading (files "**/*.tsx") read-symbols)
(reading (files "**/*.sql") read-symbols)
