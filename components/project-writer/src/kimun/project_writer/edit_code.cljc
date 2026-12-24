(ns kimun.project-writer.edit-code
  "The SDK code of one `edit-file!` call, for a caller that evaluates it in a session.")

(defn edit-code
  "`(edit-file! path edits opts)` as source text."
  [path edits opts]
  (str "(edit-file! " (pr-str (str path)) " " (pr-str edits) " " (pr-str opts) ")"))
