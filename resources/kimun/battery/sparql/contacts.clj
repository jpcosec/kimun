(ns contacts
  "The data of the SPARQL case, second context: the contacts. One more person, who shares
   her name with ana, and who knows whom: a chain of three steps that ends in dana, of whom
   nothing else is said."
  (:require [registry :refer [called mail]]))

(relation knows "A knows B.")

(called ana-maria "Ana")
(mail ana-maria "am@example.org")
(knows ana beto)
(knows beto ana-maria)
(knows ana-maria dana)
