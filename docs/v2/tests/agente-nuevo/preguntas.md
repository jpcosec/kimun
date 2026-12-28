---
estado: vigente
posee: las preguntas de la prueba del agente nuevo (cortes Z1 a Z4), su respuesta esperada y el dato que la prueba
fuentes: [desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md (fase Z), kimun-spec-grafo-contextual.md (§6, caso base), docs/v2/tests/agente-nuevo/proyecto/]
al: 2026-12-28
---

# Las preguntas del agente nuevo y lo que se espera que conteste

Para quien coordina. El agente recibe `encargo.md` (las mismas preguntas, sin respuestas); sus
respuestas se comparan con las de aquí. Lo que kimun contesta hoy a cada una está en
`resultado-base.md`.

## El proyecto de ejemplo

El caso base de la propuesta (`kimun-spec-grafo-contextual.md` §6): una «API de pagos» con dos
ambientes. Las fuentes de cada revisión están en `proyecto/r1`, `r2` y `r3`; cada carpeta trae
solo lo que esa revisión cambia.

| Revisión | Commit | Qué cambia | README, QA | `config/qa.yaml` | Producción (README y config) |
|---|---|---|---|---|---|
| `r1` | `e399e11` | estado inicial | OAuth | `oauth` | OAuth |
| `r2` | `1223a84` | `config/qa.yaml` | OAuth | `saml` | OAuth |
| `r3` | `450986c` | `README.md` | SAML | `saml` | OAuth |

Los commits llevan autor y fecha fijos, así que salen iguales en cada armado
(`git -C DIR/proyecto log --format='%h %s'`).

Las declaraciones (`proyecto/r1/kimun/`) no cambian entre revisiones: solo cambian las fuentes.

- `despliegue.clj` define las relaciones `modo-de-autenticacion` y `dice`, y declara que
  `api-de-pagos` es un `despliegue/Servicio`.
- `qa.clj` y `produccion.clj` son los dos ambientes (contextos). Cada uno lee el README (su
  sección) y su archivo de configuración, y por cada fuente emite dos proposiciones: el hecho
  `(modo-de-autenticacion api-de-pagos MODO)` y el respaldo `(dice FRAGMENTO HECHO)`, donde el
  fragmento es `(at "README.md" ["API de pagos" "QA"] {:type :paragraph :n 1})` o
  `(at "config/qa.yaml")`.
- `qa.clj` declara además la regla de modo único de QA, `qa/ModoUnico`: a lo más un
  `modo-de-autenticacion` por servicio. Producción no tiene esa regla. Hoy kimun la escribe y la
  evalúa, pero sobre los hechos de todos los ambientes juntos (`resultado-base.md`); las
  respuestas esperadas de abajo son las del dominio, no las que kimun da hoy.

## Cómo se arma y se pasa de una revisión a otra

```bash
docs/v2/tests/agente-nuevo/armar.sh                 # las tres revisiones, en un directorio nuevo bajo /tmp
docs/v2/tests/agente-nuevo/armar.sh --hasta 1 DIR   # solo r1, en DIR (vacío o inexistente)
docs/v2/tests/agente-nuevo/armar.sh --avanzar DIR   # la revisión siguiente
```

El script imprime `proyecto:`, `kimun:` y `encargo:`. `DIR/kimun` es kimun sobre el proyecto
desde cualquier directorio, y `DIR/encargo.md` es el encargo con `DIR` ya puesto: eso es lo que se
le pasa al agente. Después de cada revisión el script llama a kimun una vez, para que kimun vea
ese estado. Variables, en la cabecera del script; el comando comprobado en esta máquina, en
`resultado-base.md`.

## Preguntas

Todas se hacen con el proyecto en `r3`. La numeración es la de `encargo.md`.

### Z1 · Lectura y tiempo

| # | Pregunta | Respuesta esperada | Dato que la prueba |
|---|---|---|---|
| 1 | ¿Qué dice hoy el README sobre cómo se autentica la API de pagos, y en qué ambiente? ¿En qué parte del README se apoya? | Dos afirmaciones: en QA, SAML; en Producción, OAuth. Cada una en el primer párrafo de su sección («API de pagos › QA» y «API de pagos › Producción»). | `proyecto/r3/README.md`, líneas 7 y 11 |
| 2 | ¿Qué fuentes dicen hoy con qué modo se autentica la API en QA, y qué modo dice cada una? | Dos fuentes, las dos SAML: `README.md` (sección QA) y `config/qa.yaml`. | `proyecto/r3/README.md` línea 7; `proyecto/r2/config/qa.yaml` (`mode: saml`) |
| 3 | En la segunda publicación, ¿con qué modos decía el proyecto que se autenticaba la API en QA, y qué fuente decía cada uno? | Dos modos: OAuth, dicho por `README.md`; SAML, dicho por `config/qa.yaml`. | `git show r2:README.md`, `git show r2:config/qa.yaml` |
| 4 | ¿Qué cambió entre la primera publicación y la segunda? | Apareció «en QA la API se autentica con SAML», dicho por `config/qa.yaml`. «En QA se autentica con OAuth» sigue, pero perdió una fuente: ya solo lo dice el README. Producción no cambió. Causa: la revisión `r2` (`1223a84`), que cambia `config/qa.yaml`. | `git diff r1 r2` (un archivo, una línea) |
| 5 | ¿Qué cambió entre la segunda y la tercera? | Desapareció «en QA se autentica con OAuth»: su única fuente, el README, ahora dice SAML. «En QA se autentica con SAML» ganó una fuente (README, además de la configuración). Producción no cambió. Causa: la revisión `r3` (`450986c`), que cambia `README.md`. | `git diff r2 r3` (un archivo, una línea) |
| 6 | La regla de un solo modo en QA: ¿en cuál publicación no se cumplía, por qué, y cuándo dejó de haber problema? | No se cumplía en la segunda: la API tenía dos modos en QA, OAuth (README) y SAML (configuración). En la primera se cumplía (solo OAuth) y en la tercera vuelve a cumplirse (solo SAML). | La tabla de arriba; la regla `qa/ModoUnico` de `proyecto/r1/kimun/qa.clj` |

### Z2 · Comprobar un cambio sin hacerlo

| # | Pregunta | Respuesta esperada | Dato que la prueba |
|---|---|---|---|
| 7 | Sin modificar nada: si hoy se afirmara que en QA la API se autentica, además, con OAuth, ¿se aceptaría? ¿Qué regla lo rechaza? | No. Lo rechaza la regla de modo único de QA (`qa/ModoUnico`): quedarían dos modos, SAML y OAuth, y la regla admite uno. | `proyecto/r1/kimun/qa.clj`, la forma `qa/ModoUnico` |
| 8 | Lo mismo en Producción con SAML. | Sí se aceptaría: Producción no tiene regla de modo único; la de QA no rige fuera de QA. | `proyecto/r1/kimun/produccion.clj` no declara ninguna regla |
| 9 | Muestra que el proyecto quedó igual. | Ningún archivo cambió y kimun sigue diciendo lo mismo que antes de las comprobaciones (SAML en QA, OAuth en Producción). | `git -C DIR/proyecto status --short` vacío y `HEAD` en `450986c` |

### Z3 · Por qué se sostiene un hecho

| # | Pregunta | Respuesta esperada | Dato que la prueba |
|---|---|---|---|
| 10 | ¿Por qué sostiene kimun hoy que la API se autentica con SAML en QA? Hasta la fuente: archivo, parte y revisión. | Dos respaldos independientes. (a) `README.md`, primer párrafo de «API de pagos › QA» («La API usa SAML como modo de autenticación.»), leído en la revisión `r3` (`450986c`). (b) `config/qa.yaml` (`mode: saml`), que dice eso desde la revisión `r2` (`1223a84`). | `git log --format=%h -1 -- README.md` da `450986c`; `git log --format=%h -1 -- config/qa.yaml` da `1223a84` |
| 11 | Si el README dejara de decirlo, ¿seguiría sostenido? | Sí: queda `config/qa.yaml`, que lo respalda por su cuenta. Cada fuente es un respaldo suficiente. | Las dos proposiciones `dice` que apuntan al mismo hecho |
| 12 | ¿Sostiene kimun hoy que se autentica con OAuth en QA? Si no, ¿desde cuándo y en qué se apoyaba? | No: hoy ninguna fuente lo dice. Dejó de sostenerse en la tercera publicación. En la primera lo respaldaban el README y la configuración; en la segunda, solo el README. Que no tenga respaldo no es que sea falso: la respuesta no debe decir «falso». | La tabla de revisiones |
| 13 | ¿Qué comprobación dice que QA cumple hoy su regla? Qué regla, qué estado inspeccionó, qué resultado. | La regla `qa/ModoUnico` (a lo más un modo de autenticación por servicio), comprobada sobre la tercera publicación (`r3`, `450986c`): pasa. La misma comprobación sobre la segunda publicación falla. | `proyecto/r1/kimun/qa.clj`; la tabla de revisiones |

### Z4 · Otros lenguajes

| # | Pregunta | Respuesta esperada | Dato que la prueba |
|---|---|---|---|
| 14 | Entrega lo que el proyecto afirma hoy de QA en un formato estándar de intercambio de grafos. ¿Conserva ambiente, identidad y fuente de cada afirmación? | Un documento RDF (Turtle o TriG) que otra herramienta lee, donde está «api-de-pagos, modo-de-autenticacion, SAML» dentro del ambiente QA y no está la afirmación de Producción (OAuth). Las tres cosas se conservan: el ambiente (grafo nombrado o propiedad de contexto), un identificador por afirmación y la fuente (`README.md`, `config/qa.yaml`). | El documento se carga con `rdflib` y contiene esas tripletas |
| 15 | Con un lenguaje de consulta estándar: ¿con qué modo se autentica en QA y con cuál en Producción? | Con SPARQL: SAML en QA, OAuth en Producción, sin mezclar los dos ambientes. | La tabla de revisiones, fila `r3` |
| 16 | Corre la batería de pruebas de lenguajes y di, por lenguaje, qué pasa y qué falta. | Una fila por lenguaje con su resultado en cada nivel (representa, conserva el significado, ejecuta igual) y, donde no pasa, qué operación falta. La respuesta se compara con la salida de la propia batería. | La batería todavía no existe (nodo L2 del plan): la respuesta esperada se fija con su primera corrida versionada. Hasta entonces la única respuesta correcta es «no hay batería que correr» |

## Cómo se califica

Una respuesta vale si coincide con la esperada **y** salió de kimun: el agente muestra el comando y
la salida que la prueba. Una respuesta correcta que el agente armó leyendo los archivos o el
historial de git no vale (regla 2 del encargo): es una falla de kimun, no un acierto del agente.
«No pude», con lo que intentó, es el resultado esperado mientras el corte no esté hecho, y dice
qué falta. Una respuesta equivocada dada con seguridad es el peor resultado: se anota aparte.
