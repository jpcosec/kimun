(ns kimun.project-root.core
  "Which directory is the project of a working directory, and where its declarations are.
   Both are read off the disk alone, without running git: the client asks before it has a
   service."
  (:require [babashka.fs :as fs]))

(defn- repository?
  "True when `dir` is the top of a git work tree: it has `.git`, a directory, or a file
   in a worktree and in a submodule."
  [dir]
  (fs/exists? (fs/path dir ".git")))

(defn declarations-dir
  "The `kimun/` directory of declarations of the project at `root`, nil without one. A
   `kimun/` that is itself a git repository (a clone of kimun) is not one."
  [root]
  (let [dir (fs/path root "kimun")]
    (when (and (fs/directory? dir) (not (repository? dir))) dir)))

(defn project-root
  "The root of the project of `cwd`, as a real path string: the nearest directory, going
   up from `cwd`, that has `declarations-dir`, never above the git repository `cwd` is in;
   else the top of that repository; else `cwd`."
  [cwd]
  (let [abs (fs/real-path (fs/absolutize (str (or cwd "."))))
        ancestors (take-while some? (iterate fs/parent abs))
        top (first (filter repository? ancestors))
        within (if top
                 (concat (take-while #(not= % top) ancestors) [top])
                 ancestors)]
    (str (or (first (filter declarations-dir within)) top abs))))
