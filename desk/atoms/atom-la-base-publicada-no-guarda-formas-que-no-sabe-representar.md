---
sldb:
  by: agent
  at: '2026-12-28T11:42:19Z'
  authority: generated
  via: create_document
id: atom-la-base-publicada-no-guarda-formas-que-no-sabe-representar
title: La base publicada no guarda formas que no sabe representar
five_wh_one_plus: what
tags: []
pointers: []
---

# La base publicada no guarda formas que no sabe representar

## Answer

Desde el esquema 2 de la base (componente database), la relación y el contexto de una proposición son referencias a entidades, igual que A y B, y no quedan campos EDN opacos (:prop/extra-edn, :anchoring/extra-edn). Una forma que la base no sabe escribir hace fallar la publicación con :graph-store/not-storable (salida 5), con la proposición, la clave y el valor en el mensaje; no se guarda como texto. Una base de versión anterior se aparta como .unreadable-<ms> y se reconstruye.
