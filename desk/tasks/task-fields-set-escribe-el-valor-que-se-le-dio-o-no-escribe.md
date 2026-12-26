---
sldb:
  by: agent
  at: '2026-12-26T06:25:19Z'
  authority: generated
  via: create_document
id: task-fields-set-escribe-el-valor-que-se-le-dio-o-no-escribe
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/06-superficies-y-cli.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
closeout_evidence:
- tests
- commit
---

# fields set escribe el valor que se le dio o no escribe

## Rationale

_Explain why this task exists or the business driver behind it._

En la cuarta prueba de uso (2026-12-26) fields set por línea de comandos cambió valores sin avisar y respondió written true: «ver el PR #17 de deskops» quedó «ver el PR», null vació el campo, y los textos de varias líneas perdieron saltos. Un valor que empieza con guion se rechaza como opción. En un documento latin-1, cambiar status convirtió las tildes del cuerpo en U+FFFD. En uno CRLF, las secciones dan fields/missing pero fields set las sobrescribe. La causa del primero es que VALUE se lee siempre como YAML, aunque docs/v2/06 dice que en un campo de texto un valor sin comillas es literal.

## Goal

_Describe the concrete result this task must produce._

Lo que fields set guarda es lo que se le dio, y releerlo devuelve lo mismo; si no puede, falla sin escribir.

## Scope

_State what is in scope and what is out of scope._

Dentro: la lectura de VALUE en fields set según el tipo del campo, documentos que no son UTF-8, documentos CRLF en fields get y set, sus tests y docs/v2/06. Fuera: la velocidad de fields y los enlaces simbólicos.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Tests que fallen hoy por cada caso. 2) En un campo de texto VALUE es literal, salvo que entero sea un string JSON entre comillas dobles; en los demás campos sigue siendo JSON o YAML. 3) Un valor que empieza con guion se acepta tal cual después de --. 4) Editar un archivo cuyos bytes no son UTF-8 válido falla sin escribir, por todas las caras que editan texto. 5) CRLF: fields get lee las secciones y fields set conserva los fines de línea.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Para valores con almohadilla, null, tilde, comillas, guion inicial, líneas en blanco y bloques de código, fields get tras fields set devuelve el mismo texto; un documento latin-1 no cambia ningún byte y uno CRLF cambia solo las líneas del campo.
