(ns kimun.workspace-io.clj-edit
  "Lossless Clojure source editing backed by Babashka's embedded `rewrite-clj`:
   appends, removes, and replaces top-level forms while preserving surrounding
   comments, whitespace, metadata, and formatting (T10a)."
  (:require [clojure.string :as str]
            [rewrite-clj.node :as n]
            [rewrite-clj.parser :as p]
            [rewrite-clj.zip :as z]))

(defn- strip-meta-sexpr
  "Returns `form` stripped of reader metadata for structural comparison."
  [form]
  (if (and (instance? clojure.lang.IObj form) (meta form))
    (with-meta form nil)
    form))

(defn- top-level-sexpr
  "Returns metadata-stripped S-expression of zipper `loc`, or `::skip` when unreadable."
  [loc]
  (try
    (let [node (z/node loc)]
      (if (= :meta (n/tag node))
        (strip-meta-sexpr (n/sexpr (last (remove n/whitespace-or-comment? (n/children node)))))
        (strip-meta-sexpr (z/sexpr loc))))
    (catch Exception _ ::skip)))

(defn append-top-level-form
  "Appends `form-str` as a top-level Clojure form to `source`, preserving all
   existing comments, whitespace, and formatting."
  [source form-str]
  (let [s (or source "")
        trimmed-end (str/replace s #"\s+$" "")
        sep (cond
              (str/blank? trimmed-end) ""
              (str/ends-with? trimmed-end "\n") "\n"
              :else "\n\n")]
    (str trimmed-end sep (str/trim form-str) "\n")))

(defn remove-top-level-form
  "Removes the first top-level form in `source` whose metadata-stripped S-expression
   equals `target-form`, preserving all surrounding comments and formatting.
   Returns `{:text new-source :removed? bool}`."
  [source target-form]
  (let [target (strip-meta-sexpr target-form)
        zloc (z/of-string (or source ""))]
    (if-not zloc
      {:text (or source "") :removed? false}
      (loop [loc zloc]
        (cond
          (z/end? loc)
          {:text (or source "") :removed? false}

          (= target (top-level-sexpr loc))
          (let [removed (z/root-string (z/remove loc))
                cleaned (str/replace removed #"\n{3,}" "\n\n")]
            {:text cleaned :removed? true})

          :else
          (recur (z/right loc)))))))

(defn replace-top-level-form
  "Replaces the first top-level form in `source` matching `target-form` with
   `new-form-str`, preserving surrounding comments and formatting.
   Returns `{:text new-source :replaced? bool}`."
  [source target-form new-form-str]
  (let [target (strip-meta-sexpr target-form)
        zloc (z/of-string (or source ""))]
    (if-not zloc
      {:text (or source "") :replaced? false}
      (loop [loc zloc]
        (cond
          (z/end? loc)
          {:text (or source "") :replaced? false}

          (= target (top-level-sexpr loc))
          (let [replacement (p/parse-string (str/trim new-form-str))]
            {:text (z/root-string (z/replace loc replacement))
             :replaced? true})

          :else
          (recur (z/right loc)))))))
