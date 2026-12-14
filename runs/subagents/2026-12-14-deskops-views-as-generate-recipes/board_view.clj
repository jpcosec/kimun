(ns deskops.board-view
  "A view of the desk Board materialized from the propositions the deskops readers
   read: one line per task in the board, with its lifecycle node, status and title.")

(defn- one-of
  "The other end of the first row of the relation `r` in `rows`, or nil."
  [rows r]
  (let [row (first (filter #(= r (get-in % [:proposition :r])) rows))
        o (:other row)]
    (cond
      (map? o) (:term o)
      :else o)))

(defn board-md
  "The board as Markdown, sorted by node, status and task id (deterministic)."
  [ask]
  (let [about (:about ask)
        tasks (->> (about "board-001")
                   (filter #(= "deskops.readers/has-tasks" (get-in % [:proposition :r])))
                   (keep #(get-in % [:other :term]))
                   distinct
                   sort)
        rows (for [t tasks
                   :let [rs (about t)]]
               [(or (one-of rs "deskops.readers/at-node") "unrouted")
                (or (one-of rs "deskops.readers/has-status") "unknown")
                t
                (or (first (for [r rs
                                 :when (= "deskops.readers/has-section" (get-in r [:proposition :r]))
                                 :let [v (:other r)]
                                 :when (and (string? v) (nil? (re-find #" > " v)))]
                             v))
                    "")])]
    (str "# Board (kimun)\n\n"
         (apply str (for [[node status t title] (sort-by identity rows)]
                               (str "- " node " · " status " · " t " · " title "\n"))))))

(generated "desk/views/board-kimun.md" board-md)
