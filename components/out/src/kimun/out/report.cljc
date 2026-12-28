(ns kimun.out.report
  "The answers of `declare about`, `declare without` and `publications` as a text someone
   who does not know kimun reads: one row per statement or per backing, ids shortened,
   nothing cut without saying so. Each function takes the `:data` of its answer and
   returns the text `--format text` prints (`:report`). Pure."
  (:require [clojure.string :as str]))

(def id-length
  "The characters of an id a text shows. `declare about --proposition` and `declare
   without --proposition` take an id shortened so."
  12)

(def anchor-lines-counted
  "How the `:lines` of an anchor count, said in the answer of `declare anchors`."
  "the :lines of an anchor are positions between lines counted from 0, the second one where the next line begins: [6 7] is the seventh line alone. `declare about` and (backing) count the lines themselves from 1 with the last one included: that same line is [7 7]")

(def lines-counted
  "How the lines of a backing are counted, said wherever an answer has them."
  "lines are counted from 1 and the last one is included: [7 7] is line 7 alone. `declare anchors` and (anchors) count from 0 and leave the last one out ([6 7] is that same line), as the RDF export does in its `line=6,7` (RFC 5147)")

(defn with
  "`data` with the entries `kvs` after its own, in the order it has: an answer is read in
   the order it was written, and its text comes last."
  [data & kvs]
  (apply array-map (concat (mapcat identity data) kvs)))

(defn reported
  "The answer of the keys and values `kvs`, in that order, with `:report`: its text by `text-of`."
  [text-of kvs]
  (let [data (apply array-map kvs)]
    (with data :report (text-of data))))

(defn short-id
  "`id` cut to `id-length` characters."
  [id]
  (let [s (str id)]
    (subs s 0 (min id-length (count s)))))

(defn- commit-text [commit]
  (when commit (subs (str commit) 0 (min 7 (count (str commit))))))

(defn publication-text
  "A publication in a few words: `publication 2 (commit 1223a84)`."
  [{:keys [n commit]}]
  (str "publication " n (when commit (str " (commit " (commit-text commit) ")"))))

(defn- pad
  [s n]
  (let [s (str s)]
    (str s (apply str (repeat (max 0 (- n (count s))) " ")))))

(defn table
  "The lines of a table: `headers`, then one line per row of `rows` (vectors of cells),
   each column as wide as its longest cell and the last one left as it is."
  [indent headers rows]
  (let [rows (mapv #(mapv str %) rows)
        widths (mapv (fn [i] (apply max (map #(count (nth % i)) (cons headers rows))))
                     (range (count headers)))
        line (fn [cells]
               (str/trimr
                (str indent
                     (str/join "  " (map-indexed (fn [i c] (if (= i (dec (count cells))) c (pad c (nth widths i))))
                                                 cells)))))]
    (cons (line headers) (map line rows))))

(defn part-text
  "The part of a file as it is read: `whole file`, or its steps joined by ›."
  [part]
  (if (empty? part)
    "whole file"
    (str/join " › "
              (map (fn [step]
                     (cond
                       (and (sequential? step) (every? string? step)) (str/join " › " step)
                       (and (map? step) (:type step) (:n step) (= 2 (count step))) (str (name (:type step)) " " (:n step))
                       (string? step) step
                       :else (pr-str step)))
                   part))))

(defn- lines-text [[from to]]
  (cond (nil? from) nil
        (= from to) (str "line " from)
        :else (str "lines " from "-" to)))

(def ^:private status-text
  {:resolved "found now, unchanged"
   :changed "found now, CHANGED since the commit kimun compares with"
   :missing "NOT FOUND now"})

(def ^:private text-lines
  "The lines of the text of a backing a report shows before it says how many are left."
  8)

(defn- quoted
  "The lines of `text` as a quotation under a backing."
  [indent text]
  (when (seq (str text))
    (let [ls (str/split-lines (str text))
          shown (take text-lines ls)]
      (concat (map #(str indent "| " %) shown)
              (when (< text-lines (count ls))
                [(str indent "| (" (- (count ls) text-lines) " more lines: --format json has them all under :text)")])))))

(defn- backing-lines
  "The lines of one backing `row` (of `(backing)`): where, how it stands, since when, and
   what it says. `then` is the publication whose files the row was read from, for a
   backing of the past."
  [indent {:keys [file part lines status since text text-cut pending]} then]
  (concat
   [(str indent
         (str/join " · "
                   (remove nil?
                           [file
                            (part-text part)
                            (lines-text lines)
                            (if then
                              (if (= :missing status)
                                "its text at that commit could not be read"
                                (str "as the file was at " (publication-text then)))
                              (str (get status-text status (str status)) (when pending " (re-anchored, waiting to be marked as seen)")))
                            (when since (str "said since " (publication-text since)))])))]
   (quoted (str indent "    ") text)
   (when text-cut [(str indent "    (the text is longer than what an answer carries; it was cut at 2000 characters)")])))

(defn- places [declared-at]
  (str/join ", " declared-at))

(declare statement-table)

(defn- marked-table
  "`statement-table` of `statements` with one more column, `in force`, when `out` (the ids
   of the ones that are not: the `:not-in-force` of the answer) names any of them."
  [statements {:keys [rules not-yet-said] sts :statements}]
  (let [out (into (set (:ids not-yet-said)) (map :id) (concat rules sts))]
    (if (some #(contains? out (:id %)) statements)
      (statement-table statements "in force" #(if (contains? out (:id %)) "no" "yes"))
      (statement-table statements))))

(defn- statement-table
  "The lines of the table of `statements` (`{:statement :context :sources :declared-at
   :id}`), with what `extra` says of each in one more column named `extra-header`."
  ([statements] (statement-table statements nil nil))
  ([statements extra-header extra]
   (table "  "
          (cond-> ["id" "context" "read from" "declared at"] extra-header (conj extra-header) true (conj "statement"))
          (for [{:keys [id context sources declared-at statement] :as st} statements]
            (cond-> [(short-id id) (or context "-") (if (seq sources) (str/join ", " sources) "-") (if (seq declared-at) (places declared-at) "-")]
              extra-header (conj (extra st))
              true (conj statement))))))

(def ^:private id-note
  (str "ids are shortened to " id-length " characters; `--proposition ID` and the forms of eval that take prop:ID take them so, and --format json has them whole"))

;; ---------------------------------------------------------------------------
;; the properties of a statement or of a name (`kimun.proposition.properties`)

(def ^:private how-text
  {"observed" "a reader read it from a source"
   "declared" "written in a declaration file"
   "calculated" "calculated by kimun"
   "proposed" "proposed, not declared yet"})

(defn- brought-detail
  "What a text adds to one property a statement brings."
  [{:keys [property value lines parts from publication]}]
  (case property
    "context" "its context of origin: the declaration file it was written in"
    "how" (get how-text value "")
    "by" "who signed it"
    "reader" "the (reading …) that read it: declaration file and line"
    "declared-at" (str (if (= 1 (count lines)) "line " "lines ") (str/join ", " lines))
    "source" (str/join " ; " (map #(str/join " · " (remove nil? [(part-text (:part %)) (lines-text (:lines %))])) parts))
    "source-language" (str "deduced from " from)
    "said-since" (str (publication-text publication) " · " (:at publication)
                      ": the when of a statement is the publication where kimun saw it")
    ""))

(defn- written-table
  "The lines of the table of the properties somebody wrote (`rows`), each with who wrote it."
  [rows]
  (table "  " ["property" "value" "written by" "declared at" "said since" "id"]
         (for [{:keys [property value by declared-at since id]} rows]
           [property value (or by "nobody signed it") (str (:file declared-at) ":" (:line declared-at))
            (if since (publication-text since) "no publication yet") (short-id id)])))

(def ^:private written-note
  "each one is a statement of its own, with who wrote it")

(defn- sharing-line
  "The line that names the query for the statements that share the first of the `pairs`."
  [pairs]
  (when (seq pairs)
    (str "the statements that share them: `kimun declare sharing "
         (str/join " " (map (fn [[k v]] (str k "=" v)) pairs)) "`")))

(defn- statement-properties
  "The lines of the properties of one statement (`properties`, of `declare about
   --proposition`): what it brings by how it was said apart from what was written about it."
  [{:keys [brought written shortened]} certainty]
  (concat
   ["" "its properties (a context is the properties a series of statements share; the rules read the ones of validity: deprecated, until, replaced by, while):"
    ""
    "brought by how it was said (read from the statement itself; nobody wrote them):"]
   (if (seq brought)
     (table "  " ["property" "value" ""] (map (juxt :property :value brought-detail) brought))
     ["  none: the project does not say it now"])
   (when (and (seq brought) (not (some #(= "said-since" (:property %)) brought)))
     [(str "  said-since: not known" (when-not (:said-since certainty) ": no publication of the database of this project says it yet, or the answer was made without it"))])
   [""]
   (if (seq written)
     (cons (str "written about it (" (count written) "; " written-note "):") (written-table written))
     ["written about it: nothing yet. How to write of what it speaks, through which channel it arrived and until when it holds: `kimun help declare`"])
   (when (seq shortened)
     (concat ["" (str (count shortened) (if (= 1 (count shortened)) " statement names" " statements name")
                      " the start of its id. In a declaration file an id goes whole (64 characters, as above): they are properties of no statement")]
             (table "  " ["property" "value" "written as" "declared at" "id"]
                    (for [{:keys [property value given declared-at id]} shortened]
                      [property value (str "prop:" given) (str (:file declared-at) ":" (:line declared-at)) (short-id id)]))))
   (when-let [line (sharing-line (concat (take 1 (keep #(when (= "context" (:property %)) ["context" (:value %)]) brought))
                                         (take 1 (keep #(when (= "source" (:property %)) ["source" (:value %)]) brought))
                                         (take 1 (map (juxt :property :value) written))))]
     ["" line])))

(defn- name-properties
  "The lines of what is said about the name `term` (`properties`, of `declare about TERM`)."
  [term {:keys [written origin]}]
  (concat
   (when origin
     [(str term " is a context of origin: " (:statements origin) (if (= 1 (:statements origin)) " statement was" " statements were")
           " written under it (" (str/join ", " (:files origin)) ") · `kimun declare sharing context=" term "`")
      ""])
   (when (seq written)
     (concat [(str "said about " term " (" (count written) "; " written-note "):")]
             (written-table written)
             [""]))))

(defn sharing
  "The text of the answer of `declare sharing` (`data`, with `:statements` the results told
   as statements)."
  [{:keys [properties statements not-in-force left-lines]}]
  (str/join
   "\n"
   (concat
    [(str "kimun declare sharing " (str/join " " (map #(str (:property %) "=" (:value %)) properties))
          " — the statements that have every one of these properties")
     ""
     "A context is the properties a series of statements share: the ones each brings by how it was said"
     "and the ones somebody wrote about it. Nothing was written, no rule ran, and it says nothing of"
     "whether a statement holds."
     ""]
    (if (seq statements)
      (cons (str (count statements) (if (= 1 (count statements)) " statement has them:" " statements share them:"))
            (marked-table statements not-in-force))
      ["no statement has them all"])
    (when (seq left-lines) (cons "" left-lines))
    ["" "the properties of one statement: `kimun declare about --proposition ID`" "" id-note])))

;; ---------------------------------------------------------------------------
;; declare about

(defn- stands-lines
  "How a statement stands, from its `certainty`."
  [{:keys [state supports said-since last-said stopped-at history pending]}]
  (case state
    (:firm :moved :loose)
    [(str "stands      " (name state) ": "
          (case state
            :firm "every source that backs it is found now and unchanged"
            :moved "some of the sources that back it are found unchanged and some are not"
            :loose "none of the sources that back it is found unchanged")
          (when pending " (only because of re-anchored supports waiting to be marked as seen)")
          " · " (count supports) (if (= 1 (count supports)) " backing" " backings")
          (when said-since (str " · said since " (publication-text said-since))))]
    :not-said
    (concat
     ["stands      not said now: no source says it. That is not that it is false"]
     (cond
       (= :unavailable history) ["            since when is not known: this answer was made without the database of the project"]
       (= :unpublished stopped-at) [(str "            said since " (publication-text said-since) "; the last publication still says it: the files changed after it")]
       :else [(str "            said from " (publication-text said-since) " to " (publication-text last-said)
                   "; it stopped at " (publication-text stopped-at))])
     (when (sequential? history)
       (cons "history     one line per publication where that changed:"
             (for [{:keys [publication said sources]} history]
               (str "            " (publication-text publication) ": "
                    (if said (str "said, read from " (str/join ", " sources)) "not said"))))))
    :never-said ["stands      never said: no publication of the database of this project said it (they start when the database was made)"]
    []))

(defn about
  "The text of the answer of `declare about` (`data`, with `:statements` the results told
   as statements)."
  [{:keys [term path proposition results statements backing certainty last-backing target properties not-in-force left-lines] :as data}]
  (let [by-id (into {} (map (juxt :id identity)) statements)
        backs (fn [row]
                (let [id (some-> (:of row) (str/replace-first #"^prop:" ""))
                      st (get by-id id)]
                  (str "backs " (if st (str (short-id id) " " (:statement st) (when (:context st) (str " [" (:context st) "]"))) (:of row))
                       (when (:declared-at row) (str " · the statement that joins them is declared at " (:file (:declared-at row)) ":" (:line (:declared-at row)))))))]
    (str/join
     "\n"
     (concat
      (cond
        proposition
        (concat
         [(str "kimun declare about --proposition " (short-id proposition) " — one statement, how it stands and what backs it")
          ""
          (str "statement   " (or (:statement target) (:statement certainty) "(the project does not say it now)"))]
         (when-let [c (or (:context target) (:context certainty))] [(str "context     " c)])
         [(str "id          " proposition)]
         (when (seq (:declared-at target)) [(str "declared at " (places (:declared-at target)))])
         (when (seq (:sources target)) [(str "read from   " (str/join ", " (:sources target)))])
         (stands-lines certainty)
         (when-let [row (some #(when (= proposition (:id %)) %) (concat (:rules not-in-force) (:statements not-in-force)))]
           [(str "in force    no" (when-let [on (:as-of not-in-force)] (str ", on " on)) ": " (:because row))
            "            it is still said, with its sources; it is not counted when kimun judges. Not in force is not false"])
         (when (some #{proposition} (:ids (:not-yet-said not-in-force)))
           [(str "in force    no, on " (:as-of not-in-force) ": kimun had not seen it yet")])
         [""]
         (if (seq backing)
           (concat
            [(str "backed by " (count backing) (if (= 1 (count backing)) " source" " sources") " (lines counted from 1, the last one included):")]
            (mapcat #(backing-lines "  " % nil) backing))
           ["backed by no source now"])
         (when last-backing
           (concat
            [""
             (str "what backed it at " (publication-text (:publication last-backing)) ", the last one that said it"
                  " (part, lines and text as each file was at the commit of that publication):")]
            (if (seq (:backing last-backing))
              (mapcat #(backing-lines "  " % (:publication last-backing)) (:backing last-backing))
              ["  nothing: no statement of that publication joined it to a part of a file"])))
         (when properties (statement-properties properties certainty))
         (when (seq statements)
           (concat ["" (str (count results) " statements name it (the ones that join it to its sources and the ones written about it among them):")]
                   (marked-table (remove #(= proposition (:id %)) statements) not-in-force)))
         (when (seq left-lines) (cons "" left-lines))
         (when (seq backing)
           ["" (str "if a source stopped saying it: `kimun declare without --path FILE --proposition " (short-id proposition) "`")]))

        path
        (concat
         [(str "kimun declare about --path " path " — what the project says from this file")
          ""]
         (if (seq statements)
           (concat [(str (count statements) " statements are read from it or name a part of it:")]
                   (statement-table statements))
           ["no statement is read from it or names it"])
         (when (seq backing)
           (concat
            [""
             (str (count backing) (if (= 1 (count backing)) " part of it backs a statement" " parts of it back a statement")
                  " (lines counted from 1, the last one included):")]
            (mapcat #(concat (backing-lines "  " % nil) [(str "      " (backs %))]) backing)))
         [""
          "why one of them holds: `kimun declare about --proposition ID`"
          (str "if this file stopped saying it: `kimun declare without --path " path "`")])

        :else
        (concat
         [(str "kimun declare about " term " — the statements that name it" (when-not (:exact data) " or a more specific term"))
          ""]
         (name-properties term properties)
         (if (seq statements)
           (concat [(str (count statements) " statements:")]
                   (marked-table statements not-in-force))
           ["no statement names it; the names there are: `kimun declare terms`"])
         (when (seq left-lines) (cons "" left-lines))
         ["" "why one of them holds: `kimun declare about --proposition ID`"]))
      ["" id-note]))))

;; ---------------------------------------------------------------------------
;; declare without

(defn- state-text [state n]
  (if state (str (name state) " (" n (if (= 1 n) " backing" " backings") ")") "no backing"))

(defn without
  "The text of the answer of `declare without` (`data`: the answer of `(backing-without)`)."
  [{:keys [source facts summary]}]
  (let [{:keys [path part]} source
        what (str path (when part (str " › " (part-text part))))]
    (str/join
     "\n"
     (concat
      [(str "kimun declare without --path " path (when part (str " --part '" (pr-str part) "'"))
            " — if " what " stopped saying it")
       ""
       "This is a count over the backings kimun knows now: the ones this source gives are left out and"
       "what is left of each fact is counted. Nothing was read again or written, no rule ran, and it does"
       "not say whether a statement is true or would be accepted: it does not try a new statement."
       ""]
      (if (empty? facts)
        [(str "no fact is backed by " what ": no statement joins a fact to a part of that file.")
         (str "what the project says from a file: `kimun declare about --path " path "` · every backing: `kimun eval '(backing)'`")]
        (concat
         [(str (:backed-by-it summary) (if (= 1 (:backed-by-it summary)) " fact is" " facts are") " backed by " what ": "
               (:still-backed summary) " would still be backed · "
               (:without-backing summary) " would be left without backing")]
         (mapcat (fn [{:keys [of statement context answer state-now state-without silenced remaining]}]
                   (let [id (str/replace-first (str of) #"^prop:" "")]
                     (concat
                      [""
                       (str (if (= :still-backed answer) "STILL BACKED     " "WITHOUT BACKING  ")
                            (if statement
                              (str statement (when context (str " [" context "]")) " " (short-id id))
                              of))
                       (str "  certainty now " (state-text state-now (+ (count silenced) (count remaining)))
                            " → without it " (state-text state-without (count remaining)))
                       "  this source stops giving:"]
                      (mapcat #(backing-lines "    " % nil) silenced)
                      (if (seq remaining)
                        (cons "  it would still be backed by:" (mapcat #(backing-lines "    " % nil) remaining))
                        ["  nothing else backs it: no other source says it"]))))
                 facts)
         [""
          "lines are counted from 1, the last one included."
          id-note]))))))

;; ---------------------------------------------------------------------------
;; publications

(defn- publication-line [{:keys [n at commit batch]}]
  (str "publication " n " · " at (when commit (str " · commit " (commit-text commit))) " · batch " (subs (str batch) 0 (min 8 (count (str batch))))))

(defn publications-list
  "The text of the answer of `publications [list]`."
  [{:keys [publications]}]
  (str/join
   "\n"
   (concat
    [(str (count publications) (if (= 1 (count publications)) " publication" " publications")
          " (a publication is what kimun saw each time the sources changed), oldest first:")]
    (table "  " ["n" "when" "commit" "batch"]
           (for [{:keys [n at commit batch]} publications]
             [n at (or (commit-text commit) "-") (subs (str batch) 0 (min 8 (count (str batch))))]))
    [""
     "what the project said at one: `kimun publications show N --context C` · what changed between two: `kimun publications diff FROM TO`"
     "N is the number; the start of the commit or of the batch names it too"])))

(defn publication-show
  "The text of the answer of `publications show`."
  [{:keys [publication filter showing statements contexts]}]
  (str/join
   "\n"
   (concat
    [(str (publication-line publication) " — what the project said then")
     (if (seq filter)
       (str "only " (str/join " and " (remove nil? [(when (:context filter) (str "the statements of context " (:context filter)))
                                                     (when (:about filter) (str "the ones naming " (:about filter)))])))
       showing)
     ""
     (str (count statements) (if (= 1 (count statements)) " statement:" " statements:"))]
    (statement-table statements)
    [""
     (str "statements per context at this publication: " (str/join " · " (for [[c n] contexts] (str c " " n))))
     id-note])))

(defn- changed-text
  "What changed of a statement both publications say."
  [{:keys [sources-gained sources-lost declared-at-gained declared-at-lost]}]
  (str/join "; " (remove nil? [(when (seq sources-lost) (str "no longer read from " (str/join ", " sources-lost)))
                               (when (seq sources-gained) (str "now also read from " (str/join ", " sources-gained)))
                               (when (seq declared-at-lost) (str "no longer declared at " (places declared-at-lost)))
                               (when (seq declared-at-gained) (str "now also declared at " (places declared-at-gained)))])))

(defn publication-diff
  "The text of the answer of `publications diff`."
  [{:keys [from to filter files-changed declarations-changed appeared disappeared changed]}]
  (let [a (:n from) b (:n to)
        block (fn [title rows lines]
                (concat ["" (str (first title) " (" (count rows) ") — " (second title) ":")]
                        (if (seq rows) lines ["  none"])))]
    (str/join
     "\n"
     (concat
      [(str "from " (publication-line from))
       (str "to   " (publication-line to))]
      (when (seq filter)
        [(str "only " (str/join " and " (remove nil? [(when (:context filter) (str "the statements of context " (:context filter)))
                                                      (when (:about filter) (str "the ones naming " (:about filter)))])))])
      [(str "files read whose content differs, which is what caused it: " (if (seq files-changed) (str/join ", " files-changed) "none"))
       (str "declarations (kimun/*.clj) changed: " (if declarations-changed "yes" "no"))]
      (block ["appeared" (str "said at " b ", not at " a)] appeared (statement-table appeared))
      (block ["disappeared" (str "said at " a ", not at " b)] disappeared (statement-table disappeared))
      (block ["changed" "said at both, read from other files or declared at other places"] changed
             (statement-table changed "what changed" changed-text))
      ["" id-note]))))
