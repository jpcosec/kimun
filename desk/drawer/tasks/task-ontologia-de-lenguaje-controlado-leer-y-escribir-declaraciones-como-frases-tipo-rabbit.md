---
sldb:
  by: agent
  at: '2026-12-17T17:58:51Z'
  authority: generated
  via: save_document_payload
id: task-ontologia-de-lenguaje-controlado-leer-y-escribir-declaraciones-como-frases-tipo-rabbit
status: deferred
summary: ''
tags:
- source:inbox
current_node: ''
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: ''
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Ontologia de lenguaje controlado: leer y escribir declaraciones como frases (tipo Rabbit)

## Rationale

_Explain why this task exists or the business driver behind it._

Promoted from the inbox note `desk/inbox/20261217-145803-suggestion-ontologia-de-lenguaje-controlado-leer-y-escribir-declaraciones-como-frases-tipo-rabbit.md`.

## Goal

_Describe the concrete result this task must produce._

Un paquete mas (ontologia) que declara las formas de frase de un español controlado y como se dice cada relacion, con el que una declaracion se lee como frase y una frase se convierte en la misma declaracion.

## Scope

_State what is in scope and what is out of scope._

Origen: Dueño 2026-12-17: «Dejalo en drawers para kimun, es una ontologia mas». No es trabajo inmediato. Surgio en legos (rama vitrina-cocina): alli una regla guarda su SPARQL entero como literal (`legos.onto/rule-query`), el grafo no puede decir que relaciones usa, y su explicacion se escribe aparte. Rabbit (Hart, Johnson y Dolbear, ESWC 2008, https://doi.org/10.1007/978-3-540-68234-9_27) es ingles controlado traducible a OWL; sus autores probaron la comprension con 223 estudiantes.

Dentro: conceptos, instancias, subclase, subpropiedad, transitividad («si A depende de B y B depende de C...»), disyuncion y «todo X tiene un Y». La fuente sigue siendo la declaracion en Clojure (en Rabbit manda la frase). Fuera: «usualmente», traduccion libre con un LLM y reglas por ausencia («importa algo que no existe»), que siguen en SPARQL o SHACL. Por resolver: que OWL RL no aprovecha «todo X tiene un Y» (¿SHACL?); si las reglas como datos van aqui o en otra tarea. Ojo con P15 / decision 38 (docs/v2/14-juego-del-lenguaje.md): descarta plantillas para embeddings; esto es para que lean y escriban personas y agentes.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Declaracion a frase, para revisar una ontologia chica. 2) Frase a declaracion: cada frase calza con una sola forma o da error, y pasa por la validacion de `declare add`. Lecciones del paper: «todo X» en vez de «un X» (no se entendia si era uno o todos), una idea por frase, y evitar jerga como «transitiva» (la entendio 26,8 %).

## Validation

_List the checks required before this task can close._

- 

## Done When

_Name the observable condition that makes the task complete._

Una ontologia de ejemplo va a frases y vuelve a las mismas proposiciones, y una frase ambigua o fuera de la gramatica da error sin escribir nada.
