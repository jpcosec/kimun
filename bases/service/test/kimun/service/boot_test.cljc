(ns kimun.service.boot-test
  "Compiled classes are published whole or not at all, and only those nobody uses are deleted."
  (:require [babashka.fs :as fs]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [kimun.service-link.interface :as link]
            [kimun.service.boot :as boot]))

(defn- classes-dir
  "A directory `dir` with the classes of one namespace."
  [dir]
  (fs/create-dirs (fs/path dir "a"))
  (spit (str (fs/path dir "a" "core__init.class")) "x")
  (io/file (str dir)))

(deftest classes-are-published-whole-under-the-build-that-made-them
  (let [tmp (str (fs/create-temp-dir {:prefix "kimun-boot-"}))
        own (classes-dir (fs/path tmp "key.tmp-1"))
        final (io/file tmp "key")
        class-of (io/file final "a" "core__init.class")]
    (try
      (testing "the sources changed while it compiled"
        (#'boot/publish! own final "another build")
        (is (not (fs/exists? final))))
      (#'boot/publish! own final (link/build-id))
      (is (= "x" (slurp class-of)))
      (is (> (.lastModified class-of) (+ (System/currentTimeMillis) 1000000))
          "newer than any source a checkout may date later")
      (testing "another service published first"
        (let [other (classes-dir (fs/path tmp "key.tmp-2"))]
          (#'boot/publish! other final (link/build-id))
          (is (not (fs/exists? (str other ".staging"))))
          (is (= "x" (slurp class-of)))))
      (finally (fs/delete-tree tmp)))))

(deftest only-old-classes-nobody-holds-are-deleted
  (let [tmp (str (fs/create-temp-dir {:prefix "kimun-boot-"}))
        [current used unused cut fresh] (for [n ["current" "used" "unused" "key.tmp-1.staging" "fresh"]]
                                          (classes-dir (fs/path tmp n)))
        lock (#'boot/lock! (#'boot/lock-file used) true)]
    (try
      (run! #(.setLastModified ^java.io.File % 0) [current used unused cut])
      (#'boot/delete-unused! current current)
      (is (= [true true false false true] (mapv fs/exists? [current used unused cut fresh])))
      (finally
        (.close (.channel ^java.nio.channels.FileLock lock))
        (fs/delete-tree tmp)))))
