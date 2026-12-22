FILE:desk/tasks/task-declarar-listas-rdf-en-formas-shacl-sh-or-sh-and-sh-xone-alternativepath-y-requires-en-declare-add-c.md
---
sldb:
  by: agent
  at: '2026-12-22T22:06:55Z'
  authority: generated
  via: save_document_payload
id: task-declarar-listas-rdf-en-formas-shacl-sh-or-sh-and-sh-xone-alternativepath-y-requires-en-declare-add-c
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261217-020320-suggestion-lo-que-specir-necesita-de-kimun-para-juzgar-un-store-de-sldb-contra-su-spec.md@73df0ca8
- desk/inbox/20261218-030547-suggestion-declare-add-context-crea-el-archivo-sin-require-y-nada-de-lo-que-se-agrega-resuelve.md@73df0ca8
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

# Declarar listas RDF en formas SHACL (sh:or, sh:and, sh:xone, alternativePath) y requires en declare add --context

## Rationale

_Explain why this task exists or the business driver behind it._

Al declarar (sh/NodeShape X {...}) un vector de mapas se vuelve varios valores y no una lista RDF, así que sh:or/sh:and/sh:xone sobre formas anónimas no se pueden escribir (pyshacl: ShapeLoadError) y una lista mixta en sh:alternativePath da session/bad-node. Además kimun declare add --to F --context C crea el archivo con un (ns C) vacío, así que formas con prefijos (rdf/, dcterms/, specir.onto/) no resuelven y se rechazan; specIR lo rodea con una forma semilla y kimun edit.

## Goal

_Describe the concrete result this task must produce._

Hay una forma de escribir una lista RDF en una declaración, y sh:or, sh:and, sh:xone y sh:alternativePath mixto funcionan; declare add --context acepta --require NS, repetible, y el archivo que crea resuelve los prefijos de la forma.

## Scope

_State what is in scope and what is out of scope._

components/declare/src/kimun/declare/{gate,declare}.cljc y components/session/src/kimun/session/session.cljc (emit-shape-kv!, en los dos), que pasa a un solo lugar, components/graph/src/kimun/graph/shape_form.cljc, porque declare está en su tope de líneas y este solo baja, components/ops/src/kimun/ops/declare.cljc (add-form!), bases/cli/src/kimun/cli/{specs.cljc,commands/declare.cljc}, docs/v2/06-superficies-y-cli.md (fila declare add), y los tests components/rdf/test/kimun/rdf/shapes_test.cljc, components/declare/test/kimun/declare/declare_test.cljc y bases/cli/test/kimun/cli/declare_fixes_test.cljc. Fuera de alcance: turtle.cljc, que ya serializa un vector como lista RDF; la herramienta MCP kimun_declare_add; agregar varias formas por llamada, que ya se puede con (do …); y los términos que empiezan con dígito, que son números para el lector de Clojure.

## Implementation Path

_Outline the expected implementation route or affected surface._

Listas. Hoy emit-shape-kv! convierte un vector de mapas en varios valores (correcto para sh/property) y un vector que mezcla mapas y términos falla con bad-node. Regla nueva, sin sintaxis nueva: (a) si el predicado es sh/or, sh/and, sh/xone, sh/path o sh/alternativePath, un vector es una lista RDF; (b) para cualquier otro predicado, un vector solo de mapas sigue siendo varios valores y un vector sin mapas sigue como hoy; (c) un vector mixto es una lista con cualquier predicado. En una lista, cada mapa se vuelve un nodo blanco con el mismo hash que hoy (salt, predicado, índice, contenido), se emite UNA proposición cuyo objeto es el vector de nodos en orden, y luego las proposiciones de cada nodo blanco. direct-shape-quads (rdf/shapes.cljc) ya recorre los nodos blancos dentro de un vector. La expansión y el conjunto de predicados viven una sola vez, en kimun.graph.shape-form (components/graph), y la usan declare.cljc y session.cljc, que emiten lo mismo; el hash sigue siendo sha256-hex20 de gate.cljc.

Requires. declare add --context C --require NS (repetible) crea el archivo con (ns C (:require …)): un NS vocab.X entra como [vocab.X :as X] y cualquier otro como [NS], que ya permite escribir el nombre completo (specir.onto/Decision). Se elige lo explícito y no inferir de los prefijos, porque un prefijo no dice de qué contexto viene. Sin --context, un archivo que no existe da el cli/usage de siempre. --require con un archivo que ya existe es error de uso (cli/usage) y no escribe nada; un NS que no existe da el declare/unknown-context de siempre y no crea el archivo.

Tests. shapes_test, con pySHACL: una forma con sh:or de dos formas anónimas ({sh/property [{sh/path nombre sh/minCount 1}]} y lo mismo con codigo) da una violación para el sujeto sin nombre ni código y ninguna para el que tiene código; lo mismo con sh:and (viola si falta uno) y sh:xone (viola con los dos); y una forma con sh/path {sh/alternativePath [nombre {sh/inversePath apoda}]} y sh/minCount 1. declare_test: sh/property con dos mapas sigue dando dos proposiciones; sh/or con dos mapas da una, con un vector; la lectura de declare y la sesión dan los mismos ids. declare_fixes_test: crear con --require vocab.rdf --require specir.onto y la forma (rdf/type x specir.onto/Decision) la agrega; --require sobre un archivo existente es cli/usage. Una opción repetible del CLI toma un valor cada vez que se la nombra (:repeated-opts en args.cljc), para que --require no se trague la FORMA.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.declare kimun.session kimun.rdf.shapes-test
- bb test kimun.cli.declare kimun.cli.main-test kimun.ops.declare-test

## Done When

_Name the observable condition that makes the task complete._

Test con una forma sh:or sobre formas anónimas que valida con pyshacl; test de declare add --context con requires que crea un archivo cuyas formas resuelven; bb lint y tests tocados en verde.

FILE:instruccion
Cold-bundle de la tarea task-declarar-listas-rdf-en-formas-shacl-sh-or-sh-and-sh-xone-alternativepath-y-requires-en-declare-add-c: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
