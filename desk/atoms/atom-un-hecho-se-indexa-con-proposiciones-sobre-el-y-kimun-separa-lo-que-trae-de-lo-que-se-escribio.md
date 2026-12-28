---
sldb:
  by: agent
  at: '2026-12-28T21:39:33Z'
  authority: generated
  via: create_document
id: atom-un-hecho-se-indexa-con-proposiciones-sobre-el-y-kimun-separa-lo-que-trae-de-lo-que-se-escribio
title: Un hecho se indexa con proposiciones sobre él, y kimun separa lo que trae de
  lo que se escribió
five_wh_one_plus: how
tags: []
pointers: []
---

# Un hecho se indexa con proposiciones sobre él, y kimun separa lo que trae de lo que se escribió

## Answer

JP (2026-12-29): un contexto son propiedades compartidas sobre una serie de hechos, y lo ideal es que un hecho ya venga indexado al escribirse. Una propiedad de un hecho es otra proposición cuyo A es ese hecho, (R prop:ID valor), con su autor; no cambia ningún identificador. De qué habla es dcterms/subject, idioma dcterms/language, deprecado owl/deprecated, vale hasta prov/invalidatedAtTime, sobreescrito por dcterms/isReplacedBy, parte de (entre nombres de contextos) skos/broader; kimun agrega en vocab.kimun las cuatro que no tenían equivalente: kimun/channel, kimun/validWhile, kimun/outweighs y kimun/absolute. El cuándo no se escribe: es la publicación en que kimun vio el hecho. `kimun declare about --proposition ID` contesta las propiedades separando las que el hecho trae por cómo fue dicho (contexto de origen, cómo llegó, lector, fuente y parte, lenguaje de la fuente, desde qué publicación) de las escritas sobre él, cada una con quién la escribió; `kimun declare about CONTEXTO` lo dicho de un contexto; `kimun declare sharing NOMBRE=VALOR…` los hechos que comparten un conjunto de propiedades. Ninguna regla lee todavía estas propiedades.
