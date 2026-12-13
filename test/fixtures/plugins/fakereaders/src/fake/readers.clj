(ns fake.readers
  "Minimal Ring 3 readers package, in the shape of a real external plugin
   (`kimun-plugin-deskops/packages/deskops/readers`): relations over `fake.onto`
   and one `(reading ...)` that extracts facts from Markdown notes.

   It exists so a test can prove a locked external Ring 3 package loads in a live
   session and its reader runs over a desk artifact."
  {:iri "urn:kimun:pkg:fake:readers:" :how :declared :by "fake"}
  (:require [fake.onto :as onto]
            [vocab.rdf :as rdf]))

(defn- title-of
  "The text of the first level-1 section of `doc`, or its path."
  [doc]
  (or (some->> (:sections doc)
               (keep (fn [s] (when (= 1 (:level s)) (first (get-in s [:lines])))))
               first)
      (:path doc)))

(defn read-notes
  "Reads one Markdown note: it is a `fake.onto/Note`, it carries its title, and
   its frontmatter status when it has one."
  [doc]
  (let [t (at (:path doc))]
    (rdf/type t onto/Note)
    (onto/titled t (title-of doc))
    (when-let [s (get-in doc [:front :status])]
      (onto/has-status t (str s)))))

(reading (files "notes/**/*.md") read-notes)
