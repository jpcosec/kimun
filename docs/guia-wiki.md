---
estado: vigente
posee: cómo declarar en kimun lo que dice una wiki en Markdown
fuentes: [kimun/packages/wiki/core/src/wiki/core.clj, bases/cli/test/kimun/cli/guia_wiki_test.cljc]
al: 2026-12-30
---

# Declarar una wiki

Para quien tiene una wiki en Markdown y quiere preguntarle a kimun qué dice, dónde lo dice y en qué
se contradice. El ejemplo es inventado y está entero: un test arma el proyecto con estos bloques y lo corre.

## La idea

- **La página no se toca.** Lo que dice lo responde ella; kimun la mira por anclas.
- **Tú declaras en `kimun/*.clj` qué afirma cada sección**: de qué (sujeto), qué (relación) y cuál (objeto).
  Un ancla que solo dice «esta sección nombra tal concepto» no permite encontrar contradicciones:
  kimun no lee la prosa ni adivina qué afirma.
- **kimun no elige quién tiene razón.** Dos secciones que chocan quedan las dos, cada una con su lugar;
  decidir es de quien puede decidir.

## Montar `wiki/core`

El paquete trae las clases (`Context`, `Concept`, `Claim`, `Evidence`, `Decision`, `Rule`, `Question`,
`Guide`), las reglas que revisa `kimun check` y las vistas `wiki-*`. No viene montado. Se declara en
`kimun.lock.edn`, en la raíz del proyecto, con la ruta a un checkout de kimun (absoluta o desde la raíz):

```clojure
[{:id wiki/core :path "../kimun/kimun/packages/wiki/core"}]
```

Con `:sha256` (el que dice el `pkg.edn` del paquete) kimun avisa si el paquete cambió.

## El ejemplo

`wiki/riego.md`:

```markdown
# Riego

Cómo se riega el huerto.

## Encendido

La bomba enciende sola a las seis.

## Con lluvia

Si llueve, se enciende a mano.
```

`wiki/tablero.md`:

```markdown
# Tablero

La bomba no enciende sola.

## Prototipo

En la maqueta la enciende un reloj.
```

`kimun/wiki.clj`:

```clojure
(ns huerto "Lo que dice la wiki del huerto."
  (:require [wiki.core :as wiki] [vocab.rdf :as rdf] [vocab.skos :as skos]
            [vocab.owl :as owl] [vocab.dcterms :as dcterms]))

;; 1. De qué habla la wiki, y sus conceptos: cada uno con una definición y un solo hogar
(rdf/type huerto wiki/Context)

(rdf/type bomba wiki/Concept)
(skos/prefLabel bomba "bomba")
(skos/inScheme bomba huerto)
(skos/definition bomba "La que lleva el agua del pozo al huerto.")
(wiki/definedIn bomba (at "wiki/riego.md" ["Riego"] {:type :paragraph :n 1}))

;; 2. Las relaciones con que se afirma. FunctionalProperty: admite un solo valor a la vez
(relation enciende "A se enciende del modo B.")
(rdf/type enciende owl/FunctionalProperty)

;; 3. Qué afirma cada sección: de qué, qué y cuál, en qué ámbito y dónde se dice
(rdf/type riego.encendido wiki/Claim)
(rdf/subject riego.encendido bomba)
(rdf/predicate riego.encendido enciende)
(rdf/object riego.encendido sola)
(wiki/context riego.encendido huerto)
(wiki/scope riego.encendido wiki/actual)
(wiki/statedIn riego.encendido (at "wiki/riego.md" ["Riego" "Encendido"]))

;; una afirmación limitada solo vale para lo que dice
(rdf/type riego.con-lluvia wiki/Claim)
(rdf/subject riego.con-lluvia bomba)
(rdf/predicate riego.con-lluvia enciende)
(rdf/object riego.con-lluvia a-mano)
(wiki/context riego.con-lluvia huerto)
(wiki/scope riego.con-lluvia wiki/actual)
(wiki/limitedTo riego.con-lluvia "si llueve")
(wiki/statedIn riego.con-lluvia (at "wiki/riego.md" ["Riego" "Con lluvia"]))

;; una negación niega la afirmación (wiki/denied true)
(rdf/type tablero.encendido wiki/Claim)
(rdf/subject tablero.encendido bomba)
(rdf/predicate tablero.encendido enciende)
(rdf/object tablero.encendido sola)
(wiki/context tablero.encendido huerto)
(wiki/scope tablero.encendido wiki/actual)
(wiki/denied tablero.encendido true)
(wiki/statedIn tablero.encendido (at "wiki/tablero.md" ["Tablero"] {:type :paragraph :n 1}))

(rdf/type tablero.maqueta wiki/Claim)
(rdf/subject tablero.maqueta bomba)
(rdf/predicate tablero.maqueta enciende)
(rdf/object tablero.maqueta con-reloj)
(wiki/context tablero.maqueta huerto)
(wiki/scope tablero.maqueta wiki/prototype)
(wiki/statedIn tablero.maqueta (at "wiki/tablero.md" ["Tablero" "Prototipo"]))

;; 4. Lo que falta decidir, y quién decide
(rdf/type apagar-con-lluvia wiki/Question)
(dcterms/title apagar-con-lluvia "¿Quién la apaga si llueve?")
(wiki/status apagar-con-lluvia wiki/open)
(wiki/context apagar-con-lluvia huerto)
(wiki/decider apagar-con-lluvia nora)
```

## Preguntar

| Para saber | Comando |
|---|---|
| si las anclas siguen y las reglas se cumplen | `kimun check --format text` |
| qué se contradice, y dónde está dicho cada lado | `kimun eval '(:rows (view-data "wiki-clashes"))'` |
| qué se lee como contradicción por el ámbito, y de qué mundo habla cada lado | `kimun eval '(:rows (view-data "wiki-scope-mixes"))'` |
| qué le falta a cada cosa declarada | `kimun eval '(:rows (view-data "wiki-missing"))'` |
| qué afirmaciones no tienen evidencia | `kimun eval '(:rows (view-data "wiki-unsupported"))'` |
| qué afirmaciones tienen evidencia a favor y en contra | `kimun eval '(:rows (view-data "wiki-conflicts"))'` |
| qué se dice de algo | `kimun declare about bomba --format text` |
| qué respalda un archivo | `kimun declare about --path wiki/tablero.md --format text` |

En el ejemplo, `wiki-clashes` da una fila: `riego.encendido` contra `tablero.encendido` (la afirma sola,
la otra la niega). `wiki-clashes` es una contradicción; `wiki-scope-mixes` no lo es: son frases que se leen
como si se contradijeran si la página no dice su ámbito. `wiki-scope-mixes` da otra fila: `riego.encendido`
(ámbito `actual`) contra `tablero.maqueta` (ámbito `prototype`). La de «Con lluvia» no aparece en ninguna,
porque solo vale si llueve.

## Cómo decidir lo que no es obvio

- **Relación de un solo valor o de varios.** Con objetos distintos solo chocan las que declaras
  `owl/FunctionalProperty`; con el mismo objeto choca una afirmada contra su negada. «Usa» o «depende de»
  admiten varios valores: no se marcan. Que dos valores sean incompatibles lo dices tú.
- **Ámbito.** Se recomienda decir de qué mundo habla cada afirmación con `wiki/scope`: `wiki/actual`,
  `wiki/prototype`, `wiki/target` o `wiki/proposed` (el esquema es abierto: tu proyecto agrega los suyos).
  Es opcional: sin ámbito, una afirmación solo choca con las que tampoco lo tienen, y en
  `wiki-scope-mixes` el ámbito que falta se lee como «unstated».
- **Negación y límite.** `wiki/denied` niega la afirmación (solo cuenta con valor `true`) y
  `wiki/limitedTo` dice a qué se limita («si llueve»): una limitada no choca con una general. Una
  prohibición («no debe») no es una `Claim`: es una `wiki.core/Rule`.
- **Corregir una afirmación.** Si cambias una parte de una `Claim` (por ejemplo su `rdf/object`) con
  `:replaces`, la corregida es la que cuenta: `wiki-clashes` y `wiki-scope-mixes` ya no la muestran
  como choque y su respuesta dice bajo `:not-in-force` cuántas quedaron fuera y por qué.
- **Homónimos.** Un nombre es una cosa. Si la palabra tiene dos sentidos son dos nombres,
  `agente.rol` y `base.rol`, aunque la etiqueta (`skos/prefLabel`) sea la misma.
- **Estado.** El de una página va en `wiki/status` (`proposed`, `current`, `replaced`). Lo que está sin
  decidir es una `Question` con su `decider`; lo decidido, una `Decision` con quién, cuándo y de dónde.
- **Cuánto anclar.** Un título ancla su sección con todas las de abajo. Para la introducción sola,
  `(at "a.md" ["Título"] {:type :paragraph :n 1})`.
- **Por dónde empezar.** Por las contradicciones que ya conoces: declara solo esas afirmaciones y mira si
  salen. Declarar la wiki entera antes de tener una pregunta es trabajo que nadie consulta.

## Si las páginas siguen una plantilla

`wiki/docs` lee estado, fecha y quién decidió desde el frontmatter, sin repetirlos en `kimun/`:
`docs/v2/06-superficies-y-cli.md`, «Páginas de wiki en Markdown».
