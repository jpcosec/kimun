---
sldb:
  by: agent
  at: '2026-12-28T23:43:52Z'
  authority: generated
  via: create_document
id: atom-lo-no-vigente-deja-de-juzgar-y-de-contar-y-kimun-dice-cual-y-por-que
title: Lo no vigente deja de juzgar y de contar, y kimun dice cuál y por qué
five_wh_one_plus: how
tags: []
pointers: []
---

# Lo no vigente deja de juzgar y de contar, y kimun dice cuál y por qué

## Answer

JP (2026-12-29): la fecha indexa contextos: una regla está deprecada, valió mientras usábamos tal librería, vale hasta tal fecha o fue sobreescrita por otra. La vigencia se lee de las propiedades escritas sobre un hecho (owl/deprecated, prov/invalidatedAtTime, dcterms/isReplacedBy, kimun/validWhile) en una función pura, kimun.proposition.validity. Una regla no vigente no juzga y un hecho no vigente no cuenta, en check, validate-shapes y operational-value; nada se borra y la respuesta dice cuántos quedaron fuera, cuáles, por qué propiedad, escrita por quién y desde qué publicación. No vigente no es falso: es un valor aparte (:not-in-force). «Deprecado» y «sobreescrito por» cuentan desde la publicación en que kimun los vio; «vale hasta» y «vale mientras» se leen sin importar cuándo se escribieron. --as-of FECHA (o {:as-of} en eval) juzga lo que el proyecto dice hoy con la vigencia de esa fecha: no trae de vuelta lo que entonces se decía y ya no se dice. Una regla es la proposición (rdf/type NOMBRE sh/NodeShape): se depreca esa proposición, no el nombre. declare add escribe entero un id abreviado que nombra una sola proposición y rechaza el que no nombra ninguna o nombra varias.
