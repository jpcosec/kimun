# task-compilador-clojure-a-turtle-y-adaptador-semantico-python-de-larga-vida

El ejecutor fue un subagente que trabajó en el worktree `kimun-sem`, rama `feat/sem`, con el commit
`02133c0a`. El coordinador escribió este REPORT a partir del reporte final del ejecutor.

La tarea viene de los principios del dueño (2026-12-01):
- **Compiladores deterministas:** de Clojure a Turtle.
- **No reimplementar:** el trabajo semántico pesado lo hacen rdflib, owlrl, pySHACL y Oxigraph,
  por medio de un adaptador.

## Compilador

**`kimun.lib.rdf.iri`.**
- Un término cuyo contexto declara `:iri` usa ese IRI más el nombre local. Si no, se nombra
  `urn:kimun:term|ref|prop|agent|context:<codificado>`.
- `iri->ref` hace el camino de vuelta.
- Los literales se mapean así:
  - string, entero, double y booleano;
  - keyword a `kimun:keyword`;
  - `#xsd`, `#lang`, y `#inst` como `xsd:dateTime`.

**`kimun.lib.rdf.turtle`.**
- Expone `compile-db` (Turtle o TriG) y `compile-nquads` como referencia.
- La tabla pública `rules` tiene 13 reglas:
  - proposición, `type-of`, relación y `def-type` como `rdfs:Class`;
  - la procedencia, reificada en el contexto `kimun.provenance`: `:how`, `:by` y `prov:wasRevisionOf`;
  - una proposición usada como término;
  - los literales.
- Lo que no tiene regla va a `:lost` como `{:what :id :reason}`.

**Es determinista.** Todo sale ordenado. La prueba golden pasa aunque las proposiciones lleguen al
revés, y dos exportaciones del repo dan la misma sha256.

## Adaptador

- Vive en `adapters/semantic/kimun_semantic` y corre como `python -m kimun_semantic`.
- Habla JSON por stdin y stdout: sin red y sin nada escuchando.
- Tiene cuatro operaciones: `health`, `parse`, `serialize` e `isomorphic`.
- Kimun lo ve a través del puerto `kimun.lib.rdf.engine/SemanticEngine`.
  - La implementación es `kimun.lib.rdf.process`: un proceso compartido con tiempo máximo.
- Versiones fijadas en `requirements.lock` (uv):
  - rdflib 7.6.0;
  - owlrl 7.6.2;
  - pyshacl 0.40.2;
  - pyoxigraph 0.5.13.
- `bb semantic-env` crea el venv, que no se versiona.

## Ida y vuelta sobre este repo

`(export-rdf-check {:format :trig})` da `:isomorphic true` sobre 8059 tripletas.

`:lost` trae 39 entradas, todas explicadas:
- 21 plugins y 16 comandos base, que todavía no tienen regla RDF;
- las 2 formas de `def-type`, que pertenecen a la tarea de SHACL.

## Desviaciones

El coordinador las acepta.

1. Ni el kernel ni la sesión guardaban el IRI de un contexto. Se agregó la op `:def-context` a
   `kernel.graph.db`, y la sesión ahora lee `(ns x {:iri …})`. Los ids no cambian.
2. `:reason` y `:replaces` viajan como notas de `:assert`, fuera del id.
3. Se proyecta más de lo que pedía la tarea (contexto, `at`, `why`, `reason`, `fingerprint`), así
   que `:lost` queda más chico.
4. `canon` no acepta números de coma flotante, así que un double solo entra escrito con
   `#xsd/double`.

## Validación

| Comprobación | Resultado |
|---|---|
| `bb test` | 1291 tests, 0 fallas (21 nuevos) |
| pytest del adaptador | 8 |
| `bb oracle` | 0 diferencias |
| `include check` | ok |
| `declare anchors` | 0 rotas |
| bridge | 20 |
| vitest | 168 |
| build | ok |
| e2e | 13 |

La corrida del ejecutor está en este directorio, en `full-suite.txt`, junto con `export.trig` y
`export-determinism.txt`. La del coordinador está en `coordinator-suite.txt`.
