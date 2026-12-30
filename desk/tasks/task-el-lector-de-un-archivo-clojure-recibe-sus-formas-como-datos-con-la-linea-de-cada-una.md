---
sldb:
  by: agent
  at: '2026-12-30T06:41:28Z'
  authority: generated
  via: create_document
id: task-el-lector-de-un-archivo-clojure-recibe-sus-formas-como-datos-con-la-linea-de-cada-una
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

# El lector de un archivo Clojure recibe sus formas como datos, con la línea de cada una

## Rationale

_Explain why this task exists or the business driver behind it._

legos (2026-12-30) no puede pasar su inventario de código a un reading: :code solo da las definiciones de nivel superior. Faltan las envueltas en let o when, los métodos de protocolo, las que define una macro del proyecto y la marca de privado. En hiccup se ven 47 de 68 públicas. read-string falla dentro de un lector con «No context found», y edn no lee #( ni ^.

## Goal

_Describe the concrete result this task must produce._

Dentro de un reading, una función pura sobre el texto entrega las formas de nivel superior como datos, con sus líneas y su metadata, o el error y su línea si el archivo no se lee.

## Scope

_State what is in scope and what is out of scope._

components/declaration o components/languages (la función que ve el lector), components/clojure (las líneas del docstring de un def con metadata) y sus tests. No se evalúa ni se expande nada del archivo leído, y el doc no se encarece para quien no la usa.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer con edamame, que ya viene con sci y con bb, y exponerla junto a at y files en el entorno de las declaraciones.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

El caso mínimo de legos (rama lector-declarado, runs/medidas/2026-12-30-lector/caso) deja sacar envuelta, metodo y link-to, saber que interno es privada y leer el docstring de con-meta; un archivo roto da su error con línea y no bota a los demás; #= no evalúa nada.
