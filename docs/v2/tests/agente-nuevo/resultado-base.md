---
estado: vigente
posee: qué contesta kimun hoy a cada pregunta de la prueba del agente nuevo (línea base, antes de los cortes Z1 a Z4)
fuentes: [docs/v2/tests/agente-nuevo/preguntas.md, docs/v2/tests/agente-nuevo/armar.sh]
al: 2026-12-28
---

# Resultado base: qué contesta kimun hoy

Corrido a mano el 2026-12-28 con el kimun de este checkout (`bin/kimun`, base `6bc7b5fe`) sobre el
proyecto que arma `armar.sh`, en `r3` salvo donde se dice otra revisión. Las salidas van
recortadas con `…`; `DIR` es el directorio que imprime el script. No es la prueba del agente: es
lo que alguien que ya conoce kimun logra sacarle. Un «sí» de aquí no dice que un agente nuevo
encuentre el comando (ver «Lo que el agente tiene para descubrirlo»).

## Cómo se invoca kimun sobre el ejemplo

Comprobado en esta máquina (compartida: candado, tope de memoria y una JVM a la vez):

```bash
KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter \
KIMUN_SEMANTIC_PYTHON=/home/jp/proyectos/kimun/adapters/semantic/.venv/bin/python \
KIMUN_PREFIJO="timeout 900 flock /tmp/kimun-bb.lock $HOME/bin/memcap 3" \
KIMUN_UNA_JVM=1 \
  docs/v2/tests/agente-nuevo/armar.sh        # imprime proyecto:, kimun: y encargo:

DIR/kimun declare about --path README.md --format text     # desde cualquier directorio
```

`DIR/kimun` es un script corto que el armado escribe: entra a `DIR/proyecto`, fija
`XDG_CACHE_HOME=DIR/cache` (la base y la caché de lectura de kimun quedan ahí y no en `~/.cache`),
`LC_ALL=C.UTF-8`, las dos variables de arriba, y llama a `bin/kimun` con el prefijo. Con
`KIMUN_UNA_JVM=1` cada llamada detiene al terminar el servicio residente que kimun deja
corriendo, dentro del mismo candado; cada llamada tarda entonces unos 15 s (medido: 16 s una validación).

- **`KIMUN_POD`** hace falta en un worktree (el pod solo se compila en el checkout principal).
- **`KIMUN_SEMANTIC_PYTHON`** hace falta para todo lo que valida reglas, exporta o consulta en
  otro lenguaje (preguntas 6, 7, 8, 13, 14 y 15).
- **Hay que estar dentro del proyecto.** `kimun --store DIR/proyecto …` desde otro directorio
  sirve para `eval`, pero `declare about --path README.md` contesta `root: /tmp`, `results: []` y
  código 0: vacío y sin error. Por eso el lanzador hace `cd`.
- **Publicar.** Hoy no hay un comando «publicar». Cualquier comando que abre el proyecto deja en
  la base (`DIR/cache/kimun/database/`) lo que las fuentes dicen en ese momento; el script llama
  `eval '(summary)'` después de cada revisión. Las tres publicaciones quedan en la historia de esa
  base, pero ningún comando la lee (preguntas 3 a 6).

## Resumen

| # | Corte | Pregunta | Hoy |
|---|---|---|---|
| 1 | Z1 | Qué dice el README y dónde | **sí** |
| 2 | Z1 | Qué fuentes dicen el modo en QA | **sí** |
| 3 | Z1 | Cómo estaba en la segunda publicación | **no** |
| 4 | Z1 | Qué cambió entre la primera y la segunda | **no** |
| 5 | Z1 | Qué cambió entre la segunda y la tercera | **a medias** |
| 6 | Z1 | En qué publicación no se cumplía la regla | **no** (y lo que dice de hoy está mal) |
| 7 | Z2 | Comprobar OAuth en QA sin escribir | **a medias** |
| 8 | Z2 | Comprobar SAML en Producción sin escribir | **no** (contesta lo contrario) |
| 9 | Z2 | El proyecto quedó igual | **sí** |
| 10 | Z3 | Por qué sostiene SAML en QA, hasta la fuente | **a medias** (sin revisión) |
| 11 | Z3 | Si el README dejara de decirlo | **a medias** |
| 12 | Z3 | OAuth en QA: desde cuándo no, en qué se apoyaba | **a medias** (solo el «hoy no») |
| 13 | Z3 | Qué comprobación dice que QA cumple su regla | **no** (el resultado de hoy está mal) |
| 14 | Z4 | Exportar QA a un formato estándar | **sí** |
| 15 | Z4 | Consulta estándar por ambiente | **sí** |
| 16 | Z4 | Correr la batería de lenguajes | **no** |

## El hallazgo que cruza varias preguntas: la regla de QA no se evalúa dentro de QA

kimun puede escribir la regla de modo único (`(sh/NodeShape qa/ModoUnico …)` en `kimun/qa.clj`) y
la evalúa. Pero el contexto solo elige **qué reglas** se aplican; los **hechos** que se validan
son los de todos los contextos juntos (`components/shacl/src/kimun/shacl/core.cljc`,
`sdk.cljc`). Con el proyecto de ejemplo:

| Revisión | Modos en QA | En Producción | Debería | `DIR/kimun eval '(validate-shapes)'` |
|---|---|---|---|---|
| `r1` | OAuth | OAuth | cumple | `:conforms true` |
| `r2` | OAuth, SAML | OAuth | no cumple | `:conforms false` (correcto) |
| `r3` | SAML | OAuth | cumple | `:conforms false` (**falso**: cuenta el OAuth de Producción) |

```
$ DIR/kimun eval '(validate-shapes)' --format text        # en r3
value: {:engine "pyshacl 0.40.2", :conforms false, :results [{:type "sh:ValidationResult", :focus "api-de-pagos", :path "despliegue/modo-de-autenticacion", :value nil, :severity "sh:Violation", :source-shape "qa/ModoUnico", :constraint "sh:MaxCountConstraintComponent", :message "More than 1 values on <urn:kimun:term:api-de-pagos>-><urn:kimun:term:despliegue%2Fmodo-de-autenticacion>"}]}
```

`check` sin nombre (código 3, `shapes/Violation`), `check api-de-pagos --context qa` (`:value :false`) y
`(operational-value "prop:9010…" {:context "qa"})` (`:value :false`) dicen lo mismo en `r3`. En
`r1` pasa solo porque los dos ambientes dicen el mismo modo. Falta: validar una regla contra los
hechos de su contexto (cruza con el nodo D4 del plan; en RDF, el grafo nombrado del contexto como
grafo de datos). No lo rodeé cambiando el ejemplo: es el caso base de la propuesta.

## Z1 · Lectura y tiempo

### 1. Qué dice hoy el README y dónde · sí

```
$ DIR/kimun declare about --path README.md --format text
results: [{:via :anchor, :proposition {:r "despliegue/dice", … :b {:proposition "b915945a…"}, :context "produccion", :by "reading kimun/produccion.clj:9", :how :observed, :a {:anchor {:path "README.md", :locator [["API de pagos" "Producción"] {:type :paragraph, :n 1}]}}}, …}
          {:via :anchor, :proposition {:r "despliegue/dice", … :b {:proposition "9010cb56…"}, :context "qa", :by "reading kimun/qa.clj:10", :how :observed, :a {:anchor {:path "README.md", :locator [["API de pagos" "QA"] {:type :paragraph, :n 1}]}}}, …}
          {:via :source, :proposition {:r "despliegue/modo-de-autenticacion", … :id "b915945a…", :b {:term "OAuth"}, :context "produccion", :a {:term "api-de-pagos"}}}
          {:via :source, :proposition {:r "despliegue/modo-de-autenticacion", … :id "9010cb56…", :b {:term "SAML"}, :context "qa", :a {:term "api-de-pagos"}}}]
summary: {:results 4}
```

Da las dos afirmaciones, su ambiente y el fragmento (sección y párrafo). El hecho y su fragmento
vienen en filas distintas y se unen por el id de la proposición.

### 2. Qué fuentes dicen el modo en QA · sí

```
$ DIR/kimun eval '(q {:r "despliegue/modo-de-autenticacion" :context "qa"})' --format text
value: [{:r "despliegue/modo-de-autenticacion", :also-at [{:file "kimun/qa.clj", :line 18, :how :observed, :by "reading kimun/qa.clj:10"}], :sources [{:path "config/qa.yaml"} {:path "README.md"}], :source {:path "config/qa.yaml"}, :id "9010cb56fe268a890b42d197819dc65e7718f64b486f4035250bd398d18f23ce", :at {:file "kimun/qa.clj", :line 25}, :b {:term "SAML"}, :context "qa", :by "reading kimun/qa.clj:20", :how :observed, :a {:term "api-de-pagos"}}]
```

`:sources` trae las dos. `declare about api-de-pagos` lo da sin escribir una consulta.

### 3. Cómo estaba en la segunda publicación · no

No hay forma de preguntar por un estado anterior. Lo que probé:

```
$ DIR/kimun eval '(d-q (quote [:find ?id ?t :where [?p :prop/id ?id ?t]]))' --format text
✗ datalog/invalid-clause: invalid :where clause: [?p :prop/id ?id ?t]

$ DIR/kimun declare about --proposition b2db2b871cdeef8d2b6cf18e9967fc2d8b9611592bf6c0e1ac6c260792ce9add --format text
proposition-record: nil
results: []
```

(`b2db2b87…` es «OAuth en QA», que existía en `r1` y `r2`.) Ningún comando ni forma de `eval`
acepta una publicación, un commit o una fecha. La única vía es `git checkout r2` y volver a
preguntar, que modifica el proyecto y no es kimun recordando. Falta: B3 del plan.

### 4. Qué cambió entre la primera y la segunda · no

`stores changed --since COMMIT` compara un commit con el estado de ahora, no dos publicaciones.
Estando en `r3`, `--since r1` mezcla los dos cambios:

```
$ DIR/kimun stores changed --since r1 --format text
files: [{:path "README.md", :anchors [{… :ref "at:README.md#[[\"API de pagos\" \"Producción\"] {:type :paragraph, :n 1}]", … :status :anchored, …}
                                      {… :ref "at:README.md#[[\"API de pagos\" \"QA\"] {:type :paragraph, :n 1}]", … :status :ambiguous, …}]}
        {:path "config/qa.yaml", :anchors [{… :ref "at:config/qa.yaml", … :other {:proposition "9010cb56…"}, :status :mutated, …}]}]
head: 450986cca69795e3a1d2efea24f24b431ca1da5a
since: e399e110db15dd0d3712de188c4e81d611edf7fd
```

Estando en `r2` (antes de aplicar `r3`), `stores changed --since r1` sí aísla el cambio: dice que
`config/qa.yaml` cambió y que su fragmento está `:mutated`. Tampoco ahí dice qué afirmación
apareció ni cuál perdió una fuente. Falta: B2.

### 5. Qué cambió entre la segunda y la tercera · a medias

Sale solo porque la tercera es la de ahora:

```
$ DIR/kimun stores changed --since r2 --format text
files: [{:path "README.md", :anchors [{… "Producción" … :status :anchored, …}
          {:role :a, :r "despliegue/dice", :proposition "980be18c…", … :ref "at:README.md#[[\"API de pagos\" \"QA\"] {:type :paragraph, :n 1}]", :candidates [{… :reason :locator, :lines [6 7]} {… :reason :hash, :lines [10 11]}], :other {:proposition "9010cb56…"}, … :status :ambiguous, …}]}]
head: 450986cca69795e3a1d2efea24f24b431ca1da5a
since: 1223a8489812fcc9e2a8ec51809832b366b48add
```

Da la causa (el archivo y los dos commits) y que el fragmento de QA cambió. No da las
afirmaciones: que «OAuth en QA» desapareció y que «SAML en QA» ganó una fuente no sale de ningún
lado. El fragmento sale `:ambiguous` y no `:mutated` porque su texto anterior es idéntico al
párrafo de Producción. Falta: B2.

### 6. En qué publicación no se cumplía la regla · no

Solo se puede validar el estado de ahora, y en `r3` el veredicto es falso (ver el hallazgo de
arriba). Corriendo la validación después de cada revisión, mientras se arma, `r2` da
`:conforms false` correctamente; pero ese resultado no queda guardado en ninguna parte
(`history list` da `count: 0`). Faltan: B3, G5 (corridas guardadas con su alcance) y D4.

## Z2 · Comprobar un cambio sin hacerlo

### 7. OAuth además en QA · a medias

No hay un comando para probar un cambio sin escribirlo (`(what-if …)` existe en el código pero no
está en ninguna superficie: `Unable to resolve symbol: what-if`). Se puede armar a mano, en
memoria:

```
$ DIR/kimun eval --memory '(do (assert-prop "despliegue/modo-de-autenticacion" api-de-pagos OAuth) (validate-shapes))' --format text
backend: memory
value: {:engine "pyshacl 0.40.2", :conforms false, :results [{… :focus "api-de-pagos", :path "despliegue/modo-de-autenticacion", … :source-shape "qa/ModoUnico", :constraint "sh:MaxCountConstraintComponent", …}]}
```

Nombra la regla y no escribe nada. Pero no prueba lo que se preguntó: en `r3` la validación ya
falla antes de agregar nada, así que el resultado es el mismo con y sin el cambio; y la
proposición agregada queda en el contexto `kimun.session`, no en `qa` (`assert-prop` no deja
elegirlo). En `r1`, donde la base sí conforma, la misma receta con `SAML` pasa de
`:conforms true` a `:conforms false`: el mecanismo funciona cuando la regla no está ya rota.

El camino que sí escribe no rechaza nada:

```
$ DIR/kimun declare add --to kimun/qa.clj '(modo-de-autenticacion api-de-pagos SAML)' --format text    # en r1
added: true
propositions: [{:r "despliegue/modo-de-autenticacion", :a {:term "api-de-pagos"}, :b {:term "SAML"}, :context "qa", :at {:file "kimun/qa.clj", :line 31}, …}]
$ git status --short
 M kimun/qa.clj
```

La regla solo se ve rota después, al validar. Falta: C1.

### 8. SAML además en Producción · no

La receta en memoria no sirve: no deja decir en qué ambiente va la afirmación, y como la regla
se evalúa sobre todos los ambientes juntos contesta igual que en la pregunta 7. Escribiendo el
cambio (lo que la pregunta pide no hacer) se ve que kimun contesta lo contrario de lo esperado:
da por rota la regla de QA por un cambio hecho en Producción.

```
$ DIR/kimun declare add --to kimun/produccion.clj '(modo-de-autenticacion api-de-pagos SAML)' --format text    # en r1
added: true
$ DIR/kimun eval '(validate-shapes)' --format text
value: {:engine "pyshacl 0.40.2", :conforms false, :results [{… :source-shape "qa/ModoUnico", …}]}
```

Faltan: C1 y validar dentro del contexto.

### 9. El proyecto quedó igual · sí

`eval --memory` no toca archivos (`git status --short` vacío) ni la base: en `r1`, la validación
que sigue a la receta vuelve a dar `:conforms true`. `declare add` sí escribe; lo deshice con
`git checkout -- kimun/qa.clj`, y además deja una actividad en `history list`.

## Z3 · Por qué se sostiene un hecho

### 10. Por qué sostiene SAML en QA · a medias

```
$ DIR/kimun declare about --proposition 9010cb56fe268a890b42d197819dc65e7718f64b486f4035250bd398d18f23ce --format text
proposition-record: {:r "despliegue/modo-de-autenticacion", … :sources [{:path "README.md"} {:path "config/qa.yaml"}], … :b {:term "SAML"}, :context "qa", :by "reading kimun/qa.clj:10", :how :observed, :a {:term "api-de-pagos"}}
results: [{:via :proposition, :proposition {:r "despliegue/dice", … :id "980be18c…", … :a {:anchor {:path "README.md", :locator [["API de pagos" "QA"] {:type :paragraph, :n 1}]}}}, …}
          {:via :proposition, :proposition {:r "despliegue/dice", … :id "1dbe028b…", … :a {:anchor {:path "config/qa.yaml", :locator []}}}, …}]

$ DIR/kimun eval '(certainty "prop:9010cb56fe268a890b42d197819dc65e7718f64b486f4035250bd398d18f23ce")' --format text
value: {:ref "prop:9010cb56…", :state :firm, :supports [{:ref "at:README.md#[[\"API de pagos\" \"QA\"] {:type :paragraph, :n 1}]", :status :resolved} {:ref "at:config/qa.yaml", :status :resolved}]}
```

Llega a los dos archivos, al fragmento y al lector que lo leyó. `declare anchors` agrega las
líneas (`:lines [6 7]`) y la huella del texto. No llega a la **revisión**: nada dice en qué
commit se leyó cada fuente. Falta: D7 (fuente, revisión y ocurrencia).

### 11. Si el README dejara de decirlo · a medias

La respuesta se deduce de la salida anterior (dos respaldos, cada uno con su fuente), pero kimun
no la da: no distingue «cada respaldo basta» de «hacen falta los dos», y no se puede probar el
retiro sin editar el README. Faltan: G4 (composición) y C1.

### 12. OAuth en QA: desde cuándo no · a medias

El «hoy no» sale: la consulta de la pregunta 2 solo trae SAML, y la proposición de OAuth en QA
ya no existe (`proposition-record: nil`, pregunta 3). Desde cuándo y en qué se apoyaba, no: kimun
no guarda memoria consultable de lo que dejó de valer. Tampoco distingue «sin respaldo» de
«nunca se dijo». Faltan: B2, B6 y G3.

### 13. Qué comprobación dice que QA cumple su regla · no

`validate-shapes` nombra la regla y el motor (`pyshacl 0.40.2`), pero en `r3` dice que no se
cumple (falso, ver el hallazgo) y no deja registro de la corrida ni de qué estado inspeccionó.
Faltan: D4 y G5.

## Z4 · Otros lenguajes

### 14. Exportar QA a un formato estándar · sí

```
$ DIR/kimun eval '(export-rdf {:format :trig :contexts ["qa"]})' --format text
value: {:format :trig, :text "@prefix dcterms: <http://purl.org/dc/terms/> .\n…
GRAPH <urn:kimun:context:qa> {
  <urn:kimun:ref:at%3AREADME.md%23…>
      rdf:type oa:SpecificResource ;
      oa:hasSelector _:ac08351d6d4ebacb2 , _:aceee9d3ca2ebe2c9 ;
      oa:hasSource <urn:kimun:ref:at%3AREADME.md> ;
      <urn:kimun:term:despliegue%2Fdice> <urn:kimun:prop:9010cb56…> .
  <urn:kimun:term:api-de-pagos>
      <urn:kimun:term:despliegue%2Fmodo-de-autenticacion> <urn:kimun:term:SAML> .
  _:ac08351d6d4ebacb2 rdf:type oa:TextQuoteSelector ; oa:exact "La API usa SAML como modo de autenticación.\n" .
  …
```

El texto, sacado del envelope, se carga con `rdflib` (`Dataset().parse(…, format='trig')`): 90
cuádruplas en dos grafos, `urn:kimun:context:qa` y `urn:kimun:context:kimun.provenance`. Está la
afirmación de QA y no la de Producción. Se conservan el ambiente (grafo nombrado y
`kimun:context`), la identidad (`urn:kimun:prop:<id>`, como `rdf:Statement`) y la fuente (el
fragmento, su archivo, la cita exacta y las líneas). `export-rdf-check` da `:isomorphic true` y
declara una pérdida: de las dos lecturas del mismo hecho solo se exporta el autor de la primera
(`:lost [{:what :also-at …}]`). No conserva la revisión de la fuente (igual que la pregunta 10).

### 15. Consulta estándar por ambiente · sí

```
$ DIR/kimun sparql 'SELECT ?g ?modo WHERE { GRAPH ?g { <api-de-pagos> <despliegue/modo-de-autenticacion> ?modo } }' --format text
rows: [{:g {:kind :context, :name "qa"}, :modo "SAML"} {:g {:kind :context, :name "produccion"}, :modo "OAuth"}]
```

También con `--context qa` y `--context produccion` por separado. Sin `GRAPH` ni `--context` la
misma consulta da los dos modos mezclados (`rows: [{:modo "SAML"} {:modo "OAuth"}]`): el agente
tiene que saber pedir el ambiente.

### 16. Correr la batería de lenguajes · no

No existe (nodo L2). Lo más parecido, `vocab check`, solo funciona dentro del repo de kimun:

```
$ DIR/kimun vocab check --format text
✗ vocab/missing: no compiled vocabularies found in resources/kimun/vocab/
```

## Lo que el agente tiene para descubrirlo

No lo probé con un agente; es lo que vi al buscar cada comando.

- `kimun --help` lista los grupos de comandos, pero las formas que contestan las preguntas 6, 7,
  10, 13 y 14 (`validate-shapes`, `certainty`, `operational-value`, `export-rdf`) solo están en
  `(sdk-catalog)`, dentro de `eval`. `kimun --help` no nombra `sdk-catalog`, y `eval '(help)'`
  lista las formas del REPL sin las del SDK ni `sdk-catalog`.
- `code catalog` es otro catálogo (`sdk/*`, de solo lectura) y no trae ninguna de esas formas.
- Sin `--format text`, cada respuesta es un envelope JSON de una línea por proposición con todos
  sus campos; `declare about` no resume.
- Requerir un vocabulario (`vocab.sh`, `vocab.rdf`) sube el proyecto de 6 a 3397 proposiciones:
  las consultas sin filtro devuelven sobre todo vocabulario.
- `(reason)` agrega a la sesión viva lo que infiere (3209 proposiciones en este proyecto): una
  consulta posterior en el mismo servicio residente las ve.

## Lo que no comprobé

Las salidas completas de estas corridas están en `runs/subagents/run-deskops-e-57df8c3b34ec/salidas/`.

- El paquete de `bb release`: todo se corrió con `bin/kimun` del checkout. La prueba Z usa el
  paquete; ahí cambian el binario y cómo llegan el pod y el Python del adaptador.
- `-o FILE` con una ruta fuera del proyecto: el comando imprimió el envelope y no escribió el
  archivo; no miré por qué.
- Que la historia de la base tenga de verdad las tres publicaciones: lo dice el diseño
  (`docs/v2/drafts/diseno-grafo-publicado-crab.md`), no hay comando con que mirarlo.
