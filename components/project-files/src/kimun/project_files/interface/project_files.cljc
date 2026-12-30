(ns kimun.project-files.interface.project-files
  "The files of a project: listing, reading, searching and confined writing."
  (:require [kimun.project-files.files :as files]
            [kimun.project-files.grep :as grep]))

(defn kimun-files "Delegates to `kimun.project-files.files/kimun-files`." [& args] (apply files/kimun-files args))
(defn locked-sources "Delegates to `kimun.project-files.files/locked-sources`." [& args] (apply files/locked-sources args))
(defn project-sources "Delegates to `kimun.project-files.files/project-sources`." [& args] (apply files/project-sources args))
(defn project-reader "Delegates to `kimun.project-files.files/project-reader`." [& args] (apply files/project-reader args))
(defn readable-file? "Delegates to `kimun.project-files.files/readable-file?`." [& args] (apply files/readable-file? args))
(defn repo-file-list "Delegates to `kimun.project-files.files/repo-file-list`." [& args] (apply files/repo-file-list args))

(defn grep-project "Delegates to `kimun.project-files.grep/grep-project`." [& args] (apply grep/grep-project args))
(defn project-root-for "Delegates to `kimun.project-files.grep/project-root-for`." [& args] (apply grep/project-root-for args))
(defn write-project-file! "Delegates to `kimun.project-files.files/write-project-file!`." [& args] (apply files/write-project-file! args))
