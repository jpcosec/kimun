---
sldb:
  by: agent
  at: '2026-12-28T20:27:26Z'
  authority: generated
  via: create_document
id: atom-kimun-doctor-es-de-la-instalacion-y-kimun-check-es-de-la-base-de-conocimiento
title: kimun doctor es de la instalación y kimun check es de la base de conocimiento
five_wh_one_plus: what
tags: []
pointers: []
---

# kimun doctor es de la instalación y kimun check es de la base de conocimiento

## Answer

JP (2026-12-29): diagnosticar la instalación y diagnosticar la base de conocimiento son cosas distintas. `kimun doctor` corre en cualquier directorio y contesta solo por la instalación: versión, pod, Python del motor de reglas, base local, residente y si hay un proyecto; sale con 7 si falta un componente y con 5 si la base local no se puede escribir, nunca con el código de una regla rota. `kimun check` sin nombre revisa lo que el proyecto dice, en tres partes: estructura (se puede leer), respaldo (cada fuente lo sigue diciendo) y reglas (se sostiene); sale con 3 ante un error y con 7 si no pudo revisar una parte por falta de un componente, remitiendo a doctor. `kimun check NAME` sigue siendo la pregunta por un término. Una comprobación nueva va en la mitad que le toca; el motor de reglas ausente no es un hallazgo de la base.
