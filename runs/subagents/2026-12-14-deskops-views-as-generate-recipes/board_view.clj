(ns deskops.board-view
  "A view of the desk Board materialized from the propositions the deskops readers
   read: one line per task in the board, with its lifecycle node, status and title.
   Indexes the propositions once (`(:propositions ask)`) so the view does not ask
   per task.")

(defn- index-by
  "`{[subject-term relation] [object…]}` of the propositions `ps`, in their order."
  [ps]
  (reduce (fn [m p]
            (if-let [s (get-in p [:a :term])]
              (update m [s (:r p)] (fnil conj []) (:b p))
              m))
          {} ps))

(defn- one
  "The first object of `[s r]` in `idx`, as a term string when it is a node."
  [idx s r]
  (let [o (first (get idx [s r]))]
    (if (map? o) (:term o) o)))

(defn- title-of
  "The h1 of `t`: the first `has-section` of `t` without a `>`."
  [idx t]
  (first (for [v (get idx [t "deskops.readers/has-section"])
               :when (and (string? v) (nil? (re-find #" > " v)))]
           v)))

(defn board-md
  "The board as Markdown, sorted by node, status and task id (deterministic)."
  [ask]
  (let [ps ((:propositions ask))
        idx (index-by ps)
        tasks (->> (get idx ["board-001" "deskops.readers/has-tasks"])
                   (keep #(when (map? %) (:term %)))
                   distinct
                   sort)
        rows (vec (for [t tasks]
                    [(or (one idx t "deskops.readers/at-node") "unrouted")
                     (or (one idx t "deskops.readers/has-status") "unknown")
                     t
                     (or (title-of idx t) "")]))]
    (str "# Board (kimun)\n\n"
         (apply str (for [[node status t title] (sort rows)]
                      (str "- " node " · " status " · " t " · " title "\n"))))))

(generated "desk/views/board-kimun.md" board-md)
