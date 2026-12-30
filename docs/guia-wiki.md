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

## Abierto

¿Quién la apaga si llueve?
```

`wiki/tablero.md`:

```markdown
# Tablero

La bomba se enciende a mano desde el tablero.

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

;; 3. De qué habla cada afirmación: lo que hay, una maqueta o lo que se quiere
(relation ambito "La afirmación A describe B: real, prototipo u objetivo.")

;; 4. Qué afirma cada sección
(rdf/type riego.encendido wiki/Claim)
(rdf/subject riego.encendido bomba)
(rdf/predicate riego.encendido enciende)
(rdf/object riego.encendido sola)
(wiki/context riego.encendido huerto)
(ambito riego.encendido real)
(wiki/statedIn riego.encendido (at "wiki/riego.md" ["Riego" "Encendido"]))

(rdf/type tablero.encendido wiki/Claim)
(rdf/subject tablero.encendido bomba)
(rdf/predicate tablero.encendido enciende)
(rdf/object tablero.encendido a-mano)
(wiki/context tablero.encendido huerto)
(ambito tablero.encendido real)
(wiki/statedIn tablero.encendido (at "wiki/tablero.md" ["Tablero"] {:type :paragraph :n 1}))

(rdf/type tablero.maqueta wiki/Claim)
(rdf/subject tablero.maqueta bomba)
(rdf/predicate tablero.maqueta enciende)
(rdf/object tablero.maqueta con-reloj)
(wiki/context tablero.maqueta huerto)
(ambito tablero.maqueta prototipo)
(wiki/statedIn tablero.maqueta (at "wiki/tablero.md" ["Tablero" "Prototipo"]))

;; 5. Lo que falta decidir, y quién decide
(rdf/type apagar-con-lluvia wiki/Question)
(dcterms/title apagar-con-lluvia "¿Quién la apaga si llueve?")
(wiki/status apagar-con-lluvia wiki/open)
(wiki/context apagar-con-lluvia huerto)
(wiki/decider apagar-con-lluvia nora)

;; 6. La pregunta: dos afirmaciones del mismo ámbito que dan a lo mismo valores distintos
(def-view choques "Filas [afirmación dónde afirmación dónde] que se contradicen."
  {:query '[:find ?x ?donde-x ?y ?donde-y
            :where [?f :prop/r "vocab.rdf/type"] [?f :prop/b-id "term:vocab.owl/FunctionalProperty"] [?f :prop/a-id ?rel]
                   [?px :prop/r "vocab.rdf/predicate"] [?px :prop/b-id ?rel] [?px :prop/a-id ?x]
                   [?py :prop/r "vocab.rdf/predicate"] [?py :prop/b-id ?rel] [?py :prop/a-id ?y]
                   [(< ?x ?y)]
                   [?sx :prop/r "vocab.rdf/subject"] [?sx :prop/a-id ?x] [?sx :prop/b-id ?s]
                   [?sy :prop/r "vocab.rdf/subject"] [?sy :prop/a-id ?y] [?sy :prop/b-id ?s]
                   [?ax :prop/r "huerto/ambito"] [?ax :prop/a-id ?x] [?ax :prop/b-id ?a]
                   [?ay :prop/r "huerto/ambito"] [?ay :prop/a-id ?y] [?ay :prop/b-id ?a]
                   [?ox :prop/r "vocab.rdf/object"] [?ox :prop/a-id ?x] [?ox :prop/b-id ?vx]
                   [?oy :prop/r "vocab.rdf/object"] [?oy :prop/a-id ?y] [?oy :prop/b-id ?vy]
                   [(not= ?vx ?vy)]
                   [?dx :prop/r "wiki.core/statedIn"] [?dx :prop/a-id ?x] [?dx :prop/b-id ?donde-x]
                   [?dy :prop/r "wiki.core/statedIn"] [?dy :prop/a-id ?y] [?dy :prop/b-id ?donde-y]]})
```

## Preguntar

| Para saber | Comando |
|---|---|
| si las anclas siguen y las reglas se cumplen | `kimun check --format text` |
| qué se contradice, y dónde está dicho cada lado | `kimun eval '(:rows (view-data "choques"))'` |
| qué le falta a cada cosa declarada | `kimun eval '(:rows (view-data "wiki-missing"))'` |
| qué afirmaciones no tienen evidencia | `kimun eval '(:rows (view-data "wiki-unsupported"))'` |
| qué afirmaciones tienen evidencia a favor y en contra | `kimun eval '(:rows (view-data "wiki-conflicts"))'` |
| qué se dice de algo | `kimun declare about bomba --format text` |
| qué respalda un archivo | `kimun declare about --path wiki/tablero.md --format text` |

En el ejemplo, `choques` da una fila: `riego.encendido` contra `tablero.encendido`. La de la maqueta no
aparece, porque habla de otro ámbito.

## Cómo decidir lo que no es obvio

- **Relación de un solo valor o de varios.** Solo chocan las que declaras `owl/FunctionalProperty`. «Usa»
  o «depende de» admiten varios valores: no se marcan. Que dos valores sean incompatibles lo dices tú.
- **Ámbito.** Di si la frase habla de lo que hay, de un prototipo o de lo que se quiere. Sin eso, dos frases
  ciertas sobre cosas distintas aparecen como choque.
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
