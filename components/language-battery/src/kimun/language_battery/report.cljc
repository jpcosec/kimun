(ns kimun.language-battery.report
  "The answer of the battery as a text someone who does not know kimun can read: what is
   measured, the table (language, level, result, what happened or what is missing), and
   under it every check of the rows that ran."
  (:require [clojure.string :as str]
            [kimun.language-battery.outcome :as outcome]))

(defn- pad
  "`s` followed by spaces up to `n` characters."
  [s n]
  (let [s (str s)]
    (str s (apply str (repeat (max 0 (- n (count s))) " ")))))

(defn- wrap
  "`text` cut at spaces in lines of at most `width` characters."
  [text width]
  (loop [words (str/split (str text) #"\s+") line "" lines []]
    (if-let [w (first words)]
      (if (and (seq line) (< width (+ (count line) 1 (count w))))
        (recur words "" (conj lines line))
        (recur (rest words) (if (seq line) (str line " " w) w) lines))
      (if (seq line) (conj lines line) lines))))

(defn- what
  "What the last column says of `row`: what happened, whole (what a check found is not
   cut), what must exist first, in words, and what is delegated."
  [{:keys [why checks missing-first delegated]}]
  (str (if (seq checks) (outcome/whole-why checks) why)
       (when (seq missing-first)
         (str ". Missing first: "
              (if (= 1 (count missing-first))
                (first missing-first)
                (str/join "; " (map-indexed (fn [i m] (str "(" (inc i) ") " m)) missing-first)))))
       (when delegated (str ". DELEGATED today: " delegated))))

(defn- table
  "The lines of the table of `rows`."
  [rows]
  (let [width 104
        indent (apply str (repeat 38 " "))]
    (concat
     [(str (pad "language" 9) (pad "level" 15) (pad "result" 14) "what happened, or what is missing")
      (str (pad "--------" 9) (pad "-----" 15) (pad "------" 14) "---------------------------------")]
     (mapcat (fn [{:keys [language level level-name result] :as row}]
               (let [[head & more] (wrap (what row) width)]
                 (cons (str (pad language 9) (pad (str level " " level-name) 15) (pad result 14) head)
                       (map #(str indent %) more))))
             rows))))

(defn- checks
  "The lines of the checks of every row of `rows` that ran one."
  [rows]
  (mapcat (fn [{:keys [language level level-name result checks]}]
            (concat
             ["" (str language " · level " level " " level-name " · " result)]
             (mapcat (fn [{:keys [id says ok found could-not-run oracle]}]
                       (concat
                        [(str "  " (pad (case ok true "ok" false "FAILED" "NOT RUN") 8) "[" id "] " says)]
                        (map #(str "            " %)
                             (wrap (str (if (nil? ok) (str "could not be made: " could-not-run) found)
                                        (when oracle (str " — reference: " oracle)))
                                   110))))
                     checks)))
          (filter #(seq (:checks %)) rows)))

(defn text
  "The text of `answer` (of `kimun.language-battery.core/run`)."
  [{:keys [levels oracles rows summary]}]
  (str/join
   "\n"
   (concat
    ["kimun languages — the battery of formal languages"
     ""
     "Each language is a test of what the graph of kimun can express and run. kimun keeps what a project"
     "says as statements «relation A B» inside a context; the question is whether that, and the queries and"
     "rules of its own engine (Datalog), are enough for each language. Three levels, measured apart:"]
    (for [{:keys [level name question]} levels]
      (str "  level " level " " (pad name 12) question))
    [""
     "results, one per language and level (the outcomes of EARL, the W3C vocabulary for test results):"
     "  passed        every check of the case held in this run, against the reference implementation named"
     "  failed        a check did not hold; the row says which and the difference"
     "  cantTell      the case could not run here (a reference implementation or the engine is missing)"
     "  inapplicable  the level does not apply to the language"
     "  untested      no case runs in this version: the row says why and what must exist first"
     "DELEGATED means that today kimun sends the case to the reference implementation and returns its answer."
     "That is not running it: it never counts as passed, and the row says so."
     ""
     (if-let [u (:unavailable oracles)]
       (str "reference implementations: NOT AVAILABLE — " u)
       (str "reference implementations in this run: "
            (str/join " · " (for [k [:rdflib :owlrl :pyoxigraph :pyshacl] :when (get oracles k)]
                              (str (name k) " " (get oracles k))))))
     ""]
    (table rows)
    [""
     (str "summary: " (str/join " · " (for [[r n] summary] (str n " " r))) " (of " (count rows) " rows)")]
    (when (some #(seq (:checks %)) rows)
      (cons "" (cons "the checks of the rows that ran (ok: it held · FAILED: it did not · NOT RUN: it could not be made):"
                     (checks rows))))
    [""
     "The reason of an untested row was written by reading the code of kimun, not by running a case: nothing measured it."
     "The same as data, with both answers of every check: `kimun languages --format json` · in eval: (language-battery)"
     "One language: `kimun languages SPARQL`"])))
