(ns kimun.service-link.interface
  "What a client and the kimun service share: the version of the protocol, the framing of
   requests and responses, which build each one is, and how the service is launched."
  (:require [kimun.service-link.core :as impl]))

(def protocol-version
  "The version of the protocol spoken over the socket."
  impl/protocol-version)

(def default-idle-ms
  "Default inactivity timeout before a service exits."
  impl/default-idle-ms)

(defn write-response! "Delegates to `kimun.service-link.core/write-response!`; see the component interface." [& args] (apply impl/write-response! args))

(defn read-response "Delegates to `kimun.service-link.core/read-response`; see the component interface." [& args] (apply impl/read-response args))

(defn build-id "Delegates to `kimun.service-link.core/build-id`; see the component interface." [& args] (apply impl/build-id args))

(defn service-command "Delegates to `kimun.service-link.core/service-command`; see the component interface." [& args] (apply impl/service-command args))

(defn read-input "Delegates to `kimun.service-link.core/read-input`; see the component interface." [& args] (apply impl/read-input args))

(defn send-request "Delegates to `kimun.service-link.core/send-request`; see the component interface." [& args] (apply impl/send-request args))

(def min-java
  "The oldest Java that runs the service."
  impl/min-java)

(def service-jar-name
  "The file name of the service jar in a bundle."
  impl/service-jar-name)

(defn sha256-str "Delegates to `kimun.service-link.core/sha256-str`; see the component interface." [& args] (apply impl/sha256-str args))

(defn java-executable "Delegates to `kimun.service-link.core/java-executable`; see the component interface." [& args] (apply impl/java-executable args))
