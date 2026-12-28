(ns kimun.language-battery.outcome
  "What a check and a level of the battery answer. A check is one comparison made in this
   run: `{:id :says :ok :found :oracle …}`, `:ok` true when it held, false when it did not
   and nil when it could not be made (`:could-not-run` says why). A level answers one of the
   outcomes of EARL from its checks, and never «passed» for a check no oracle answered."
  (:require [clojure.string :as str]))

(defn- message-of
  "What exception `e` says, with the type kimun gave it when it has one."
  [e]
  (let [type (:type (ex-data e))]
    (str (when type (str (subs (str type) 1) ": ")) (or (ex-message e) (str e)))))

(defn check
  "Makes the check `id`, which `says` what must hold, by calling `f`: a function of no
   arguments that compares and returns `{:ok bool :found text :oracle name …}`. An exception
   leaves the check not made. A check that held with no `:oracle` named is not made either:
   nothing answered it."
  [id says f]
  (let [answer (try (f)
                    (catch Exception e
                      {:ok nil :could-not-run (message-of e)}))
        answer (if (and (true? (:ok answer)) (str/blank? (str (:oracle answer))))
                 (assoc answer :ok nil :could-not-run "no reference implementation answered this check")
                 answer)]
    (merge {:id id :says says} answer)))

(defn- short
  "`text` in one line, of at most `n` characters when `n` is given."
  [text n]
  (let [line (str/replace (str text) #"\s+" " ")]
    (if (and n (< n (count line))) (str (subs line 0 (- n 1)) "…") line)))

(defn- answer
  "`{:result :why}` of a level from its `checks`, what each one found cut at `found` and
   `unmade` characters (nil: whole)."
  [checks found-limit unmade-limit]
  (let [failed (filter #(false? (:ok %)) checks)
        unmade (filter #(nil? (:ok %)) checks)
        n (count checks)]
    (cond
      (seq failed)
      {:result "failed"
       :why (str (count failed) " of " n " checks did not hold"
                 (when (seq unmade) (str ", " (count unmade) " could not be made"))
                 ": " (str/join " · " (map #(str "[" (:id %) "] " (short (:found %) found-limit)) failed)))}

      (or (seq unmade) (zero? n))
      {:result "cantTell"
       :why (if (zero? n)
              "the case made no check"
              (str (count unmade) " of " n " checks could not be made: " (short (:could-not-run (first unmade)) unmade-limit)))}

      :else
      {:result "passed"
       :why (str "all " n " checks held in this run, against " (str/join ", " (distinct (map :oracle checks))))})))

(defn of-checks
  "`{:result :why}` of a level from its `checks`: «failed» when one did not hold, else
   «cantTell» when one could not be made (or there is none), else «passed». `:why` is one
   line for a table of data: what each failed check found is cut at 120 characters."
  [checks]
  (answer checks 120 220))

(defn whole-why
  "The `:why` of `of-checks` with nothing cut: what a text that is read says."
  [checks]
  (:why (answer checks nil nil)))
