# Evaluador anclado: rediseño sobre lo que existe hoy

**Aprobado por el dueño el 2026-12-16** («Dale nomas, corregimos despues. Lo unico es que necesito que no tengamos cosas implementadas 2 veces»); las preguntas de §5 las decidió el coordinador (ver §5). Referencia para el desazucarado, del dueño: Rabbit, un lenguaje natural controlado para autorar ontologías OWL (Hart et al., 2008, doi:10.1007/978-3-540-68234-9_27): separa gramática lingüística, vocabulario ontológico y semántica formal.

Borrador de Claude, 2026-12-16, para la tarea `task-redisenar-el-evaluador-anclado-sobre-lo-que-existe-hoy`. El dueño pidió «Diseñarlo de nuevo sobre lo que existe hoy» (Plannotator, 2026-12-16). Es un borrador: nada se implementa hasta que el dueño lo apruebe.

El diseño anterior está en `docs/archive/v2/09-evaluador-anclado.md` (2026-10-08, nunca implementado). Se escribió para un kimun con store, `TransactionPlan`, outbox y `session.edn`, que ya no existe. Este documento conserva la idea y reemplaza cada pieza por la que hoy hace ese trabajo.

## 1. La idea que se conserva

Un evaluador de expresiones cortas, como `kimun next task`, `kimun check atom "x"` o `kimun rel Task Atom`, que:

1. **desazucara** los tokens a una s-expresión (`next task` → `(next Task)`);
2. **resuelve** cada símbolo contra el grafo, nunca contra texto suelto;
3. **evalúa** la expresión sobre la sesión de proposiciones, de solo lectura salvo las operaciones de escritura declaradas;
4. **escribe** solo por el camino que ya registra procedencia.

Lo que cambia es que ninguna de esas cuatro cosas necesita maquinaria nueva: cada paso ya tiene dueño en el código actual.

## 2. Mapa: pieza del diseño viejo → pieza de hoy

| Diseño 2026-10-08 | Hoy | Dónde |
|---|---|---|
| Lector de s-expresiones propio | EDN + `sci` de la sesión (`kimun eval`) | `components/session`, `bases/cli` |
| 13 anchors YAML como gramática | términos del grafo y relaciones declaradas en `kimun/*.clj` (más los vocabularios) | `graph`, `declare` |
| Resolución en cascada | `about` / `terms` (exacto), etiquetas declaradas (`rdfs:label`, `skos:altLabel`) y `search-terms` (BM25) solo como sugerencia | `graph.interface.db`, `ops.interface.sdk.corpus` |
| `session.edn` con TTL | sesión residente (`kimun resident`) o sesión en memoria por llamada | `cli/resident`, `ops/plugins` |
| `rel related common also filter-by` | `graph edges-from/to`, `graph neighbors`, `graph similar`, consulta Datalog (`q`) | `cli/commands/graph`, `query` |
| `next` (siguiente estado de un documento) | máquinas SCXML: `scxml-current-state` / `scxml-transition` | `scxml` |
| `check` (validar) | SHACL (`validate-shapes`) y el valor operacional (`operational-value`: `:true` / `:false` / `:unknown`) | `rdf`, `ops/sdk/types` |
| Escritura por `TransactionPlan` + outbox | registro de actividades K1 (`record-write!`, revertible) y `declare add/remove`; aserciones persistentes K5 (`assert!`/`retract!`) | `ops/activity`, `declare`, `session` |
| Procedencia como nodo `edn/expr` | PROV-O por `:how` (la actividad de declaración `file:line`), más el registro de actividades | `rdf/turtle`, `ops/activity` |
| `derive define/status/run` | recetas `generated` (también por miembros de una clase leída) y `declare generate --check` para lo desactualizado | `declare`, `ops/declare` |
| Motor `shell:CMD` para valores empíricos | comandos de paquetes de Anillo 4 y extensiones de proceso de MCP | `pkg`, `bases/mcp` |

## 3. Contrato propuesto

### 3.1 Resolución de un símbolo

En orden, y sin elegir nunca entre candidatos:

1. un literal EDN (string, número, keyword) es su valor;
2. un término o una relación con ese nombre exacto (calificado o con un único contexto que lo define): `:resolved`;
3. una etiqueta declarada (`rdfs:label`, `skos:altLabel`, `dcterms:title`) que nombra exactamente un término: `:resolved`, con `:via :label`;
4. varios candidatos: `:ambiguous {:candidates [...]}`, exit 2;
5. ninguno: `:missing {:symbol s :suggestions [...]}`, exit 1. `:suggestions` son los primeros hits de `search-terms`; son solo sugerencias y la resolución no los usa.

El paso 4 del diseño viejo (prefijo único) se reemplaza por las sugerencias de BM25: un prefijo que adivina en silencio es el tipo de cosa que P4 («nunca se resuelve en silencio») prohíbe.

### 3.2 Verbos

| Verbo | Expresión | Qué hace | Escribe |
|---|---|---|---|
| `rel A B` | `(rel A B)` | relaciones entre A y B (las dos direcciones) | no |
| `related A` | `(related A)` | vecinos de A en el grafo | no |
| `common A B` | `(common A B)` | lo que A y B comparten (`graph similar`) | no |
| `check A` | `(check A)` | formas SHACL que cubren a A y el valor operacional de cada hecho sobre A | no |
| `next A` | `(next A)` | estado actual de A en su máquina SCXML y transiciones posibles | no |
| `next A --advance` | `(advance A)` | toma la transición, por el registro de actividades (revertible) | sí |

Todo lo demás es `kimun eval '(…)'`, que ya existe: el evaluador no agrega un segundo lenguaje, solo azúcar para los verbos frecuentes.

### 3.3 Escritura

Solo `next --advance` escribe. Lo hace como `assert!` o una transición SCXML a través de `record-write!`, con `:actor` y `:reason`, y aparece en `kimun history`, revertible con `history revert`. No hay outbox ni `session.edn`.

## 4. Qué pasa con los subcomandos de hoy

Hoy `next`, `check`, `rel`, `anchors`, `anchor add` y `derive` devuelven `eval/not-available` (exit 6).

| Subcomando | Propuesta |
|---|---|
| `next`, `check`, `rel` | **quedan**: se implementan como en §3.2 |
| `related`, `common` | **se agregan**: son `graph neighbors` / `graph similar` con resolución de §3.1 |
| `anchors` | **se retira**: ya es `declare anchors`. El error dirá eso |
| `anchor add` | **se retira**: ya es `declare add --to FILE '(R A (at …))'` |
| `derive` | **se retira**: lo cubren `generated` + `declare generate --check`. El error lo dirá |

Mientras no se implemente, los retirados pasan a responder `cli/usage` nombrando su reemplazo, en vez del `eval/not-available` genérico.

## 5. Preguntas (decididas por el coordinador, 2026-12-16; el dueño delegó)

Decisiones: (1) cuentan las etiquetas que ya leen los títulos de búsqueda (`dcterms:title`, `rdfs:label`, `skos:altLabel`…), reutilizadas; (2) `check` da el valor operacional SHACL de cada hecho sobre A y el estado de las anclas de A (`declare anchors`, segundo corte hecho); (3) `next` sin máquina falla con `:missing` (exit 1); (4) `anchors` / `anchor add` / `derive` se retiran con `cli/usage` y su reemplazo.

Preguntas originales:

1. **Etiquetas en la resolución (§3.1, paso 3):** ¿cuentan `rdfs:label`, `skos:altLabel` y `dcterms:title`, o solo `skos:altLabel` como alias explícito?
2. **`check`:** ¿basta con SHACL más el valor operacional, o `check` también debe verificar las anclas del término (`declare anchors` sobre A)?
3. **`next` sin máquina:** si A no tiene máquina SCXML, ¿`next` falla (`:missing`) o propone el siguiente miembro de su clase (el «siguiente tarea» del desk)?
4. **Retirar `anchors` / `anchor add` / `derive`:** ¿de acuerdo con que pasen a `cli/usage` con su reemplazo?

## 6. Corte de implementación, si se aprueba

1. `kimun.eval.resolve`: la cascada de §3.1 sobre el db de la sesión, con tests de cada rama (exit 0/1/2).
2. Desazucarado de tokens → expresión, en la base `cli`.
3. Verbos de lectura (`rel`, `related`, `common`, `check`, `next`) sobre funciones que ya existen.
4. `next --advance` por `record-write!`, con test de revert.
5. Los retirados con su mensaje de reemplazo.

Cada paso es verificable por separado con tests en `bases/cli/test` y `components/session/test`.
