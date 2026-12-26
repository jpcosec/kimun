(ns kimun.typed-document.patch
  "Edits fields of an existing Markdown document by their text spans: a frontmatter
   key, the `# ` heading or a `## Title` section. Every other byte stays; what
   cannot be located without doubt raises and nothing is returned."
  (:require [clj-yaml.core :as yaml]
            [clojure.string :as str]
            [clojure.walk :as walk]
            [kimun.extractor.interface :as extractor]
            [kimun.kernel.interface.err :as err]
            [kimun.markdown.interface.blocks :as blocks]))

(defn- unlocated! [k why]
  (err/raise :projection/field-unlocated
             (str "field `" k "` cannot be edited in place: " why "; nothing was written")
             {:field k}))

(defn- norm
  "`v` as compared between a written and a read value."
  [v]
  (walk/postwalk (fn [x]
                   (cond (map? x) (into {} (map (fn [[k v]] [(if (keyword? k) (name k) (str k)) v])) x)
                         (seq? x) (vec x)
                         (string? x) (str/trim (str/replace x "\r\n" "\n"))
                         :else x))
                 v))

(defn- blank-value? [v] (or (nil? v) (= "" v) (and (coll? v) (empty? v))))

(defn- bare [^String line]
  (cond-> line (str/ends-with? line "\r") (subs 0 (dec (count line)))))

(defn- splice
  "`lines` with `[from to)` replaced by `new-lines`, in the line ending of the file."
  [lines from to new-lines]
  (let [cr (if (str/ends-with? (str (first lines)) "\r") "\r" "")]
    (vec (concat (subvec lines 0 from) (map #(str % cr) new-lines) (subvec lines to)))))

;; ------------------------------------------------------------------ frontmatter

(defn- front-range
  "`[start end]`: the line after the opening `---` and the closing one, or nil."
  [lines]
  (when (= "---" (str/trimr (str (first lines))))
    (some (fn [i] (when (= "---" (str/trimr (nth lines i))) [1 i]))
          (range 1 (count lines)))))

(defn- front-map [lines]
  (if-let [[s e] (front-range lines)]
    (let [m (yaml/parse-string (str/join "\n" (map bare (subvec lines s e))) :keywords false)]
      (into {} m))
    {}))

(defn- key-line? [k line]
  (let [q (java.util.regex.Pattern/quote k)]
    (boolean (re-find (re-pattern (str "^(?:" q "|\"" q "\"|'" q "')[ \\t]*:(?:[ \\t]|$)")) (bare line)))))

(defn- continuation? [line]
  (let [l (bare line)]
    (or (str/blank? l) (re-find #"^(?:[ \t]|-(?:[ \t]|$)|#)" l))))

(defn- key-span
  "`[from to)` of the lines of top-level key `k` inside the frontmatter, or nil."
  [lines k]
  (when-let [[s e] (front-range lines)]
    (let [at (filterv #(key-line? k (nth lines %)) (range s e))]
      (when (next at) (unlocated! k "the frontmatter has the key more than once"))
      (when-let [from (first at)]
        (let [to (loop [j (inc from)] (if (and (< j e) (continuation? (nth lines j))) (recur (inc j)) j))
              ;; blank lines and column-0 comments at the end belong to what follows
              to (loop [j to] (if (and (> j (inc from)) (re-find #"^(?:#.*|\s*)$" (bare (nth lines (dec j))))) (recur (dec j)) j))]
          [from to])))))

(defn- has-comment?
  "True when a line of the YAML `span` carries a comment."
  [span]
  (let [parse #(try (yaml/parse-string (str/join "\n" %) :keywords false) (catch Exception _ ::bad))
        whole (parse span)]
    (boolean (some (fn [i]
                     (let [l (nth span i)]
                       (when-let [[_ before] (re-matches #"(.*?)(?:^|[ \t])#.*" l)]
                         (= whole (parse (assoc span i before))))))
                   (range (count span))))))

(defn- yaml-lines
  "`k: v` as YAML lines, in the style (flow or block, item indent) of `old`."
  [k v old]
  (let [flow? (and (coll? v) (or (empty? v) (some->> (first old) (re-find #":[ \t]*[\[{]"))))
        text (yaml/generate-string (array-map k v) :dumper-options {:flow-style (if flow? :flow :block)})
        text (str/trimr (cond-> text
                          (and flow? (str/starts-with? text "{")) (-> str/trimr (subs 1 (dec (count (str/trimr text)))))))
        lines (str/split-lines text)
        indent (some #(second (re-find #"^([ \t]*)-(?:[ \t]|$)" %)) (rest (map bare old)))]
    (if (and (seq indent) (sequential? v) (not flow?))
      (into [(first lines)] (map #(str indent %) (rest lines)))
      (vec lines))))

(defn- set-front
  "`lines` with the frontmatter key `k` set to `v` (removed when nil)."
  [lines k v]
  (let [[_ e] (or (front-range lines) (unlocated! k "the document has no frontmatter"))
        [from to] (or (key-span lines k) [e e])
        old (map bare (subvec lines from to))]
    (when (has-comment? (vec old)) (unlocated! k "its lines carry a YAML comment"))
    (splice lines from to (if (nil? v) [] (yaml-lines k v old)))))

;; ------------------------------------------------------------------ body

(defn- parsed [lines]
  (vec (blocks/parse (str/join "\n" (map bare lines)))))

(defn- level
  "The level of the heading block `b` (its `:tag`, `h1`…`h6`)."
  [b]
  (parse-long (subs (:tag b) 1)))

(defn- trim-end
  "`to` moved up over the blank lines before it."
  [lines from to]
  (loop [j to] (if (and (> j from) (str/blank? (nth lines (dec j)))) (recur (dec j)) j)))

(defn- region-text [lines from to]
  (str/trim (str/join "\n" (map bare (subvec lines from to)))))

(defn- title-heading [bs]
  (let [hs (filterv #(and (= "heading" (:type %)) (= 1 (level %))) bs)]
    (when (= 1 (count hs)) (first hs))))

(defn- prompts
  "The literal paragraphs of the template section `title`."
  [template title]
  (let [bs (vec (blocks/parse template))]
    (->> bs
         (drop-while #(not (and (= "heading" (:type %)) (= title (str/trim (blocks/text-of %))))))
         rest
         (take-while #(not= "heading" (:type %)))
         (remove #(str/includes? (str (blocks/text-of %)) "⸢"))
         (map #(str/trim (str (blocks/text-of %))))
         set)))

(defn- section
  "`{:from :to :blocks}`: where the value of section `title` is, past its heading
   and the prompt of the template."
  [lines template k title]
  (let [bs (parsed lines)
        hits (filterv (fn [i] (let [b (nth bs i)]
                                (and (= "heading" (:type b)) (= title (str/trim (blocks/text-of b))))))
                      (range (count bs)))
        _ (when-not (= 1 (count hits))
            (unlocated! k (str "the document has " (count hits) " `" title "` headings")))
        h (nth bs (first hits))
        after (subvec bs (inc (first hits)))
        inside (vec (take-while #(not (and (= "heading" (:type %)) (<= (level %) (level h)))) after))
        lit (prompts template title)
        head (vec (take-while #(and (= "paragraph" (:type %)) (contains? lit (str/trim (str (blocks/text-of %))))) inside))
        value (subvec inside (count head))]
    {:anchor (second (:map (or (peek head) h)))
     :blocks value
     :from (some-> (first value) :map first)
     :to (some->> (peek value) :map second (trim-end lines (first (:map (first value)))))}))

(defn- insert-after
  "`new-lines` as a paragraph of their own after line `at`."
  [lines at new-lines]
  (let [at (trim-end lines 0 at)
        next-blank? (and (< at (count lines)) (str/blank? (nth lines at)))
        more? (some (complement str/blank?) (subvec lines (min (count lines) (inc at))))]
    (splice lines at (+ at (if next-blank? 1 0))
            (concat [""] new-lines (when (or more? next-blank?) [""])))))

(defn- remove-region [lines from to]
  (let [to (if (and (< to (count lines)) (str/blank? (nth lines to))) (inc to) to)]
    (splice lines from to [])))

(defn- value-lines [k v]
  (when-not (string? v)
    (when (coll? v) (unlocated! k "a section holds text or a list")))
  (str/split-lines (str/trim (str/replace (str v) "\r\n" "\n"))))

(defn- list-lines
  "The items `v` written with the marker of the list line `first-line`."
  [v first-line]
  (let [[_ indent marker] (or (re-find #"^([ \t]*)([-*+]|\d+[.)])(?:[ \t]|$)" (str first-line)) [nil "" "-"])
        ordered (re-find #"^(\d+)([.)])" marker)]
    (vec (mapcat (fn [i item]
                   (let [m (if ordered (str (+ (parse-long (nth ordered 1)) i) (nth ordered 2)) marker)
                         pad (apply str (repeat (+ (count indent) (count m) 1) " "))
                         [a & more] (str/split-lines (str/trim (str item)))]
                     (cons (str indent m " " a) (map #(str pad %) more))))
                 (range) v))))

(defn- set-section
  [lines template {:keys [key title single?]} old v]
  (let [{:keys [anchor from to] :as s} (section lines template key title)]
    (if (or (not single?) (sequential? v))
      (let [lst (first (filter #(#{"bullet_list" "ordered_list"} (:type %)) (:blocks s)))
            [a b] (when lst [(first (:map lst)) (trim-end lines (first (:map lst)) (second (:map lst)))])]
        ;; an empty item (`- ` under the prompt) is no value
        (when (and lst (not= (remove str/blank? (norm (mapv #(str (blocks/text-of %)) (:children lst))))
                             (remove str/blank? (norm (vec old)))))
          (unlocated! key "the list in the section is not the value read from it"))
        (cond
          (and lst (seq v)) (splice lines a b (list-lines v (bare (nth lines a))))
          lst (remove-region lines a b)
          (not (blank-value? old)) (unlocated! key "no list found in the section")
          (seq v) (insert-after lines (or to anchor) (list-lines v nil))
          :else lines))
      (let [present (if from (region-text lines from to) "")]
        (when (not= present (norm (str (or old ""))))
          (unlocated! key "the section holds more than the value read from it"))
        (cond
          (and from (blank-value? v)) (remove-region lines from to)
          from (splice lines from to (value-lines key v))
          (blank-value? v) lines
          :else (insert-after lines anchor (value-lines key v)))))))

(defn- set-title
  [lines k old v]
  (when (or (not (string? v)) (str/blank? v) (str/includes? v "\n"))
    (unlocated! k "a title is one line of text"))
  (let [front? (some? (key-span lines k))
        lines (if front? (set-front lines k v) lines)
        h (title-heading (parsed lines))]
    (cond
      (and h (= (norm (str (blocks/text-of h))) (norm (str old))))
      (splice lines (first (:map h)) (inc (first (:map h))) [(str "# " (str/trim v))])
      front? lines
      :else (unlocated! k "there is no single `# ` heading with its value"))))

;; ------------------------------------------------------------------ VALUE tokens

(def ^:private json-string
  "A whole JSON string between double quotes."
  #"\"(?:[^\"\\\p{Cntrl}]++|\\.)*+\"")

(defn- text-field?
  "True when the field of `spec` holds one free text."
  [{:keys [single? datatype in] cls :class}]
  (boolean (and single? (empty? in) (not cls) (contains? #{nil "xsd:string"} datatype))))

(defn read-token
  "The value of the VALUE token `raw` for field `spec`. In a text field it is the
   token itself, unless the whole token is a JSON string between double quotes;
   in any other field it is read as JSON or YAML. Raises `:projection/bad-value`
   when it cannot be read without dropping part of it."
  [{:keys [key] :as spec} raw]
  (let [bad (fn [why]
              (err/raise :projection/bad-value
                         (str "field `" key "`: " why " VALUE `" raw "`; nothing was written")
                         {:field key :value raw}))
        parse (fn [s] (try (yaml/parse-string s :keywords false)
                           (catch Exception e (bad (str "cannot read as JSON or YAML (" (ex-message e) ")")))))]
    (if (text-field? spec)
      (if (re-matches json-string raw) (parse raw) raw)
      (let [v (parse raw)]
        (when (has-comment? (str/split-lines raw))
          (bad "YAML would drop as a comment part of the"))
        (if (instance? java.util.Date v)
          (str/trim raw)
          (walk/postwalk (fn [x]
                           (cond (map? x) (into {} (map (fn [[k v]] [(if (keyword? k) (name k) (str k)) v])) x)
                                 (seq? x) (vec x)
                                 :else x))
                         v))))))

;; ------------------------------------------------------------------ patch

(defn- unix
  "`v` with LF line endings in every string."
  [v]
  (walk/postwalk #(if (string? %) (str/replace % "\r\n" "\n") %) v))

(defn- textual? [v] (or (string? v) (and (sequential? v) (every? string? v))))

(defn patch
  "`text` with the fields of `changes` (`{key value}`, nil removes) set by their
   spans; `specs` are the projection's field entries by `:key` and `coerce` is
   `(fn [spec value])`, the value to write. A value the document already has
   changes nothing. The text of a key in `exact` must read back as given, spaces
   included, or nothing is written."
  [template specs coerce text changes exact]
  (if (str/starts-with? text "\ufeff")
    ;; the byte order mark is not part of the first line, and stays where it is
    (str "\ufeff" (patch template specs coerce (subs text 1) changes exact))
    (let [read #(extractor/extract-raw template %)
          exact? (fn [k v] (and (contains? exact k) (textual? v)))
          same? (fn [k a b] (if (exact? k a) (= (unix a) (unix b)) (= (norm a) (norm b))))
          old (read text)
          old-front (front-map (vec (str/split text #"\n" -1)))
          todo (keep (fn [[k v]]
                       (let [spec (get specs k)
                             front? (= :frontmatter (:placement spec))
                             present? (contains? (if front? old-front old) k)
                             before (get old k)]
                         (when-not (if (nil? v)
                                     (not present?)
                                     (and present? (same? k v before)))
                           (let [w (when (some? v) (coerce spec v))]
                             (when-not (and present? (same? k w before))
                               [spec before w])))))
                     changes)]
      (if (empty? todo)
        text
        (let [lines (reduce (fn [lines [{:keys [key placement] :as spec} before v]]
                              (case placement
                                :frontmatter (set-front lines key v)
                                :title (set-title lines key before v)
                                :section (set-section lines template spec before v)
                                (unlocated! key (str "placement " placement " has no span"))))
                            (vec (str/split text #"\n" -1))
                            todo)
              out (str/join "\n" lines)
              now (read out)
              ks (map (comp :key first) todo)
              others (fn [m] (into {} (remove (comp blank-value? val)) (norm (apply dissoc m ks))))]
          (when-not (= (others old) (others now))
            (unlocated! (str/join ", " ks) "writing it would change how other fields read"))
          (when-not (= (others old-front) (others (front-map lines)))
            (unlocated! (str/join ", " ks) "writing it would change other frontmatter keys"))
          (doseq [[{:keys [key placement title single?]} _ v] todo
                  :when (and (= :section placement) single? (string? v) (not (blank-value? v)))
                  :let [{:keys [from to]} (section lines template key title)]]
            (when-not (and from (= (unix (str/trim v)) (region-text lines from to)))
              (unlocated! key "the section cannot hold it: part of it would read as outside the section")))
          (doseq [[{:keys [key placement]} _ v] todo
                  :let [got (if (= :frontmatter placement) (get (front-map lines) key) (get now key))]]
            (when-not (or (= (norm got) (norm v))
                          (and (blank-value? got) (blank-value? v))
                          ;; YAML reads a written date back as a date
                          (and (instance? java.util.Date got) (= (norm (get now key)) (norm v))))
              (unlocated! key "the written value does not read back"))
            (when (and (exact? key v)
                       (not (or (= (unix (get now key)) (unix v))
                                (and (blank-value? (get now key)) (blank-value? v)))))
              (unlocated! key "the document cannot hold this text unaltered")))
          out)))))
