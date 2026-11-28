(ns kimun.plugins.authoring
  "Ring 3 authoring & structural block adaptation service for Kimun: decomposes
   governed and source files (`.md`, `.markdown`, `.clj`, `.cljc`, `.cljs`,
   `.edn`, or text) into ordered editable blocks with Kimun locators, AST
   compaction metadata, anchors, and universal type bindings, and recomposes /
   atomically saves edited blocks back to disk."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.engine.ast-compact :as ast-compact]
            [kimun.host.hash :as hash]
            [kimun.host.treesitter :as ts]
            [kimun.kernel.db :as db]
            [kimun.kernel.err :as err]
            [kimun.kernel.merge :as merge]
            [kimun.surface.clojure-anchors :as clojure-anchors]
            [kimun.surface.declare :as declare]
            [kimun.surface.markdown.cst :as cst]))

(def ^:private protected-dirs #{".git" ".kimun"})

(defn classify-kind
  "Classifies project-relative path `rel-path` as \"markdown\", \"clojure\", or \"text\"."
  [rel-path]
  (let [p (str/lower-case (str rel-path))]
    (cond
      (or (str/ends-with? p ".md") (str/ends-with? p ".markdown")) "markdown"
      (or (str/ends-with? p ".clj")
          (str/ends-with? p ".cljc")
          (str/ends-with? p ".cljs")
          (str/ends-with? p ".edn")) "clojure"
      :else "text")))

(defn normalize-rel-path
  "Normalizes relative path `p` by replacing backslashes and trimming leading `./`."
  [p]
  (-> (str p)
      (str/replace "\\" "/")
      (str/replace #"^(\./)+" "")))

(defn safe-project-path
  "Confines `raw-path` inside canonical `root`. Rejects empty paths, `.`/`./`,
   absolute paths, Windows prefixes, `..` traversal, `.git`/`.kimun` segments,
   and symlinks escaping `root`. When `:must-exist?` is true, requires an
   existing regular file. Returns `{:abs fs-path :rel norm-rel :kind str}`."
  ([root raw-path] (safe-project-path root raw-path {:must-exist? true}))
  ([root raw-path {:keys [must-exist?] :or {must-exist? true}}]
   (when (or (not (string? raw-path))
             (str/blank? raw-path)
             (str/includes? raw-path "\u0000")
             (str/includes? raw-path "\\"))
     (err/raise :path/forbidden "invalid or forbidden relative path" {:path raw-path}))
   (let [trimmed (str/trim raw-path)
         _ (when (or (#{"" "." "./"} trimmed)
                     (str/starts-with? trimmed "/")
                     (str/starts-with? trimmed "~")
                     (re-find #"^[A-Za-z]:" trimmed))
             (err/raise :path/forbidden "path must stay relative to project root" {:path raw-path}))
         segs (remove #{"" "."} (str/split trimmed #"/+"))]
     (when (or (empty? segs)
               (some #{".."} segs)
               (some #(contains? protected-dirs (str/lower-case %)) segs))
       (err/raise :path/forbidden "path escapes project root or targets protected dir" {:path raw-path}))
     (let [real-root (fs/real-path (fs/absolutize root))
           rel (str/join "/" segs)
           candidate (fs/path real-root rel)
           root-prefix (str (str real-root) java.io.File/separator)
           inside? (fn [p]
                     (let [s (str p)]
                       (or (= s (str real-root))
                           (str/starts-with? s root-prefix))))]
       (loop [cur real-root [s & more] segs]
         (when s
           (let [nxt (fs/path cur s)]
             (when (fs/exists? nxt {:nofollow-links true})
               (let [real (try (fs/real-path nxt) (catch Exception _ nil))]
                 (when-not (and real (inside? real))
                   (err/raise :path/forbidden "symlink target leaves project root" {:path rel}))
                 (recur real more))))))
       (when (and must-exist? (fs/directory? candidate))
         (err/raise :path/forbidden "directory is not a readable file" {:path rel}))
       (when (and must-exist? (not (fs/regular-file? candidate)))
         (err/raise :file/not-found (str "file not found: " rel) {:path rel}))
       {:abs candidate
        :rel rel
        :kind (classify-kind rel)}))))

(defn- cst-kind->anchor-type
  "Maps Markdown CST block keyword `k` to Kimun declared anchor `:type` keyword."
  [k]
  (case k
    :heading :heading
    :paragraph :paragraph
    :list :list
    :code :code
    :quote :quote
    :opaque))

(defn- heading-title
  "Extracts clean heading level & title from ATX heading lines."
  [lines]
  (let [raw (cst/strip-cr (or (first lines) ""))
        [_ hashes rest-s] (re-matches #"^ {0,3}(#{1,6})(?: (.*)|)$" raw)]
    {:level (count (or hashes "#"))
     :title (-> (or rest-s "")
                (str/replace #"(?<!\\)\s+#+\s*$" "")
                (str/replace #"^#+$" "")
                str/trim)}))

(defn- markdown-blocks
  "Segments Markdown `text` into ordered editable blocks with Kimun locators and
   0-based half-open `:lines [start end]`."
  [text]
  (let [norm (str/replace (str text) "\r\n" "\n")
        {:keys [blocks]} (cst/parse-document norm)
        non-blank (vec (remove #(= :blank (:kind %)) blocks))
        ;; Pre-count sister headings per parent path so duplicates use [\"Title\" K].
        sister-totals
        (:totals
         (reduce (fn [{:keys [stack totals]} b]
                   (if (= :heading (:kind b))
                     (let [{:keys [level title]} (heading-title (:lines b))
                           stack' (vec (take-while #(< (:level %) level) stack))
                           parent-titles (mapv :title stack')]
                       {:stack (conj stack' {:level level :title title})
                        :totals (update totals [parent-titles title] (fnil inc 0))})
                     {:stack stack :totals totals}))
                 {:stack [] :totals {}}
                 non-blank))]
    (:out
     (reduce (fn [{:keys [idx stack seen-headings occs out]} {:keys [kind lines start] :as b}]
               (let [end (+ start (count lines))
                     content (cst/block-text b)]
                 (cond
                   (= :frontmatter kind)
                   {:idx (inc idx)
                    :stack stack
                    :seen-headings seen-headings
                    :occs occs
                    :out (conj out {:id (str "b-" idx)
                                    :index idx
                                    :kind "frontmatter"
                                    :title "Frontmatter YAML"
                                    :locator []
                                    :lines [start end]
                                    :content content})}

                   (= :heading kind)
                   (let [{:keys [level title]} (heading-title lines)
                         stack' (vec (take-while #(< (:level %) level) stack))
                         parent-titles (mapv :title stack')
                         k-idx (inc (get seen-headings [parent-titles title] 0))
                         seen' (assoc seen-headings [parent-titles title] k-idx)
                         total-k (get sister-totals [parent-titles title] 1)
                         step (if (> total-k 1) [title k-idx] title)
                         new-stack (conj stack' {:level level :title title :step step})
                         sec-path (mapv :step new-stack)]
                     {:idx (inc idx)
                      :stack new-stack
                      :seen-headings seen'
                      :occs occs
                      :out (conj out {:id (str "b-" idx)
                                      :index idx
                                      :kind "heading"
                                      :level level
                                      :title (if (str/blank? title) "(Sección)" title)
                                      :locator [sec-path]
                                      :block-locator [sec-path {:type :heading :n 1}]
                                      :lines [start end]
                                      :content content})})

                   :else
                   (let [sec-path (mapv :step stack)
                         atype (cst-kind->anchor-type kind)
                         n-idx (inc (get occs [sec-path atype] 0))
                         occs' (assoc occs [sec-path atype] n-idx)]
                     {:idx (inc idx)
                      :stack stack
                      :seen-headings seen-headings
                      :occs occs'
                      :out (conj out {:id (str "b-" idx)
                                      :index idx
                                      :kind (name kind)
                                      :title (str (name kind) " #" n-idx)
                                      :locator [sec-path {:type atype :n n-idx}]
                                      :lines [start end]
                                      :content content})}))))
             {:idx 0 :stack [] :seen-headings {} :occs {} :out []}
             non-blank))))

(defn- slice-lines
  "Slices `lines` on `[start end)` and joins with newlines."
  [lines start end]
  (let [n (count lines)
        s (max 0 (min n (long start)))
        e (max s (min n (long end)))]
    (str/join "\n" (subvec lines s e))))

(defn- non-blank-gap-runs
  "Splits `[gap-start gap-end)` into non-blank line slices `[[s e] ...]`."
  [lines gap-start gap-end]
  (loop [i (long gap-start) cur-s nil out []]
    (if (>= i (long gap-end))
      (if cur-s (conj out [cur-s i]) out)
      (if (str/blank? (nth lines i ""))
        (if cur-s
          (recur (inc i) nil (conj out [cur-s i]))
          (recur (inc i) nil out))
        (recur (inc i) (or cur-s i) out)))))

(defn- clojure-blocks
  "Segments Clojure `text` via tree-sitter `clojure-anchors/elements` plus any
   top-level gaps/comments into ordered editable blocks."
  [host text]
  (let [norm (str/replace (str text) "\r\n" "\n")
        raw-lines (str/split norm #"\n" -1)
        lines (if (and (str/ends-with? norm "\n") (pos? (count raw-lines)))
                (vec (butlast raw-lines))
                raw-lines)
        total (count lines)
        elems (when (ts/available?)
                (clojure-anchors/elements host norm))]
    (if-not (seq elems)
      (vec (map-indexed (fn [idx [s e]]
                          {:id (str "b-" idx)
                           :index idx
                           :kind "code"
                           :title (str "Bloque L" (inc s) "-" e)
                           :locator []
                           :lines [s e]
                           :content (slice-lines lines s e)})
                        (non-blank-gap-runs lines 0 total)))
      (let [primaries (vec (remove #(= :docstring (:kind %)) elems))
            docs (filter #(= :docstring (:kind %)) elems)
            find-doc (fn [p]
                       (let [[ps pe] (:lines p)
                             want (if (= :ns (:selector-key p)) :ns-docstring :docstring)]
                         (first (filter (fn [d]
                                          (and (= want (:selector-key d))
                                               (= (:name p) (:name d))
                                               (>= (first (:lines d)) ps)
                                               (<= (second (:lines d)) pe)))
                                        docs))))
            ;; Walk line cursor across primaries so every gap/comment stays editable.
            {:keys [cursor raw-blocks]}
            (reduce (fn [{:keys [cursor raw-blocks]} p]
                      (let [[ps pe] (:lines p)
                            gaps (when (> ps cursor)
                                   (non-blank-gap-runs lines cursor ps))
                            with-gaps (into raw-blocks
                                            (map (fn [[gs ge]]
                                                   {:kind "code"
                                                    :title (str "Bloque L" (inc gs) "-" ge)
                                                    :locator []
                                                    :lines [gs ge]
                                                    :content (slice-lines lines gs ge)}))
                                            gaps)
                            d-el (find-doc p)
                            s' (max cursor ps)
                            block {:kind (name (:selector-key p))
                                   :form (:form p)
                                   :title (:name p)
                                   :locator [(:locator p)]
                                   :docstring (:text d-el)
                                   :docstring-locator (when d-el [(:locator d-el)])
                                   :lines [ps pe]
                                   :content (slice-lines lines s' pe)}]
                        {:cursor (max cursor pe)
                         :raw-blocks (conj with-gaps block)}))
                    {:cursor 0 :raw-blocks []}
                    primaries)
            tail-gaps (when (< cursor total)
                        (non-blank-gap-runs lines cursor total))
            all-blocks (into raw-blocks
                             (map (fn [[gs ge]]
                                    {:kind "code"
                                     :title (str "Bloque L" (inc gs) "-" ge)
                                     :locator []
                                     :lines [gs ge]
                                     :content (slice-lines lines gs ge)}))
                             tail-gaps)]
        (vec (map-indexed (fn [idx b]
                            (assoc b :id (str "b-" idx) :index idx))
                          all-blocks))))))

(defn- lines-overlap?
  "True when two `[start end)` half-open line intervals overlap."
  [[s1 e1] [s2 e2]]
  (and (number? s1) (number? e1) (number? s2) (number? e2)
       (< s1 e2) (< s2 e1)))

(defn- same-locator?
  "Matches block locator vector against an anchor's declared `:locator`."
  [block-loc doc-loc anchor-loc]
  (or (= block-loc anchor-loc)
      (and (some? doc-loc) (= doc-loc anchor-loc))))

(defn- anchor-for-block?
  "True when resolved/declared anchor row `a` refers to `block` on `rel-path`."
  [rel-path block a]
  (let [ap (normalize-rel-path (get-in a [:anchor :path]))
        aloc (vec (or (get-in a [:anchor :locator]) []))]
    (and (= ap rel-path)
         (or (same-locator? (:locator block) (:docstring-locator block) aloc)
             (= (:block-locator block) aloc)
             (lines-overlap? (:lines block) (:lines a))))))

(defn- type-for-block?
  "True when typed validation row `tr` binds `block` (or its docstring) on `rel-path`."
  [rel-path block tr]
  (let [anc (get-in tr [:target :anchor])]
    (when (map? anc)
      (let [ap (normalize-rel-path (:path anc))
            aloc (vec (or (:locator anc) []))]
        (and (= ap rel-path)
             (or (same-locator? (:locator block) (:docstring-locator block) aloc)
                 (= (:block-locator block) aloc)
                 (lines-overlap? (:lines block) (:lines tr))))))))

(defn- serialize-type-row
  "Normalizes a validation/type-binding entry into plain data for JSON/EDN."
  [tr]
  {:type (:type tr)
   :target (:target tr)
   :binding-kind (some-> (:binding-kind tr) name)
   :target-kind (some-> (:target-kind tr) name)
   :valid? (boolean (:valid? tr true))
   :errors (vec (or (:errors tr) []))
   :lines (:lines tr)
   :at (:at tr)})

(defn decompose-document
  "Decomposes `rel-path` under `root` into ordered structural blocks correlated
   with AST compaction (`outline`), project anchors (`anchors-list`), and
   universal type validation rows (`type-results`). `:content-hash` is the
   lower-case hex SHA-256 of the exact bytes on disk, the value a later write
   passes back as `:expected-hash`."
  [host root db anchors-list type-results rel-path]
  (let [{:keys [abs rel kind]} (safe-project-path root rel-path {:must-exist? true})
        raw-bytes (try (fs/read-all-bytes abs)
                       (catch Exception e
                         (err/raise :author/unreadable (str "cannot read UTF-8 file: " rel) {:path rel :cause (ex-message e)})))
        content-hash (hash/sha256-hex raw-bytes)
        text (String. ^bytes raw-bytes "UTF-8")
        raw-lines (str/split (str/replace text "\r\n" "\n") #"\n" -1)
        line-count (if (and (seq raw-lines) (= "" (peek raw-lines)))
                     (dec (count raw-lines))
                     (count raw-lines))
        raw-blocks (case kind
                     "markdown" (markdown-blocks text)
                     "clojure" (clojure-blocks host text)
                     [{:id "b-0"
                       :index 0
                       :kind "text"
                       :title rel
                       :locator []
                       :lines [0 line-count]
                       :content (str/replace text #"\n+$" "")}])
        file-anchors (vec (filter #(= rel (normalize-rel-path (get-in % [:anchor :path])))
                                  (or anchors-list [])))
        file-types (->> (or type-results (db/typed-nodes db))
                        (filter #(= rel (normalize-rel-path (get-in % [:target :anchor :path]))))
                        (mapv serialize-type-row))
        blocks (mapv (fn [b]
                       (let [b-anchors (vec (filter #(anchor-for-block? rel b %) file-anchors))
                             b-types (vec (filter #(type-for-block? rel b %) file-types))]
                         (assoc b
                                :anchors b-anchors
                                :types b-types
                                :valid? (every? :valid? b-types))))
                     raw-blocks)
        outline (ast-compact/compact-ast host rel text)]
    {:path rel
     :kind kind
     :content text
     :content-hash content-hash
     :line-count line-count
     :blocks blocks
     :outline outline
     :anchors file-anchors
     :types file-types}))

(defn recompose-document
  "Recomposes a sequence of edited block maps `[{:content s} ...]` into file text."
  [_kind blocks]
  (let [parts (into []
                    (comp (map #(str/trimr (str (or (:content %) (:text %) ""))))
                          (remove str/blank?))
                    blocks)]
    (if (empty? parts)
      ""
      (str (str/join "\n\n" parts) "\n"))))

(defn- write-atomic!
  "Atomically writes UTF-8 `text` to `abs-path` creating parent directories."
  [abs-path text]
  (fs/create-dirs (fs/parent abs-path))
  (let [tmp (fs/path (fs/parent abs-path) (str "." (fs/file-name abs-path) ".tmp-" (System/nanoTime)))]
    (try
      (spit (str tmp) text)
      (try
        (fs/move tmp abs-path {:replace-existing true :atomic-move true})
        (catch Exception _
          (fs/move tmp abs-path {:replace-existing true})))
      (finally
        (fs/delete-if-exists tmp)))))

(defn file-hash
  "Lower-case hex SHA-256 of the exact bytes of `abs-path`, or nil when no
   regular file exists there."
  [abs-path]
  (when (fs/regular-file? abs-path)
    (hash/sha256-hex (fs/read-all-bytes abs-path))))

(defn check-expected-hash!
  "Raises `:authoring/conflict` with `{:path :expected :actual}` when
   `expected-hash` is given and differs from the current hash of `abs-path`
   (nil when the file does not exist). Without `expected-hash` it does nothing."
  [abs-path rel expected-hash]
  (when (some? expected-hash)
    (let [actual (file-hash abs-path)]
      (when-not (= (str expected-hash) actual)
        (err/raise :authoring/conflict
                   (str "file changed on disk since it was read: " rel)
                   {:path rel :expected (str expected-hash) :actual actual})))))

(defn declaration-files
  "Sorted relative paths of every `*.clj` under `<root>/kimun/` (any depth),
   the set a project session loads its declarations from."
  [root]
  (let [dir (fs/path root "kimun")]
    (if (fs/directory? dir)
      (->> (fs/glob dir "**.clj")
           (filter fs/regular-file?)
           (map #(normalize-rel-path (str (fs/relativize root %))))
           sort
           vec)
      [])))

(defn declaration-target?
  "True when normalized relative path `rel` is a declaration file
   (`kimun/**/*.clj`)."
  [rel]
  (and (str/starts-with? rel "kimun/") (str/ends-with? rel ".clj")))

(defn check-declarations!
  "Reads the project's declarations as they would be with `text` written to
   `rel` (a `kimun/**/*.clj` path): the files of `declaration-files` with `rel`
   replaced or added in memory, through `kimun.surface.declare/read-project`.
   Returns the read results; a project that no longer reads raises that
   `declare/*` error unchanged. Writes nothing."
  [root rel text]
  (let [others (remove #(= rel %) (declaration-files root))
        files (into [{:file rel :text text}]
                    (map (fn [f] {:file f :text (slurp (str (fs/path root f)))}))
                    others)]
    (declare/read-project files)))

(defn- over-seen-version
  "The text to write for `text`, edited over the version `base` that was seen
   (docs/v2/principios.md, \"Editar\"), as `{:text t :merged? bool}`. Without
   `expected-hash`, or when the file still has that hash, `text` as is. When it
   changed and `base` is a string, the three-way merge of `base`, `text` and
   the file as it is now: changes elsewhere are kept (`:merged? true`); a clash
   raises `:authoring/conflict` with `{:path :expected :actual :conflicts}` and
   writes nothing. Without `base`, or with the file gone, `:authoring/conflict`
   with `{:path :expected :actual}`."
  [abs rel expected-hash base text]
  (let [raw (when (and (some? expected-hash) (fs/regular-file? abs)) (fs/read-all-bytes abs))
        actual (when raw (hash/sha256-hex raw))]
    (cond
      (or (nil? expected-hash) (= (str expected-hash) actual))
      {:text text :merged? false}

      (or (not (string? base)) (nil? raw))
      (check-expected-hash! abs rel expected-hash)

      :else
      (let [{:keys [merged conflicts]} (merge/merge3 base text (String. ^bytes raw "UTF-8"))]
        (when (seq conflicts)
          (err/raise :authoring/conflict
                     (str "file changed on disk on the same lines since it was read: " rel)
                     {:path rel :expected (str expected-hash) :actual actual :conflicts conflicts}))
        {:text merged :merged? true}))))

(defn save-document!
  "Safely saves `:content` or `:blocks` to `rel-path` under `root`. Rejects path
   escapes and protected directories (`.git`, `.kimun`). With `:expected-hash`
   (the `:content-hash` read earlier) and the file no longer having that hash:
   with `:base` (the text read earlier) the edit is merged by lines over the
   current file (`over-seen-version`), keeping changes made elsewhere, and
   overlapping changes raise `:authoring/conflict` with `:conflicts`; without
   `:base` it raises `:authoring/conflict`. Either way nothing is written on a
   conflict. A `kimun/**/*.clj` target is checked first, on the text to be
   written, with `check-declarations!` (unless the caller already did,
   `:declarations-checked true`): if the project would no longer read, the
   `declare/*` error propagates and nothing is written. Returns
   `{:path :kind :bytes :line-count :merged}`, `:merged` true when the written
   text is such a merge."
  [root rel-path {:keys [content blocks expected-hash base declarations-checked]}]
  (let [{:keys [abs rel kind]} (safe-project-path root rel-path {:must-exist? false})
        own-text (cond
                   (string? content) content
                   (sequential? blocks) (recompose-document kind blocks)
                   :else (err/raise :author/invalid-body
                                    "save-document! requires string :content or sequential :blocks"
                                    {:path rel}))
        {final-text :text merged? :merged?} (over-seen-version abs rel expected-hash base own-text)
        _ (when (and (declaration-target? rel) (or merged? (not declarations-checked)))
            (check-declarations! root rel final-text))
        bytes-len (alength (.getBytes ^String final-text "UTF-8"))
        lines (str/split-lines final-text)]
    (write-atomic! abs final-text)
    {:path rel
     :kind kind
     :bytes bytes-len
     :line-count (if (empty? final-text) 0 (count lines))
     :merged merged?}))
