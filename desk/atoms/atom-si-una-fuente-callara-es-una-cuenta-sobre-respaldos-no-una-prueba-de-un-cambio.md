---
sldb:
  by: agent
  at: '2026-12-28T13:50:01Z'
  authority: generated
  via: create_document
id: atom-si-una-fuente-callara-es-una-cuenta-sobre-respaldos-no-una-prueba-de-un-cambio
title: Si una fuente callara es una cuenta sobre respaldos, no una prueba de un cambio
five_wh_one_plus: how_not
tags: []
pointers: []
---

# Si una fuente callara es una cuenta sobre respaldos, no una prueba de un cambio

## Answer

`kimun declare without --path PATH [--part EDN] [--proposition ID]` (en eval `(backing-without {:path :part :node})`) deja fuera los respaldos que da esa fuente y cuenta lo que queda de cada hecho: seguiría respaldado y por cuál otra fuente, o quedaría sin respaldo. No lee de nuevo, no escribe, no corre reglas, no prueba una afirmación nueva y no dice si algo es verdadero. Probar una afirmación sin escribirla dentro de un contexto sigue sin existir y la ayuda lo dice en «not yet». Las respuestas en texto de declare about, declare without y publications van en la clave :report; json y edn solo ganan claves.
