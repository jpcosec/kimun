---
sldb:
  by: agent
  at: '2026-12-28T11:42:33Z'
  authority: generated
  via: create_document
id: atom-una-publicacion-de-la-base-es-una-transaccion-con-la-cabeza-comprobada-adentro
title: Una publicación de la base es una transacción con la cabeza comprobada adentro
five_wh_one_plus: how
tags: []
pointers: []
---

# Una publicación de la base es una transacción con la cabeza comprobada adentro

## Answer

database/publish! recibe {:basis :batch :whole? :head :files-root :rules :ops} y escribe una sola transacción que lleva :pub/batch y [:db/cas [:head/key "published"] :head/t basis t-nueva]: si otro publicó antes, falla con :database/conflict en vez de depender de un candado de la JVM. Repetir un batch devuelve la publicación ya aceptada. Solo una carga completa va en fases, y la cabeza se mueve al final. El valor publicado se lee con (db conn (:t (head conn))).
