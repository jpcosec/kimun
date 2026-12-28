---
estado: borrador
posee: diseño y medidas del nodo D9 del plan del grafo contextual, qué hechos ve una regla declarada en un contexto
fuentes: [desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md, docs/v2/tests/agente-nuevo/resultado-base.md, runs/agente-nuevo/2026-12-28-linea-base.md, runs/research/2026-12-28-crab-datomic/reglas-por-contexto/]
al: 2026-12-28
---

# Qué hechos ve una regla declarada en un contexto (D9)

> **Recomendación reemplazada (2026-12-28).** JP corrigió el planteo del que parte este borrador
> («qué hechos ve una regla», «un contexto ve a otro», «adopta sus reglas»): está en
> `desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md`, «Corrección de JP sobre el
> contexto». Las medidas de aquí (§2 a §5, §7, §8 y §11) siguen valiendo; la recomendación y las
> decisiones de §9 no. Las reemplaza `docs/v2/drafts/diseno-coherencia-por-contexto.md`.

> Borrador de diseño (2026-12-28, `task-disenar-como-una-regla-de-un-contexto-se-evalua-sobre-los-hechos-de-ese-contexto`).
> No es autoridad y no cambia código. Cubre el nodo D9 del plan
> (`desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md`). Fuera: la jerarquía de
> contextos (D4) y todo lo de sentido y verdad (capa G). Este borrador dice **qué hechos entran a
> la validación de una regla**; no dice qué significa que un hecho sea verdadero, y nada de lo que
> propone lo fija (§8).
> **Medido** quiere decir que hay un comando y una salida en
> `runs/research/2026-12-28-crab-datomic/reglas-por-contexto/` (§11), sobre el commit `3c9043b1`;
> lo demás es lectura del código, con ruta y línea, y se dice.

## 1. Lo que dicen las medidas

1. **El hallazgo se reproduce.** En el ejemplo, la regla de modo único de QA conforma en `r1`, se
   viola en `r2` (bien) y se viola en `r3` (mal: QA dice solo SAML; el segundo modo es el OAuth de
   Producción). Lo dicen igual `validate-shapes`, `check --context qa` y `doctor` (§2).
2. **En `r1` pasa por casualidad.** La validación recibe un solo grafo sin contextos, y dos hechos
   iguales en dos contextos son un solo triple: «OAuth en QA» y «OAuth en Producción» cuentan uno (§3).
3. **«Solo los hechos de su contexto» (a) no sirve tal cual.** La regla apunta a
   `despliegue/Servicio`, y que `api-de-pagos` es un servicio se dice en el contexto `despliegue`,
   no en `qa`. Con solo `qa` la regla no tiene a quién juzgar y conforma en vacío: en `r2` dice
   «conforma», que es falso. Agregar los vocabularios (`rdfs`, `sh`) no cambia nada (§4, §5).
4. **«Su contexto más los que declare visibles» (b) da el resultado correcto en `r1`, `r2` y `r3`**
   usando como dato lo que el `ns` de `qa` ya declara: `(:require [despliegue …] [vocab.sh …])`.
   Ese dato existe en el archivo pero hoy no se guarda en el grafo (§6).
5. **(b) tiene dos lecturas y los tests las separan.** Si la regla ve desde *su* contexto (b1),
   una regla escrita en un paquete deja de juzgar los hechos de quien usa el paquete (dos tests
   existentes pasan a fallar). Si se evalúa *cada contexto* con las reglas y los hechos que ese
   contexto ve (b2), no cambia ningún test de los corridos y el ejemplo da bien; a cambio, un
   contexto que ve a QA y a Producción adopta la regla de QA y la viola él (§4, §7).
6. **«Como hoy, con el contexto visible» (c) no corrige nada por sí sola.** Los resultados son
   idénticos a los de hoy; la regla da bien solo si se reescribe como consulta SPARQL que nombra su
   propio contexto. Los datos de la validación crecen unas diez veces (§4).
7. **En este repo ninguna opción cambia nada:** `doctor` da la misma violación de formas (una, de
   `kimun.architecture`) con todas. Ninguna forma de este repo juzga hoy hechos de otro contexto,
   así que este repo no distingue las opciones; las distinguen el ejemplo y los tests (§4, §7).
8. **Todo pasa por una sola función.** `doctor`, `check`, `operational-value`, los hooks
   (`shape-violations`), las guardas de las máquinas de estado y el estado de las proyecciones
   llaman a `kimun.shacl.core/validate-shapes`. El cambio mínimo de cualquier opción está ahí (§6).

## 2. El hallazgo reproducido

Armado con `docs/v2/tests/agente-nuevo/armar.sh --hasta 1 DIR` y `--avanzar DIR` dos veces; en
cada revisión, `runs/research/2026-12-28-crab-datomic/reglas-por-contexto/reproducir.sh DIR`
(salidas completas en `salida/reproducir-r1.txt`, `-r2.txt`, `-r3.txt`; aquí recortadas con `…`).

| Revisión | Modos en QA | En Producción | Debería | `validate-shapes` | `check --context qa` (hecho de QA) | `doctor` |
|---|---|---|---|---|---|---|
| `r1` | OAuth | OAuth | cumple | `:conforms true` | `:true` | `verdict: ok`, código 0 |
| `r2` | OAuth, SAML | OAuth | no cumple | `:conforms false` | `:false` | `shapes/Violation`, código 3 |
| `r3` | SAML | OAuth | cumple | `:conforms false` (**falso**) | `:false` (**falso**) | `shapes/Violation`, código 3 (**falso**) |

`r1`:

```
$ DIR/kimun eval '(validate-shapes)' --format text
value: {:engine "pyshacl 0.40.2", :conforms true, :results []}
$ DIR/kimun eval '(mapv (juxt :context (comp :term :b)) (q {:r "despliegue/modo-de-autenticacion"}))' --format text
value: [["produccion" "OAuth"] ["qa" "OAuth"]]
$ DIR/kimun check api-de-pagos --context qa --format text
facts: [… {:id "b915945a…", :r "despliegue/modo-de-autenticacion", :b {:term "OAuth"}, :value :true, :shapes ["qa/ModoUnico"], :results []}
          {:id "b2db2b87…", :r "despliegue/modo-de-autenticacion", :b {:term "OAuth"}, :value :true, :shapes ["qa/ModoUnico"], :results []}]
$ DIR/kimun doctor --format text
summary: {:repairable 0, :expected 1, :error 0, :total 1, …}
verdict: ok
[código 0]
```

`r2`:

```
$ DIR/kimun eval '(validate-shapes)' --format text
value: {:engine "pyshacl 0.40.2", :conforms false, :results [{:type "sh:ValidationResult", :focus "api-de-pagos", :path "despliegue/modo-de-autenticacion", :value nil, :severity "sh:Violation", :source-shape "qa/ModoUnico", :constraint "sh:MaxCountConstraintComponent", :message "More than 1 values on <urn:kimun:term:api-de-pagos>-><urn:kimun:term:despliegue%2Fmodo-de-autenticacion>"}]}
$ DIR/kimun eval '(mapv (juxt :context (comp :term :b)) (q {:r "despliegue/modo-de-autenticacion"}))' --format text
value: [["produccion" "OAuth"] ["qa" "OAuth"] ["qa" "SAML"]]
$ DIR/kimun check api-de-pagos --context qa --format text
facts: [… {:id "b915945a…", … :b {:term "OAuth"}, :value :false, :shapes ["qa/ModoUnico"], …} {:id "b2db2b87…", … :b {:term "OAuth"}, :value :false, …} …]
$ DIR/kimun doctor --format text
✗ doctor/failed: doctor found 1 error(s) from 1 cause(s) and 0 repairable issue(s)
  … {:severity :error, :category :shapes, :code "shapes/Violation", :doc "api-de-pagos", :detail "class despliegue/Servicio, field despliegue/modo-de-autenticacion: expected sh:maxCount 1 (shape qa/ModoUnico): 1 case, e.g. api-de-pagos", …}
[código 3]
```

`r3` (QA dice solo SAML):

```
$ DIR/kimun eval '(validate-shapes)' --format text
value: {:engine "pyshacl 0.40.2", :conforms false, :results [{:type "sh:ValidationResult", :focus "api-de-pagos", :path "despliegue/modo-de-autenticacion", :value nil, :severity "sh:Violation", :source-shape "qa/ModoUnico", :constraint "sh:MaxCountConstraintComponent", :message "More than 1 values on <urn:kimun:term:api-de-pagos>-><urn:kimun:term:despliegue%2Fmodo-de-autenticacion>"}]}
$ DIR/kimun eval '(mapv (juxt :context (comp :term :b)) (q {:r "despliegue/modo-de-autenticacion"}))' --format text
value: [["produccion" "OAuth"] ["qa" "SAML"]]
$ DIR/kimun check api-de-pagos --context qa --format text
facts: [… {:id "b915945a…", :r "despliegue/modo-de-autenticacion", :b {:term "OAuth"}, :value :false, :shapes ["qa/ModoUnico"], …}
          {:id "9010cb56…", :r "despliegue/modo-de-autenticacion", :b {:term "SAML"}, :value :false, :shapes ["qa/ModoUnico"], …}]
$ DIR/kimun doctor --format text
✗ doctor/failed: doctor found 1 error(s) from 1 cause(s) and 0 repairable issue(s)
  … {:severity :error, :category :shapes, :code "shapes/Violation", :doc "api-de-pagos", :detail "class despliegue/Servicio, field despliegue/modo-de-autenticacion: expected sh:maxCount 1 (shape qa/ModoUnico): 1 case, e.g. api-de-pagos", …}
[código 3]
```

`check --context qa` además juzga con la regla de QA el hecho de Producción (`b915945a…`, contexto
`produccion`): lista todos los hechos del término, de cualquier contexto.

## 3. Por qué pasa

Lectura del código (rutas desde la raíz del repo):

- **Los datos son los de todos los contextos, en un grafo sin nombre.**
  `components/shacl/src/kimun/shacl/core.cljc:78` (`data-graph`) llama a `turtle/quads` sin la
  opción `:contexts`, y la línea 94 lo escribe como `:turtle`, que une los grafos
  (`components/rdf/src/kimun/rdf/turtle.cljc:715`, `separation-lost`: «turtle no tiene grafos con
  nombre»). `turtle/quads` ya sabe filtrar por contexto (`turtle.cljc:613-625`, `:contexts`); la
  validación no lo usa.
- **Las formas son las de todos los contextos.** `core.cljc:145-165` (`shapes-graph`) toma todos
  los `def-type` y todos los `(sh/NodeShape …)` del db.
- **El adaptador vuelve a unir.** `adapters/semantic/kimun_semantic/ops.py:386`: `_union(read(…))`
  para los datos y para las formas, y `pyshacl.validate` con `inference="none"`.
- **El contexto solo elige qué formas cuentan, después.**
  `components/shacl/src/kimun/shacl/sdk.cljc:45` (`operational-value-in`) filtra por contexto las
  proposiciones `sh:` para saber qué formas «cubren» el hecho, y lee el reporte de la validación
  de todo (`sdk.cljc:119`). `kimun check` es eso por cada hecho del término
  (`components/shacl/src/kimun/shacl/facts.cljc:5`,
  `components/command/src/kimun/command/commands/evaluate.cljc:80-91`), y `doctor` es
  `(validate-shapes)` entero (`components/doctor/src/kimun/doctor/doctor.cljc:195-222`).
- **Por eso `r1` pasa:** un triple RDF no lleva contexto. «OAuth en QA» y «OAuth en Producción»
  son el mismo triple `api-de-pagos modo OAuth`, y `sh:maxCount 1` cuenta uno. En `r3` son dos
  triples distintos (SAML y OAuth) del mismo sujeto y cuenta dos.

Los demás llamadores, todos sobre la misma función: el hook `shape-violations`
(`components/project-writer/src/kimun/project_writer/guarded.cljc:73`), el estado de una
proyección (`components/project-writer/src/kimun/project_writer/sdk.cljc:227`), las guardas
`conforms` de las máquinas de estado (`components/session/src/kimun/session/session.cljc:214-221`)
y el conteo de `components/document-fields/src/kimun/document_fields/models.cljc:179`.

## 4. Las opciones, medidas

Cómo se midió sin tocar el producto: `medir.clj` abre el proyecto en memoria, toma el db de la
sesión y llama a las mismas funciones que `validate-shapes` (`data-graph`, `shapes-graph` y el
adaptador con pySHACL), pasándoles el db recortado a los contextos que cada opción deja ver. La
corrida «hoy» del script da lo mismo que `validate-shapes` (comprobado en cada salida: «mismos
resultados: true»).

Las opciones:

- **(a) Solo su contexto.** La regla de C ve los hechos de C.
  Variante medida aparte, **a+vocab**: C más los vocabularios que kimun trae (`vocab.*`,
  declarados en `resources/kimun/vocab/`).
- **(b) Su contexto más los que declare visibles.** El único dato que hoy dice algo así es el
  `(:require …)` del `ns` del archivo de declaraciones: `qa` requiere `despliegue` y `vocab.sh`;
  `despliegue` requiere `vocab.rdf` y `vocab.rdfs`. Se midió con ese dato, sin inventar otro
  (el cierre transitivo; con solo los directos da lo mismo en todas las medidas). Dos lecturas:
  - **b1, por regla:** la regla de C ve los hechos de C y de lo que C requiere.
  - **b2, por contexto evaluado:** se valida cada contexto D; en D corren las reglas declaradas
    en D o en lo que D requiere, sobre los hechos de D y de lo que D requiere. Una regla de un
    paquete juzga a quien requiere el paquete.
- **(c) Como hoy, con el contexto de cada hecho visible para la regla.** Los datos siguen siendo
  los de todos los contextos; se les agrega lo que kimun ya exporta para la procedencia (un
  `rdf:Statement` por proposición con `kimun:context`), y la regla que quiera filtrar lo hace
  ella. Medido de dos maneras: **c-datos** (las reglas como están escritas) y **c-reescrita**
  (la regla de QA reescrita a mano como restricción SPARQL que nombra su contexto,
  `c-modo-unico.ttl`).

### 4.1 En el proyecto de ejemplo

Violaciones de `qa/ModoUnico` (`salida/medir-r1.txt`, `-r2.txt`, `-r3.txt`). «Focos» son los
nodos que la regla alcanza a juzgar: los miembros de `despliegue/Servicio` entre los datos
visibles.

| Opción | Contextos visibles desde `qa` | Focos | `r1` | `r2` | `r3` | ¿Da lo esperado? |
|---|---|---|---|---|---|---|
| esperado | | | 0 | 1 | 0 | |
| hoy | 12 (todos) | 1 | 0 | 1 | **1** | no: `r3` |
| (a) solo `qa` | 1 | **0** | 0 | **0** | 0 | no: `r2` (conforma en vacío) |
| a+vocab | 9 | **0** | 0 | **0** | 0 | no: `r2` (igual que a) |
| (b) b1, por regla | 10 (`qa`, `despliegue`, 8 vocabularios) | 1 | 0 | 1 | 0 | sí |
| (b) b2, por contexto evaluado | 10, en la corrida de `qa` | 1 | 0 | 1 | 0 | sí |
| (c) c-datos | 12 (todos) | 1 | 0 | 1 | **1** | no: igual que hoy |
| (c) c-reescrita | 12 (todos) | 1 | 0 | 1 | 0 | sí, con la regla reescrita |

En b2 el contexto `qa` es el único de los 12 que tiene alguna regla visible: `produccion` y
`despliegue` no requieren a `qa`, así que no se evalúa ninguna regla en ellos.

Lo que cuesta (c): los datos de la validación pasan de 3197 líneas de Turtle a 3197 más
30.587 de reificación; una validación, de 111 ms a 1138 ms (`r3`). Y la regla ya
no se puede escribir con `sh:maxCount`: cuenta triples, y un triple no lleva contexto.

### 4.2 Una regla que compara ambientes

Para ver qué pasa con (b) cuando un contexto ve a los dos ambientes, sobre una copia del ejemplo
en `r3` se agregó `consistencia.clj`: un contexto `consistencia` que requiere a `qa` y a
`produccion` y declara `consistencia/MismoModo`, un solo modo por servicio entre los dos
(`salida/medir-r3-consistencia.txt`). Esperado: `MismoModo` se viola (SAML en QA, OAuth en
Producción) y `qa/ModoUnico` no.

| Opción | `consistencia/MismoModo` | `qa/ModoUnico` |
|---|---|---|
| esperado | 1 | 0 |
| hoy | 1 | **1** |
| (a) | **0** (sin focos) | 0 |
| (b) b1 | 1 | 0 |
| (b) b2 | 1, en la corrida de `consistencia` | 0 en la corrida de `qa`; **1 en la de `consistencia`** |

Con b2 la regla de QA vuelve a salir violada, pero en el contexto `consistencia`: al requerir a
`qa`, ese contexto ve sus reglas además de sus hechos, y las aplica sobre todo lo que ve (QA y
Producción). La corrida de `qa` conforma. Es la otra cara de lo que hace que b2 sirva para los
paquetes (§7): quien ve un contexto adopta sus reglas. Con b1 no pasa, y los paquetes dejan de
juzgar a quien los usa. Es la decisión 2 de §9.

### 4.3 En este repo

`medir.sh .` (`salida/medir-kimun.txt`): 12.361 proposiciones en 20 contextos, 7 de ellos con
formas (`desk`, `kimun.architecture`, `sldb.addresses`, `sldb.onto`, `wiki.core`, `wiki.docs`,
`work.flow`). `bin/kimun doctor` da hoy 2 errores, uno solo de formas (`shapes/Violation` de
`PureNamespace.shape` sobre `components/datom-mapping/src/kimun/datom_mapping/datalog.cljc`; el
otro es `types/invalid`, que no pasa por SHACL).

| Opción | Violaciones de formas | Desaparecen | Aparecen |
|---|---|---|---|
| hoy | 1 | | |
| (a) | 1 | 0 | 0 |
| a+vocab | 1 | 0 | 0 |
| (b) b1 | 1 | 0 | 0 |
| (b) b2 | 1 | 0 | 0 |
| (c) c-datos | 1 | 0 | 0 |

No cambia nada con ninguna, y la razón está medida en la misma salida: las reglas de
`kimun.architecture` y de `desk` juzgan nodos tipados en su propio contexto (5 y 16 focos, los
mismos con todas las opciones), y las de los otros cinco contextos no tienen hoy ningún miembro
de sus clases objetivo en el repo (0 focos con todas). Este repo no tiene ninguna regla que
juzgue hechos de otro contexto, así que no sirve para elegir entre las opciones. (c) no se midió
aquí con reglas reescritas: ninguna regla de este repo necesita filtrar por contexto. Sus datos pasarían de 11.958 líneas a
11.958 más 111.523; una validación, de 503 ms a 4719 ms.

Costo de b2 aquí: 7 validaciones (una por contexto con alguna regla visible) en 1217 ms, contra
una de 503 ms hoy; es una sola medida de cada una y no cuenta compilar el Turtle de cada conjunto
de contextos visibles (hoy se compila uno solo).

## 5. Los hechos de vocabulario y de otros contextos que una forma necesita

Qué necesita pySHACL en el grafo de datos para juzgar una forma, y dónde vive hoy:

| Lo que la forma necesita | Dónde vive | (a) | (b) | (c) |
|---|---|---|---|---|
| La forma misma (`sh:targetClass`, `sh:property`, `sh:path`, …) | el contexto de la forma; va en el grafo de formas, no en el de datos (`core.cljc:108-143`) | la tiene | la tiene | la tiene |
| El vocabulario SHACL (`vocab.sh`, 1116 proposiciones) | `vocab.sh` | no lo necesita: pySHACL no lee el vocabulario de los datos | ídem | ídem |
| Que el foco sea de la clase objetivo (`rdf:type`) | donde se tipó el nodo: en el ejemplo, `despliegue` | **falta** si el nodo se tipó en otro contexto: la forma queda sin focos y conforma | lo tiene si ese contexto es visible | lo tiene |
| `rdfs:subClassOf` hacia la clase objetivo (`sh:targetClass` y `sh:class` siguen subclases en los datos; el adaptador no infiere, `ops.py:388`) | el contexto que declara la subclase; los de los vocabularios; y `kimun.hierarchy`, que kimun calcula de los nombres con punto (`components/graph/src/kimun/graph/hierarchy.cljc:23`) | falta lo de otros contextos | lo de los contextos visibles; `kimun.hierarchy` no lo requiere nadie | lo tiene |
| Los valores de la propiedad (`sh:path`) | el contexto de cada hecho | solo los de C | los visibles | todos, mezclados |

Medido: agregar los vocabularios a (a) no cambia ningún resultado, ni en el ejemplo ni en este
repo (`a` y `a+vocab` dan lo mismo en todas las filas). Lo que a (a) le falta en el ejemplo no es
vocabulario: es el hecho de dominio `(rdf/type api-de-pagos despliegue/Servicio)`, que vive en
`despliegue`. Agregar `kimun.hierarchy` a (b) tampoco cambia nada aquí (variante `b+jer`).

Dónde viven hoy los hechos que las formas necesitan (misma salida, tabla «hechos que las formas
de cada contexto necesitan»): en el ejemplo, la única pertenencia a la clase objetivo de `qa`
está en `despliegue`; en este repo, las 16 de `desk` y las de `kimun.architecture` están en su
propio contexto, y los `subClassOf` hacia clases objetivo también (`desk` 7, `sldb.onto` 1,
`wiki.core` 4). Ninguna forma de este repo depende hoy de un `subClassOf` de un vocabulario.

Lo que (b) deja abierto y decide JP (§9): si lo calculado (`kimun.hierarchy`; `kimun.reasoned`,
donde `(reason)` deja lo que infiere, `components/reasoner/src/kimun/reasoner/core.cljc:14`) es
visible desde todos los contextos, desde ninguno o desde los que lo declaren.

## 6. El cambio de código de cada opción

Nada de esto se hizo. Todas las opciones se resuelven dentro de `kimun.shacl.core/validate-shapes`
porque todos los llamadores pasan por ella (§3).

**Común a (a) y (b)** (validar por contexto):

| Archivo | Función | Cambio |
|---|---|---|
| `components/shacl/src/kimun/shacl/core.cljc` | `data-graph` (67) | recibe los contextos visibles y los pasa a `turtle/quads` como `:contexts` (línea 78; la opción ya existe, `components/rdf/src/kimun/rdf/turtle.cljc:613-625`); filtra igual los nodos tipados (línea 92) |
| ídem | `shapes-graph` (145), `direct-shape-quads` (108) | reciben los contextos cuyas formas corren: filtran `(:types db)` (161) y las raíces `sh:NodeShape` (112-122) por `:context` |
| ídem | `validate-shapes` (193) | una llamada al adaptador por contexto con formas; cada resultado lleva `:context`; el reporte dice qué contextos entraron a cada corrida (el alcance de la corrida, que G5 necesita) |
| `components/shacl/src/kimun/shacl/sdk.cljc` | `operational-value-in` (23) | los tipos de A (41) y las formas que cubren (45) salen de los hechos visibles, no de todos ni de un solo contexto; el reporte que lee es el de ese contexto (119) |
| `components/doctor/src/kimun/doctor/doctor.cljc` | `check-shapes` (195) | el contexto entra en la clave de agrupación (`::group`) y en el titular |
| `docs/v2/06-superficies-y-cli.md`, `catalog` de `sdk.cljc` | | lo que dicen `validate-shapes`, `operational-value` y `check --context` |

`adapters/semantic` no cambia: sigue recibiendo un grafo de datos y uno de formas por llamada.
`facts.cljc` y `evaluate.cljc` no cambian de código.

**(a)** no necesita más: los contextos visibles de C son `#{C}`.

**(b)** necesita además el dato y la función:

| Archivo | Función | Cambio |
|---|---|---|
| `components/declaration/src/kimun/declaration/core.cljc` | `ns-info` (1129-1172) ya calcula `:requires`; la emisión de `:def-context` (1519-1520) | hoy solo se emite `:def-context` si el `ns` declara `:iri`; se emite siempre, con `:requires` |
| `components/graph/src/kimun/graph/db.cljc` | `apply-def-context` (485-496) | hoy exige `:iri` y guarda `{:context :iri :at}`; acepta un contexto sin `:iri` y guarda `:requires`. Un contexto como `qa` hoy no tiene entrada en `(:contexts db)` |
| ídem | nueva, p. ej. `visible-contexts` | de un contexto, él y el cierre de lo que declara visible; el único lugar que cambia cuando D4 decida la jerarquía |
| `components/datom-mapping/src/kimun/datom_mapping/datalog.cljc` | (320-321) | sin cambio de esquema hoy: el contexto se guarda entero en `:context/edn`. Con D1 pasa a ser una ref entre contextos |

b1 y b2 difieren solo en el bucle de `validate-shapes`: por contexto con formas (b1) o por
contexto con alguna forma visible (b2).

**(c)**:

| Archivo | Función | Cambio |
|---|---|---|
| `components/shacl/src/kimun/shacl/core.cljc` | `data-graph` (78) | `:provenance? true`, o una proyección más corta que solo emita `rdf:Statement` con sujeto, predicado, objeto y `kimun:context` |
| las reglas de cada proyecto y paquete | | cada regla que deba valer por contexto se reescribe como `sh:sparql` y nombra su contexto (`c-modo-unico.ttl`) |
| `components/shacl/src/kimun/shacl/sdk.cljc` | `operational-value-in` (52-57) | hoy una forma «cubre» un hecho si tiene `sh:property` con `sh:path R`; una regla `sh:sparql` no tiene `sh:path`, así que el hecho pasa a `:unknown` aunque la regla lo juzgue. Habría que definir otra forma de saber qué regla cubre qué hecho (lectura del código, no medido) |

Pasarle a pySHACL los contextos como grafos con nombre no aísla nada: probado con un caso mínimo
(`grafos-con-nombre.py`), pySHACL 0.40.2 valida un `Dataset` como la unión de sus grafos.

## 7. Los tests que cambian de resultado

Medido sin cambiar el producto: `tests-con-parche.clj` redefine en el proceso
`kimun.shacl.core/validate-shapes` con la validación por contexto de cada opción y corre los
tests que usan formas (18 namespaces, `tests-ns.txt`). Se compara contra la misma corrida sin
redefinir (`salida/tests.txt`). En Babashka los tests llegan 45 veces a `validate-shapes`, todas
sobre un db con más de un contexto; cinco de esos namespaces tienen tests que piden la JVM y se
corrieron además ahí (19 llamadas).

| Opción | Babashka, 18 namespaces | JVM, los 5 que Babashka no corre enteros | Tests que cambian |
|---|---|---|---|
| hoy | 1056 comprobaciones pasan, 12 fallan, 3 errores (piden la JVM) | 334 pasan, 0 fallan | |
| (a) | 5 fallas nuevas | 7 fallas | `check-judges-the-facts-against-the-shapes-of-another-context` (1), `shacl-keeps-the-addresses-consistent` (4), `sldb-synthetic-corpus-ingestion-shacl-and-roundtrip` (2, solo corre en la JVM) |
| (b) b1 | 4 fallas nuevas | 6 fallas | `shacl-keeps-the-addresses-consistent` (4), `sldb-synthetic-corpus-ingestion-shacl-and-roundtrip` (2) |
| (b) b2 | ninguna: las mismas 1056, 12 y 3 | ninguna: 334 pasan | ninguno |

Los tres tests que cambian dicen para qué se usa hoy la mezcla de contextos:

- `components/command/test/kimun/command/commands/evaluate_test.cljc:59`
  (`check-judges-the-facts-against-the-shapes-of-another-context`): los hechos viven en `datos`,
  la forma en `formas`, y `formas` requiere a `datos`. Es el caso del ejemplo. Con (a) la forma
  queda sin focos y `check --context formas` contesta `true` donde el test espera `false`
  (`true` porque el parche no toca `operational-value-in`, que sigue viendo los tipos de todos
  los contextos; con ese recorte hecho contestaría `unknown`, como en §8).
- `kimun/packages/sldb/addresses/test/sldb/addresses_test.cljc:75`
  (`shacl-keeps-the-addresses-consistent`): las formas viven en el paquete `sldb.addresses` y los
  hechos en `demo.sample` y `demo.broken`, que requieren al paquete. Es la dirección contraria:
  la regla es de una biblioteca y juzga a quien la usa. Con (a) y con b1 la validación contesta
  «conforma» con cero resultados donde el test espera tres violaciones; con b2 pasa.
- `projects/kimun/test/kimun/sldb_packages_test.cljc:123`
  (`sldb-synthetic-corpus-ingestion-shacl-and-roundtrip`): lo mismo con el corpus sintético de
  sldb. Con (a) y con b1 el reporte de la proyección dice que conforma, con 0 violaciones donde
  el test espera 2; con b2 pasa.

(c) no se corrió contra los tests: con las reglas como están da los resultados de hoy (c-datos,
medido en el ejemplo y en este repo), así que los tests que miran resultados no cambian; los que
comparen el texto del grafo de datos sí (no encontré ninguno: `grep data-graph` en los tests no
da nada).

## 8. El valor operacional por hecho y contexto

Hoy `(operational-value id {:context c})` es un índice SHACL por (hecho, contexto), calculado y
nunca escrito (`docs/v2/drafts/preguntas-abiertas.md`, fila `D-G-operacional`): las formas
declaradas en `c` que cubren el hecho, leídas contra el reporte de todos los contextos. Este
borrador no toca qué significa ese valor; solo cambia **qué hechos entran a la validación** de la
que se lee.

Medido en el ejemplo (`--ov` de `medir.clj`), valor bajo el contexto `qa`:

| Hecho | Revisión | hoy | (a) | (b) |
|---|---|---|---|---|
| OAuth en `qa` | `r1` | `:true` | `:unknown` | `:true` |
| OAuth en `qa` | `r2` | `:false` | `:unknown` | `:false` |
| SAML en `qa` | `r2` | `:false` | `:unknown` | `:false` |
| SAML en `qa` | `r3` | `:false` | `:unknown` | `:true` |
| OAuth en `produccion` | `r1` | `:true` | no entra | no entra |
| OAuth en `produccion` | `r2`, `r3` | `:false` | no entra | no entra |

- Con (a) todo queda `:unknown`: sin el `rdf:type` de `despliegue`, ninguna forma cubre el hecho.
- Con (b) el hecho de QA da lo esperado en las tres revisiones.
- El hecho de Producción **no entra** a la validación de `qa` con (a) ni con (b): `qa` no lo ve.
  Hoy `check api-de-pagos --context qa` lo juzga con la regla de QA. Qué contesta kimun cuando se
  pregunta por un hecho bajo un contexto que no lo ve es decisión de JP (§9, 5).
- Bajo su propio contexto, el hecho de Producción da `:unknown` hoy (medido en `r3`:
  `kimun check api-de-pagos` sin `--context`, `salida/check-r3-sin-contexto.txt`) y lo seguiría
  dando con (a) y (b): ninguna forma se declara en `produccion` ni es visible desde ahí.
- Con (c) el valor de un hecho juzgado por una regla `sh:sparql` pasa a `:unknown` (§6).

El índice queda igual de derivado: una corrida por contexto, con su alcance (qué contextos
entraron), de la que se lee el valor de cada hecho visible. No se guarda nada nuevo.

## 9. Recomendación y decisiones para JP

**Recomiendo (b) en su lectura b2**: se valida por contexto; en un contexto D corren las reglas
visibles desde D sobre los hechos visibles desde D, y cada resultado dice en qué contexto se
evaluó. Por qué:

- Es la única opción que cumple las tres cosas: da lo esperado en `r1`, `r2` y `r3` con la
  regla como está escrita, no cambia ningún resultado en este repo y no cambia ningún test de los
  corridos (§4, §7).
- (a) calla: una regla cuyo objetivo se tipó en otro contexto conforma en vacío, sin aviso
  (`r2`). Es peor que el defecto de hoy, que al menos se ve.
- (c) deja el defecto como está para toda regla ya escrita, obliga a escribir en SPARQL lo que
  hoy se escribe con `sh:maxCount`, multiplica por diez los datos de cada validación y rompe la
  manera en que se sabe qué regla cubre qué hecho.
- b1 apaga las reglas de los paquetes sobre quien los usa.
- Respeta el principio (`docs/v2/00-nucleo.md` 1.2 y 1.3; `docs/v2/14-juego-del-lenguaje.md` §3):
  un hecho pertenece a un contexto y cruzar de uno a otro exige algo declarado. Aquí lo declarado
  es lo que `visible-contexts` lea; D4 puede cambiar ese dato sin tocar la validación.

Lo que decide JP, con sus opciones:

1. **Qué ve una regla: (a), (b) o (c).** Recomendado: (b).
2. **Si es (b): desde dónde se mira.** Es la decisión de fondo, y las medidas no la cierran:
   - **b1**, la regla ve desde el contexto donde se escribió. Las reglas son locales. Costo
     medido: las reglas de un paquete dejan de juzgar a quien lo usa (dos tests, §7); habría que
     decir de otro modo que una regla es «de biblioteca».
   - **b2**, se evalúa cada contexto con lo que ve, reglas incluidas. Quien ve un contexto adopta
     sus reglas. Costo medido: un contexto que ve a `qa` y a `produccion` vuelve a violar la regla
     de QA, en ese contexto (§4.2); y una regla escrita en un contexto compartido se aplica por
     separado en cada contexto que lo requiere (una de modo único en `despliegue` valdría en `qa`
     y en `produccion`, cada una con sus hechos).
   - **b3**, dos datos distintos: «veo los hechos de X» y «adopto las reglas de X». No existe hoy
     ninguno de los dos como dato y no se midió.

   Recomiendo b2: no cambia ningún test ni ningún resultado de este repo, y cada resultado dice
   en qué contexto se evaluó, así que «¿QA cumple su regla?» se contesta con la corrida de `qa`.
3. **Qué dato dice que un contexto ve a otro.** No lo decide este borrador. Opciones:
   (i) el `(:require …)` del `ns`, el único que existe hoy y con el que se midió: no pide
   escribir nada nuevo, pero mezcla «uso nombres de ese contexto» con «veo sus hechos» (si `qa`
   requiriera a `produccion` para reusar un nombre, volvería el defecto);
   (ii) un dato propio, separado del `require`: lo que D4 llama jerarquía y reglas de transporte
   (`docs/v2/drafts/diseno-grafo-publicado-crab.md`, D4);
   (iii) el nombre con puntos (`despliegue.qa` bajo `despliegue`), como hoy se calcula
   `kimun.hierarchy` para los términos; los contextos de hoy no están nombrados así.
   Recomiendo empezar con (i) detrás de una sola función y cambiarla cuando se decida D4.
   Decide también si la visibilidad es transitiva (medido: directo y transitivo dan lo mismo aquí).
4. **Lo calculado** (`kimun.hierarchy`, `kimun.reasoned`, `kimun.session`): visible desde todos
   los contextos, desde ninguno, o solo desde los que lo declaren. Medido: agregar
   `kimun.hierarchy` no cambia nada en el ejemplo ni en este repo. Ojo con `kimun.reasoned`:
   `(reason)` infiere sobre todos los contextos juntos, que es el mismo defecto en otro motor (D4).
5. **Qué contesta kimun por un hecho bajo un contexto que no lo ve** (`check A --context C`,
   `operational-value … {:context C}`): hoy lo juzga igual. Opciones: no listarlo; listarlo como
   «no visible desde C»; o `:unknown`. Toca cómo se nombran los valores, que es de la capa G: no
   lo fijo.
6. **Una regla que compara contextos** (p. ej. «QA y Producción usan el mismo modo»): con (b) se
   escribe en un contexto que ve a los dos (medido, §4.2: se viola en `r3`, como debe, y `qa`
   sigue conforme). ¿Alcanza, o hace falta además una validación de «todos los contextos juntos»
   pedida a propósito?
7. **Si `validate-shapes` sin argumentos sigue devolviendo un solo veredicto** (`:conforms` de
   todas las corridas) o uno por contexto. `doctor` y los hooks leen `:results`; el cambio
   compatible es dejar `:conforms` como la conjunción y agregar el desglose.

## 10. Lo que no se midió

- **El cambio real.** Las opciones se midieron llamando a las funciones del producto con el db
  recortado (`medir.clj`) y redefiniendo `validate-shapes` en el proceso de los tests
  (`tests-con-parche.clj`). `kimun doctor` y `kimun check` con el cambio hecho no existen; lo que
  darían se deduce de que ambos leen esa función (§3).
- **Un proyecto que use reglas de paquetes sobre sus propios hechos.** Este repo no tiene ninguno
  (§4.3); la única evidencia de esa dirección son los tests de `sldb.addresses` y del corpus
  sintético de sldb. Falta medir b2 sobre un consumidor real (deskops con los paquetes sldb).
- **(c) con las reglas de este repo reescritas**: solo se reescribió la del ejemplo.
- **La suite completa.** Se corrieron los 18 namespaces que nombran formas o `validate-shapes`;
  un test que llegue a la validación por otro camino no está.
- **El costo con la base publicada como grafo** (E1: una vista RDF por publicación). Aquí cada
  corrida compila el Turtle de los contextos visibles desde el mapa en memoria.
- **`what-if` y la validación antes de publicar (C1, C2)**: `assert-prop` deja la proposición en
  `kimun.session`, que ningún contexto ve; con (b) una prueba en memoria no entra a la validación
  de `qa` hasta que se pueda decir en qué contexto va. Lectura del código, no medido.
- **Los `def-type` atados desde otro contexto** (`type-of` en un contexto, `def-type` en otro):
  no hay caso en el ejemplo ni en este repo; en el script se filtran por `:context` igual que las
  proposiciones.

## 11. Cómo reproducir

Todo en `runs/research/2026-12-28-crab-datomic/reglas-por-contexto/` (2026-12-28, commit
`3c9043b1`, pySHACL 0.40.2), con `KIMUN_POD` y `KIMUN_SEMANTIC_PYTHON` apuntando al checkout
principal y el candado y el tope de memoria de `docs/operacion-agentes.md`:

```bash
KIMUN_PREFIJO="timeout 900 flock /tmp/kimun-bb.lock $HOME/bin/memcap 3" KIMUN_UNA_JVM=1 \
  docs/v2/tests/agente-nuevo/armar.sh --hasta 1 DIR          # y --avanzar DIR para r2 y r3
R=runs/research/2026-12-28-crab-datomic/reglas-por-contexto
$R/reproducir.sh DIR                                          # §2, en cada revisión
$R/medir.sh DIR/proyecto --ov despliegue/modo-de-autenticacion --c-formas $R/c-modo-unico.ttl   # §4.1, §8
cp -r DIR/proyecto DIR/copia && cp $R/consistencia.clj DIR/copia/kimun/ && $R/medir.sh DIR/copia   # §4.2
$R/medir.sh . --muestra 3                                     # §4.3
timeout 1500 flock /tmp/kimun-bb.lock ~/bin/memcap 4 \
  bb --config bb.edn $R/tests-con-parche.clj hoy,a,b,b2 $(cat $R/tests-ns.txt)                    # §7
timeout 2700 flock /tmp/kimun-bb.lock ~/bin/memcap 5 clojure -J-Xmx1500m -M:dev:test \
  $R/tests-con-parche.clj hoy,a,b,b2 kimun.cli.repl-plugins-test kimun.typed-document.core-test \
  kimun.command.commands.evaluate-test kimun.scxml.machine-test kimun.sldb-packages-test         # §7, JVM
adapters/semantic/.venv/bin/python -I $R/grafos-con-nombre.py                                    # §6
```

| Archivo | Qué es |
|---|---|
| `reproducir.sh`, `salida/reproducir-r{1,2,3}.txt` | el hallazgo con los comandos de kimun |
| `medir.clj`, `medir.sh`, `salida/medir-r{1,2,3}.txt`, `salida/medir-kimun.txt` | las opciones sobre el ejemplo y sobre este repo |
| `c-modo-unico.ttl` | la regla de QA reescrita para (c) |
| `consistencia.clj`, `salida/medir-r3-consistencia.txt` | una regla que compara ambientes (§9, 6), sobre una copia del ejemplo |
| `salida/check-r3-sin-contexto.txt` | `kimun check api-de-pagos` sin `--context`, en `r3` |
| `tests-con-parche.clj`, `tests-ns.txt`, `salida/tests.txt` | los tests con la validación por contexto |
| `grafos-con-nombre.py` | pySHACL frente a un `Dataset` con grafos con nombre |
| `salida/doctor-kimun.txt` | las violaciones de `doctor` en este repo hoy |
