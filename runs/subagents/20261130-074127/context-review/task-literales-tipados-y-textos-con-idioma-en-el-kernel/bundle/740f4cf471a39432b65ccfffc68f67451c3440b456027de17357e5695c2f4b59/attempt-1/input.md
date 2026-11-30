FILE:desk/tasks/task-literales-tipados-y-textos-con-idioma-en-el-kernel.md
---
sldb:
  by: agent
  at: '2026-11-30T07:25:34Z'
  authority: generated
  via: create_document
id: task-literales-tipados-y-textos-con-idioma-en-el-kernel
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Literales tipados y textos con idioma en el kernel

## Rationale

_Explain why this task exists or the business driver behind it._

JP aprobo el 2026-11-30 los literales tipados en el kernel («si, me sorprende que no lo hayamos tenido antes»; docs/v2/drafts/diseno-modelo-semantico-del-grafo.md §1 y §4.1). Hoy un literal es string, numero, keyword o booleano sin tipo (kimun.kernel.graph.types/node-kind :literal), y en Datalevin solo guarda su etiqueta (kimun.kernel.query.datalog, rama :literal). Los vocabularios estandar (PROV-O, OWL-Time, Dublin Core, QUDT) necesitan fechas, duraciones, decimales y textos con idioma. Es la pieza del modelo semantico que ya esta decidida; el resto espera las decisiones pendientes (docs/v2/drafts/decisiones-pendientes.md).

## Goal

_Describe the concrete result this task must produce._

Una proposicion puede tener como B (y como A cuando hoy se admite un literal) un literal con tipo XSD o un texto con idioma, escrito en la gramatica Clojure de las declaraciones, guardado con su tipo en kernel.graph.db y en Datalevin, consultable por Datalog y mostrado con su tipo por las operaciones que hoy muestran literales, sin cambiar el id de ninguna proposicion existente.

## Scope

_State what is in scope and what is out of scope._

Dentro: (1) forma de dato en el kernel: un literal tipado es el mapa {:literal "<forma lexica>" :datatype "xsd:<tipo>"} y un texto con idioma es {:literal "<texto>" :lang "<etiqueta BCP 47>"}. node-kind lo reconoce como :literal. Los escalares de hoy (string, numero, keyword, booleano) siguen igual y conservan sus ids. (2) Tipos admitidos y su validacion lexica en kimun.kernel.graph.literal (nuevo, en el modulo Grafo): xsd:string, xsd:boolean, xsd:integer, xsd:nonNegativeInteger, xsd:decimal, xsd:double, xsd:date, xsd:dateTime, xsd:dateTimeStamp, xsd:time, xsd:duration, xsd:gYear, xsd:gYearMonth, xsd:anyURI; una forma lexica invalida es el error graph/bad-literal con el tipo y la forma. (3) Gramatica: en las declaraciones (lib.session y el lector lib.declare) se leen los tags #xsd/<tipo> "forma" (por ejemplo #xsd/date "2026-11-30", #xsd/duration "P3D", #xsd/decimal "37.5") y #lang/<etiqueta> "texto" (por ejemplo #lang/es "creador"); #inst "..." se lee como xsd:dateTime con su forma lexica ISO. (4) Datalevin: kimun-schema gana :literal/lexical, :literal/datatype y :literal/lang (strings); la entidad de un literal tipado los lleva y su :entity/label es la forma lexica. (5) Datalog puede consultar por :literal/datatype y :literal/lang. (6) Salida: las operaciones del SDK y las respuestas que hoy muestran un literal muestran el mapa con su tipo; kimun.kernel.base.ref/endpoint-ref de un literal tipado sigue siendo nil como hoy para literales. (7) canon y bb oracle: el mapa cae en el subconjunto EDN que canon ya imprime (strings y keywords); se agrega a test/fixtures/nodes.edn al menos un nodo con literal tipado y otro con idioma, con su id congelado, y scripts/canon_oracle.py lo comprueba sin cambios de codigo (si hiciera falta un cambio, el REPORT lo explica). (8) Docs: docs/v2/principios.md donde nombre literales, docs/v2/03-estandares-de-codigo.md si cambia algo, y en el diseno del modelo semantico §4.1 una nota fechada de que esto ya existe. Fuera: terminos anonimos por huella, colecciones como valor, IRI por contexto, vocabularios, conversiones de unidades (QUDT), comparar literales por valor (orden de fechas): solo igualdad de forma lexica y tipo.

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree nuevo /home/jp/proyectos/kimun-literales, rama feat/literales, desde main. DECISIONES: (a) los ids de todas las proposiciones existentes no cambian: se compara (certainty), bin/kimun declare anchors y el conteo de proposiciones de este repo antes y despues, y deben ser identicos. (b) Un numero Clojure sigue siendo un escalar sin tipo; el tipo solo existe cuando se escribe con tag. (c) La validacion lexica usa expresiones regulares de la spec de XSD 1.1 para cada tipo (sin parsear calendario: 2026-02-30 con forma valida pasa). (d) Pruebas: test/kimun/kernel/graph/literal_test.cljc y casos en las pruebas de sesion y de datalog que declaren con tags y consulten por tipo e idioma. (e) Comandos: todo bb y bin/kimun como flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter $HOME/bin/memcap 3 bb ...; playwright sin flock. (f) Evidencia en runs/subagents/2026-11-30-task-literales-tipados/; REPORT.md lo escribe el coordinador.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 mismatches, con los nodos nuevos)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas; identico antes y despues)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)

## Done When

_Name the observable condition that makes the task complete._

Una declaracion con #xsd/date, #xsd/decimal, #inst y #lang/es carga, queda en kernel.graph.db y en Datalevin con su tipo o idioma, se consulta por Datalog por tipo e idioma, una forma invalida da graph/bad-literal, los ids existentes no cambian, bb oracle comprueba los nodos nuevos, suite e invariantes verdes; evidencia en runs/subagents/2026-11-30-task-literales-tipados/.

FILE:instruccion
Cold-bundle de la tarea task-literales-tipados-y-textos-con-idioma-en-el-kernel: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 mismatches, con los nodos nuevos)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas; identico antes y despues)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)

