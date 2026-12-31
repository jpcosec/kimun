(ns kimun.sdk.core
  "What a group of SDK functions is and how the groups become the functions of a
   session. A group is `{:name :catalog :fns}`: `:catalog` its help entries and
   `:fns` a function of the session context that answers `{name function}`. The
   context is `{:root :session-box :allow-writes? :reload-fn :refresh-fn :contributors
   :synced-files-atom :cache-opts :external-roots}`. Every group lives with the component that owns
   its operations; the caller says which ones it offers."
  (:require [clojure.string :as str]
            [kimun.kernel.interface.err :as err]))

(def ^:private own-catalog
  [{:name "sdk-catalog"
    :signature "(sdk-catalog) | (sdk-catalog word)"
    :category "meta"
    :read-only true
    :doc "Return structured metadata for all Kernel REPL and SDK S-expression forms: {:repl [{:form :doc}] :sdk [{:name :signature :category :read-only :doc :example}]}. With word, only the forms of that category (\"kernel\" names the :repl ones), else the ones whose name, signature or description mention it. To read them one per line: `kimun help forms [WORD]`."
    :example "(sdk-catalog \"rdf\")"}])

(defn- check-unique!
  "Raises `:sdk/duplicate-name` when `names` repeats one."
  [names]
  (when-let [dup (some (fn [[n c]] (when (< 1 c) n)) (frequencies names))]
    (err/raise :sdk/duplicate-name (str "two SDK groups offer `" dup "`") {:name (str dup)})))

(defn catalog
  "The help entries of `sdk-catalog` itself and of `groups`."
  [groups]
  (let [entries (into own-catalog (mapcat :catalog) groups)]
    (check-unique! (map :name entries))
    entries))

(def ^:private kernel-category
  "The category the forms of the kernel (`:repl`) are listed under."
  "kernel")

(defn- categories
  "The categories of `catalog`, in the order their first form appears, the kernel first."
  [{:keys [repl sdk]}]
  (distinct (concat (when (seq repl) [kernel-category]) (map :category sdk))))

(defn select
  "The part of `catalog` (`{:repl :sdk}`) `word` asks for: the forms of the category it
   names (`kernel`: the `:repl` ones), else the ones whose name, signature or description
   mention it, whatever the case. All of it for a blank word."
  [catalog word]
  (let [w (str/lower-case (str/trim (str word)))
        mentions? (fn [& texts] (some #(str/includes? (str/lower-case (str %)) w) texts))]
    (cond
      (str/blank? w) catalog
      (= kernel-category w) (assoc catalog :sdk [])
      (some #{w} (categories catalog)) {:repl [] :sdk (filterv #(= w (:category %)) (:sdk catalog))}
      :else {:repl (filterv #(mentions? (:form %) (:doc %)) (:repl catalog))
             :sdk (filterv #(mentions? (:name %) (:signature %) (:doc %)) (:sdk catalog))})))

(defn- first-sentence
  "The first sentence of `doc` (up to a period that a capital follows), cut at `limit`
   characters."
  [doc limit]
  (let [s (or (second (re-find #"^(.*?[^.]\.)(?:\s+[A-Z(`]|$)" (str doc))) (str doc))]
    (if (< limit (count s)) (str (subs s 0 limit) "…") s)))

(defn- by-category
  "`[category rows]` of `catalog` in order; a row is `{:signature :doc :example :writes?}`."
  [{:keys [repl sdk] :as catalog}]
  (let [rows (concat (map (fn [e] {:category kernel-category :signature (:form e) :doc (:doc e)}) repl)
                     (map (fn [e] {:category (:category e) :signature (:signature e) :doc (:doc e)
                                   :example (:example e) :writes? (false? (:read-only e))})
                          sdk))
        grouped (group-by :category rows)]
    (for [c (categories catalog)] [c (get grouped c)])))

(defn catalog-text
  "`catalog` (`{:repl :sdk}`, whole or what `select` kept for `word`) as the text of `kimun
   help forms [WORD]`: one form per line under its category, with the first sentence of its
   description; for a `word`, the whole description and an example of each."
  [catalog word]
  (let [groups (by-category catalog)
        n (reduce + (map (comp count second) groups))
        word (when-not (str/blank? (str word)) (str/trim (str word)))
        mark #(if (:writes? %) " (w)" "")
        head ["usage: kimun eval '(FORM …)' — or kimun '(FORM …)'; add --format text to read the answer"
              "       kimun help forms WORD   one category, or the forms that mention WORD, each with its whole description and an example"
              "       (w) writes or changes the session; the others only read · as data: kimun eval '(sdk-catalog)' · (sdk-catalog \"WORD\")"
              ""]]
    (str/join
     "\n"
     (concat
      head
      (cond
        (zero? n)
        [(str "no form of eval is in a category `" word "` or mentions it; `kimun help forms` lists them all")]

        word
        (cons (str n " form" (when (not= 1 n) "s") " for `" word "`:")
              (mapcat (fn [[c rows]]
                        (concat ["" c]
                                (mapcat (fn [r]
                                          (cond-> [(str "  " (:signature r) (mark r))
                                                   (str "      " (:doc r))]
                                            (:example r) (conj (str "      e.g. " (:example r)))))
                                        rows)))
                      groups))

        :else
        (cons (str n " forms; categories: " (str/join " · " (map (fn [[c rows]] (str c " " (count rows))) groups)))
              (mapcat (fn [[c rows]]
                        (concat ["" c]
                                (map (fn [r] (str "  " (:signature r) (mark r) "   " (first-sentence (:doc r) 160))) rows)))
                      groups)))))))

(defn compose
  "The function a session takes to build its SDK from `groups`: given the session
   context it answers the symbol -> function map of every group, plus
   `sdk-catalog`, which lists `repl-entries` (the forms of the REPL) and the
   catalog of `groups` only, whole or the part a word asks for (`select`). A repeated name
   raises `:sdk/duplicate-name`."
  [groups repl-entries]
  (let [entries (catalog groups)
        whole {:repl repl-entries :sdk entries}]
    (fn [ctx]
      (let [maps (cons {'sdk-catalog (fn ([] whole) ([word] (select whole word)))}
                       (map (fn [g] ((:fns g) ctx)) groups))]
        (check-unique! (mapcat keys maps))
        (into {} maps)))))
