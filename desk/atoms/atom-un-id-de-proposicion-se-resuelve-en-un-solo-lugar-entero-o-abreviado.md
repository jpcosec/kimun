---
sldb:
  by: agent
  at: '2026-12-28T14:56:38Z'
  authority: generated
  via: create_document
id: atom-un-id-de-proposicion-se-resuelve-en-un-solo-lugar-entero-o-abreviado
title: Un id de proposición se resuelve en un solo lugar, entero o abreviado
five_wh_one_plus: how
tags: []
pointers: []
---

# Un id de proposición se resuelve en un solo lugar, entero o abreviado

## Answer

kimun.proposition.core/whole-id y whole-ref (componente proposition) resuelven el id de una proposición para toda forma que lo recibe: certainty, backing, backing-without, consequences, operational-value, retract!, correct!, declare about --proposition y declare without --proposition. Un id entero o exacto de la sesión es él mismo; un comienzo de 6 caracteres o más se busca en la sesión y en las publicaciones: uno solo es ese, varios es proposition/ambiguous con los candidatos, menos de 6 es proposition/short-id. Solo cuando nadie tiene ese id certainty contesta :never-said. Una forma nueva que reciba un id pasa por ahí; contestar vacío o «nunca se dijo» de un id mal resuelto es una respuesta falsa.
