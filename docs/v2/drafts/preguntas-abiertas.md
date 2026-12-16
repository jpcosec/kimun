# Preguntas abiertas al dueño (2026-10-09)

> **Poda 2026-11-16.** La ronda del 2026-11-15 con el dueño (`drafts/sesion-2026-11-15.md`) respondió o dejó
> sin objeto once filas; están en «Cerradas el 2026-11-15/16», abajo de la tabla. Las notas históricas
> siguientes que dicen «ninguna está respondida» son de antes de esa ronda. **Tras las decisiones del dueño del
> 2026-12-12** (nota al final, sección «Cerradas el 2026-12-12») queda abierta una sola: `D-G`; y el dueño
> la declaró fuera del alcance actual, sin decidirla.

> **Actualización 2026-11-14 (estado histórico; para D0 vale la nota del 2026-11-15):** las alternativas D0/D-G de la tabla inferior son históricas
> y ya no deben presentarse como elecciones vigentes. El dueño aclaró que identidad no es hash
> ni anclaje topológico y encargó definirla mediante revisión documental con el concilio.
> Exige seguir topologías marcadas y cambios temporales, con niveles de abstracción.
> Las dos verificaciones son vigencia respecto de una huella y, condicionalmente, verdad del
> resultado de ejecuciones marcadas. Estamos en S–M; G se aborda después.
> Dirección registrada en la cabecera de `docs/v2/14-juego-del-lenguaje.md`.
> Pendiente de diseño: contrato de unidad/continuidad a través de cambios y contrato de ejecución;
> no se considera aprobada una representación técnica ni desbloqueada su implementación.

> **Aclaración posterior, 2026-11-14 (estado histórico; el «bloqueo restante» que nombra quedó resuelto el 2026-11-15):** el dueño distingue dos etapas,
> `anchoring` y `hecho detectado`, y separa realidad de hecho. Esto resuelve
> el nudo conceptual de la D0 anterior; la tabla inferior conserva su texto
> histórico. El bloqueo restante para K1 es un contrato positivo de identidad
> y continuidad de nodos, y de vínculo entre etapas. Véase
> `runs/research/2026-11-14/concilio/d0-dos-etapas-{claude,agy,pi}.md`.

> **Actualización 2026-11-15 — D0 ya no es una pregunta al dueño.** El dueño corrigió al
> concilio: las premisas de identidad ya estaban fijadas (identidad ≠ hash ≠ anclaje
> topológico; realidad ≠ hecho; dos etapas, anchoring → hecho detectado; seguir las topologías
> marcadas en el tiempo; hecho relacional `(R A B)`; Zettelkasten como fuente) y no hay que
> pedírselas otra vez. El concilio derivó de ellas un contrato de identidad y continuidad para
> S–M: `runs/research/2026-11-15/concilio/d0-contrato-sintesis.md`. Sus reglas son **inferencias del concilio**, no
> texto del dueño. Lo que queda es implementación (K1) y decisiones técnicas del equipo, como el
> formato del id. La base de la recursión de `(R A B)` y la lógica de verdad son de G. D0 salió
> de la tabla de preguntas activas; su texto anterior está más abajo, como historia.

> **Nota 2026-11-15 — preguntas nuevas, salidas de cortes ejecutados ese día.** Las filas de la
> tabla de abajo (salvo D-G) las plantearon los informes de los cortes ejecutados el 2026-11-15, no
> el dueño. Cada fila registra la pregunta, las opciones que el informe o el spec dan, la evidencia
> y qué bloquea. **Ninguna está respondida ni recomendada aquí**; cuando el dueño decida, la
> respuesta va a `docs/v2/05-estado.md` o a `docs/v2/14-juego-del-lenguaje.md` y la fila se borra.
> Dos de las evidencias (GC y M1e) viven en worktrees aún no integrados; por eso no llevan ruta.

> **Nota 2026-11-15, segunda tanda: más preguntas, salidas de informes y planes.** Las filas
> `P1-linea`, `LINAJE`, `RENOMBRAR`, `K2b`, `K2a-fanout`, `K5-nombres`, `LATIDO`, `M2-modo` y
> `S2b-anclas` salen de la sección «C. Preguntas nuevas para el dueño» (Q1 a Q9) de
> `runs/research/2026-11-15/planes/plan-2.md`; `K1f-campo` sale del informe de K1f; y `K2b`,
> `K2a-fanout`, `LATIDO` y `S2b-anclas` llevan además los hechos medidos de K2b-0, MED1 y S2b-cp.
> `M2-derivar` y `M2-desk` son hallazgos del corte M2a, hecho pero **no integrado**: su evidencia
> no está en el repo. Son preguntas del equipo, no del dueño, y **ninguna está respondida ni
> recomendada aquí**; las lecturas «del plan» están marcadas como tales. La decisión 47 (RS1 y RS2,
> criterios propuestos por el equipo y pendientes del dueño) vive en
> `docs/v2/12-ecosistema-y-pendientes.md §1` (filas `RS1`, `RS2`); la fila `RS1` de aquí solo remite a ella.

> **Decidido por el dueño el 2026-11-15 (no son preguntas):** (1) «producto funcional» significa
> terminar todo lo planificado en `docs/v2/12-ecosistema-y-pendientes.md §1`; (2) `C2` (cliente
> Python y rutas HTTP de `graph_ui`) se retiró, y el mismo día quedó **diferida**, no retirada:
> kimun reemplazará el núcleo de sldb y el wrapper Python se agrega después de que kimun esté
> probado (decisión 47 de `05-estado.md`; filas `C2`, `RS1` y `RS2` de `12 §1`).

> **No es una pregunta abierta: la identidad de una clase entre revisiones.** El texto vigente ya
> lo dice: `docs/v2/14-juego-del-lenguaje.md §18` punto 3 (l. 243, «Una clase cambiada es otra
> clase») y `docs/v2/16-modelos-como-subgrafos.md §4.3` (l. 216-218). El plan
> `runs/research/2026-11-15/planes/M1-plan.md §3.1` la había presentado como duda; no se
> trata como tal. **Conversación pendiente:** el dueño pidió conversar sobre el malentendido que
> originó esa pregunta. Su contenido no está registrado en ningún documento y no se infiere aquí;
> queda anotado solo como conversación por tener.

> Lo que bloquea seguir. Cada respuesta se registra en `docs/v2/05-estado.md` (decisión) o en
> `docs/v2/14-juego-del-lenguaje.md`, y se borra de aquí. Qué depende de cada una: `docs/v2/12 §1`.

| # | pregunta | material para decidir | bloquea |
|---|---|---|---|
| D-G **(Dueño, 2026-12-12: «esto esta fuera del alcance actual» — fuera del alcance actual, diferida; NO decidida.)** | Eje de verdad en G: (a) literal del dueño — verdad = anclado/derivado, sentido = sinnvoll/sinnlos/unsinnig; (b) P4 de codex — anclado/derivado es el eje de *soporte*, y además existe un valor operacional TRUE/FALSE/UNKNOWN para falso explícito y desconocimiento | `docs/v2/drafts/capa-g-dudas.md`, `docs/reviews/wittgenstein-superset/proposals/04-contextual-graph.md`, `docs/reviews/wittgenstein-superset/respuesta-claude.md` (Matiz 1) | G1 **Respondida en dirección (dueño, 2026-12-15, Plannotator): sí a (b) — el valor operacional TRUE/FALSE/UNKNOWN existe como índice derivado por (hecho, contexto), nunca escrito por un actor. Condición del dueño: «dejemoslo lo mas compatible con las ontologias antiguas, shacl y wea posible. Revisa eso antes». Revisado antes de registrar: las ontologías enviadas (`vocab.rdf/rdfs/owl/sh/dcterms/...`) ya traen el vocabulario (`sh:conforms`, severidades); el índice debe expresarse con ese vocabulario, no con uno nuevo de verdad. La implementación sigue diferida: G se diseña después de S/M (ver `capa-g-dudas.md`).** |
| RS1 | **Criterio de «probadamente funcionando» para el reemplazo de sldb.** El criterio (a a e) lo propuso el equipo y está **pendiente del dueño**; vive en la fila `RS1` de `docs/v2/12-ecosistema-y-pendientes.md §1` (l. 94), y las filas `RS2` y `C2` dependen de él (decisión 47 de `docs/v2/05-estado.md`). No se copia aquí | `docs/v2/12-ecosistema-y-pendientes.md §1` (`RS1`, `RS2`, `C2`); `docs/v2/05-estado.md` decisión 47 | `RS2` y `C2` (`12 §1`) |
| SERVE-4 | **Respondida (dueño, 2026-11-25):** «Creo que es claro que ese endpoint es un peligro y hay que borrarlo». **Tope de tamaño de cuerpo y de costo del parser en `serve`.** `POST /docs/ingest` acepta cuerpos hasta el límite de la librería (8 MB) y el costo del parser no tiene tope; el informe no encontró un tope barato sin cambiar el contrato. Es el punto 4 de la fila cerrada `SERVE`. Opciones: ninguna propuesta en el informe | `runs/subagents/2026-11-16-serve-seguro/REPORT.md` (vector 1, «Qué quedó abierto»); `runs/subagents/2026-11-16-serve-seguro/vectors-after.md` | cerrar el vector 1 de `serve` (etapa 6 del plan) **2026-12-15: el dueño difiere el tope («Necesito detalle para esto, veamoslo despues»). Detalle presentado el mismo día en `docs/v2/06` §serve («Cuerpo y costo de parseo»): hoy manda el tope de http-kit (8 MiB, `:max-body` default, `start!` no lo baja); el cuerpo se lee entero y se parsea una vez; rutas caras: `/api/eval` y `/api/author/declare` (evalúan), `/api/author/save` y `/save` (documento entero). **Cerrada el 2026-12-16 («dale nomas» a la opción recomendada): 2 MiB por defecto, configurable con `serve --max-body BYTES`.** |
| GRAMATICA-CLJ | **Respondida (dueño, 2026-11-25):** «por que me preguntai una wea que es obvia? hay una forma de que dejes de preguntar obviedades?» Confirmada (dueño, 2026-11-26): «que todo se lea igual» (incorporar la gramática de Clojure al pod de Tree-sitter). **¿Descargar la gramática de Clojure para el pod?** El pod trae las gramáticas de Markdown y Python (`pods/treesitter/Cargo.toml`), no la de Clojure; bajarla pide red. Alternativa planteada por el coordinador: leer código con el lector de Babashka, que solo sirve para Clojure. | `docs/v2/drafts/plan-producto.md` (etapa 3, «Nodos de código»); `pods/treesitter/Cargo.toml` | nodos de código (etapa 3) |
| RAZON | **Respondida (dueño, 2026-11-26):** «A,» (opción A: sacar la exigencia muerta de `--reason`; las razones de los cambios viven en Git). **¿Dónde debe quedar registrado el porqué (`--reason`)?** Al borrar el journal, `kimun/meta` dejó de escribirse: el `--reason` de `docs reanchor\|untrack\|delete\|mark\|unmark` y el `:origin` de `models import` ya no quedan registrados en ningún sitio (siguen en la respuesta del comando). El informe dice que hace falta un lugar nuevo y no lo decidió; no propone opciones | `runs/subagents/2026-11-16-sin-rehacer-git-1/REPORT.md` («Decisiones y desvíos», punto 1) | nada bloquea el código; es una pérdida de información hoy |
| PRUEBAS-ALMACEN | **Respondida (dueño, 2026-11-26):** «todo lo que vaya a implicar dejar ruido boralo, paridad incluido». **¿Quiere de vuelta alguna de las pruebas de promesas del store que se fueron con la carpeta de paridad?** Al borrar `test/kimun/parity/` entero se fueron promesas propias del almacén, no solo de v1: `durability`, `merkle_promises`, `shards_promises`, `cache_promises`, `closed_gaps` (escritores concurrentes y lock entre procesos) y `optional_field_hash`; y `cst_ast_parity_test` (CST nativo contra pod sobre el corpus de v1). `promises.md` y `14` ya no las citan. Viven en el historial de git, antes de `5ed1deed` | `runs/subagents/2026-11-16-sin-paridad/REPORT.md` («Pruebas que se fueron», advertencia) | nada bloquea el código |


## Cerradas el 2026-12-12 (dueño)

Decisiones del dueño en la sesión del 2026-12-12, en el orden en que las dio. Las filas salieron de
la tabla activa; su texto anterior queda en el historial git.

| # | cierre | cita del dueño |
|---|---|---|
| `M1e` | **Ratificada:** las proyecciones de generación de spec 16 (`:mode :sections` y lo que el fixture fija) quedan como el equipo las infirió | «dale» (2026-12-12) |
| `16-det` | **Ratificada:** los detalles del spec 16 resueltos como inferencia del equipo (herencia en diamante, y los demás de la fila) | «dale» (2026-12-12) |
| `P1-linea` | **Ratificada:** la línea entre la base y el grafo queda como la trazaron `14 §19` regla 3 y `16 §5` | «dale» (2026-12-12) |
| `A1.1` | **Ratificada:** un elemento capturado y su sensor `S` quedan como el equipo los modeló | «dale» (2026-12-12) |
| `U1` | **Descartada por obsoleta** (superficie de store retirada el 2026-12-02, `05-estado.md:18`): no hay store al que pedirle `needs-human` por una unidad de campo `missing` | «dale» (2026-12-12) |
| `F1-H3` | **Descartada por obsoleta** (misma retirada): el desfase «store por delante del archivo» era del almacén de historia | «dale» (2026-12-12) |
| `RENOMBRAR` | **Descartada por obsoleta** (misma retirada): renombrar un campo dentro de un documento era continuidad de unidad del almacén | «dale» (2026-12-12) |
| `K1f-campo` | **Descartada por obsoleta** (misma retirada): trasladar una unidad de campo entre documentos era del almacén de unidades | «dale» (2026-12-12) |
| `LATIDO` | **Descartada por obsoleta** (misma retirada), salvo la pieza «cómo detectar un cambio sin releer todo», que ya respondió el sensor por git: no queda resto que preguntar | «dale» (2026-12-12) |
| `S2b-anclas` | **Descartada por obsoleta** (misma retirada): las anclas que referencian ids de unidad eran de la superficie de store | «dale» (2026-12-12) |

`D-G` **no** está aquí: sigue en la tabla activa, anotada por el dueño como fuera del alcance actual
(diferida, no decidida).

## Cerradas el 2026-12-16

| # | cierre | cita del dueño o motivo |
|---|---|---|
| EVALUADOR | **Rediseñar sobre lo que existe hoy**: tarea `task-redisenar-el-evaluador-anclado-sobre-lo-que-existe-hoy` (diseño primero, para aprobación) | «Diseñarlo de nuevo sobre lo que existe hoy» (Plannotator, 2026-12-16) |
| G1 | **Al drawer**, no inmediato | «OJO, eso va a drawers, no es trabajo inmediato» |
| G3 | **Sí, embeddings opcionales**: se ofrecen y se usan apenas estén activos, como Jev; tarea `task-embeddings-opcionales-en-la-busqueda-g3`. Los hits ya dicen `:ranker` | «embeddings es opcional (igual que jev) pero tienen que ofrecerse y usarse apenas esten activos» |
| NODE | **Descartada** | «Nunca se intento hacer correr esta wea en node, no se quien definio eso» |
| RS1 | **No se hace la prueba de ingesta**: hay que copiar la funcionalidad de la suite SLDB_1, no importar su código como plugins; lo desbloquea definir qué es un plugin para kimun (sldb trabaja en eso) | «hay que "copiar" todo lo que tiene la suite SLDB_1, desde la funcionalidad y no importando su codigo como plugins…» |
| FILAS-OBSOLETAS | RS2, C2, P1, K2b, K5, S2b, G2 cerradas u obsoletas en `12 §1`, con su evidencia | «Sí, cerrarlas todas» |

## Cerradas el 2026-12-15

| # | cierre | cita del dueño o motivo |
|---|---|---|
| D-G-operacional | **Aceptada en dirección (G1):** TRUE/FALSE/UNKNOWN no es un eje propio: es un `sh:ValidationReport` calculado por contexto (`:how :calculated`, nunca escrito por un actor). TRUE = `sh:conforms true`; FALSE = un `sh:ValidationResult` con `sh:resultSeverity sh:Violation`; UNKNOWN = ninguna forma cubre el hecho (mundo abierto de RDF). Vocabulario: `vocab.sh` ya enviado; motor: pySHACL (fila 6 ratificada). **Implementado el 2026-12-15** como op SDK `(operational-value prop-id [{:context c}])` (`components/ops/src/kimun/ops/sdk/types.cljc`) | «Sí, como índice derivado por (hecho, contexto), nunca escrito por un actor» + «dejemoslo lo mas compatible con las ontologias antiguas, shacl y wea posible. Revisa eso antes» (Plannotator, 2026-12-15); mapeo aprobado: «dale entonces» |
| 24/31/35 | **Reescritas sobre las ontologías estándar ya enviadas, no como eje de verdad.** **24** (`:status` observed/confirmed/rejected/retracted) → PROV-O: `prov:wasAttributedTo` (quién), `prov:wasGeneratedBy` una `prov:Activity` (lectura, receta, prompt), `prov:wasInvalidatedBy` (retractado). **31** (salida de prompt `proposed`) → `oa:Annotation` con `oa:motivatedBy` (`oa:assessing`/`oa:editing`) y `oa:hasTarget` el hecho, más su actividad PROV (modelo + hash del prompt): una anotación, no un hecho. **35** (autoridad humana) → `odrl:Policy`/`odrl:Permission`: quién (`odrl:assignee`) puede qué (`odrl:action`: aceptar, curar); la política de la fila 9 es una política ODRL declarada. El `:how` interno (`declared/observed/proposed/calculated`) queda como índice rápido y se expresa como PROV. Hecho el 2026-12-15: las propuestas de corrección de `propagate` son `oa:Annotation` + `oa:editing` | «revisa como resuelve esto las ontologias antiguas que dejamos» + «dale entonces» (2026-12-15); vocabularios `resources/kimun/vocab/{prov,oa,odrl,sh}.clj` |
| MCP-extensiones | **Aceptada:** mecanismo de extensión por proceso además de los paquetes de Anillo 4. Vive en la base `mcp` de Polylith (`bases/mcp`, ya base aparte de los paquetes, como `cli`/`http`); el contrato de registro del proceso externo se diseña al implementar | «Sí: un mecanismo de extensión por proceso, además de los paquetes» + «MCP deberia ser una base aparte de los paquetes o no? siguiendo polylith» (Plannotator, 2026-12-15) |

## Cerradas el 2026-11-15/16

Salieron de la tabla activa con el reencuadre del dueño (`drafts/sesion-2026-11-15.md`). Cada una dice qué se
respondió (con la cita) o por qué perdió su objeto. Su texto anterior queda en el historial git.

| # | cierre | cita del dueño o motivo |
|---|---|---|
| SERVE | **Respondida (puntos 1–3; ver `SERVE-4` para el 4):** (1) las rutas HTTP se confinan al proyecto (absoluto, `..`, enlaces que salen, `.git`/`.kimun` y nombres con separadores se rechazan con `serve/path-outside-project`; la CLI no cambia); (2) `--host` no loopback sin token **no arranca**, `--token ""` es error de uso, sin bandera `--insecure`. Puntos 1 y 2: el plan aprobado por el dueño el 2026-11-16, etapa 6 («`serve`: rutas confinadas al proyecto y token obligatorio fuera de loopback», `drafts/plan-producto.md`). (3) Sin token en loopback: `Host` debe ser loopback con el puerto del servidor, un `Origin` ajeno se rechaza en toda ruta salvo `/health`, todo `POST` con cuerpo exige `application/json`, y `--cors` exige token. Punto 3: **elección del coordinador, conservadora; el dueño puede cambiarla**. (4) tope de cuerpo y de costo del parser en `/docs/ingest`: quedó abierto en ese corte (8 MB de la librería); la decisión posterior está en `SERVE-4` | Plan aprobado 2026-11-16 (puntos 1 y 2); evidencia: `runs/subagents/2026-11-16-serve-seguro/` (`REPORT.md`, `vectors-after.md`, `mutation.txt`); `test/kimun/surface/http/serve_safe_test.cljc`; `docs/v2/06-superficies-y-cli.md` (`serve`) |
| GC | **Respondida en dirección:** no se borra nada automáticamente; lo que nada referencia se marca «borrado» y se quita solo según una política que el proyecto declara por tipo de dato. El `stores gc` retenido (un paso, ventana de una hora) no se integra como está | «no deberíamos borrar nada así automáticamente, algo que nada referencia se marca como "borrado" y luego si queremos por ejemplo reducir el caché o limpiar se quita.» y «eso debería poder declararse por cada proyecto y según cada tipo de dato.» (`§5`) |
| PLANES | **Perdió su objeto:** no hay planes resueltos que guardar si el journal y los planes como registro propio sobran | «Así es.», a la pregunta de si las declaraciones deben vivir como formas de Clojure y el journal y los planes dejar de hacer falta (`§6`) |
| F10 (parte a de `F10 / A1.1`) | **Respondida en dirección:** un documento generado es una materialización desde modelos, no una fuente; no hay «datos de la instancia» que guardar aparte. (La parte b sigue abierta como `A1.1`) | «TODOS los documentos que genera SLDB siguen lo mismo. Pasarían a ser MATERIALIZACIONES DESDE MODELOS.» (`§4`); «Para poder "ver el conocimiento" hay que materializarlo en otro lado» (`§2`) |
| LINAJE | **Respondida en dirección:** el linaje entre unidades es una relación más del grafo, y las relaciones son nodos. Dónde se anota el detalle (descriptor, journal, nodos) es diseño de la etapa 4 del plan, no pregunta al dueño | «lo importante no es el nodo mismo, son sus relaciones.» (`§2`); «otra son las relaciones (que a su vez son nodos dentro de kimun)» (`§3`). La lectura «linaje = una relación más» es del equipo |
| M2-modo | **Perdió su objeto:** `M2` ya no es regenerar modelos para leer los Markdown del desk como fuentes, así que no hay que elegir `:legacy`/`:strict` por modelo del desk ni cómo escribir un campo de un `source` | «Los documentos fuentes son los documentos fuentes de cualquier otro proyecto tal y como si no usara NADA de kimun/sldb/deskops.» (`§4`) |
| M2-derivar | **Perdió su objeto:** el corte M2a (derivar modelos v1 con base a spec 16) iba en la dirección equivocada y no se integra | mismo (`§4`; «Lectura»: M2a guardado en `runs/research/2026-11-15/retenidos/`, no se integra) |
| M2-desk | **Perdió su objeto:** el include del desk no declara modelos ni documentos y M2a no se integra | mismo (`§4`) |
| K2b | **Perdió su objeto:** el índice mmap y las aristas por documento son parte de rehacer git, diferido | «el "rehacer git" déjalo EXPLÍCITAMENTE diferido para después.» (`§11`) |
| K2a-fanout | **Perdió su objeto:** el fan-out del árbol Merkle por ruta es parte de rehacer git, diferido | mismo (`§11`) |
| K5-nombres | **Perdió su objeto:** el índice de nombres y la política de retención son del almacén de historia propio, diferido | mismo (`§11`); el borrado se rige por `§5` (fila `GC`) |
| 16§3.5 | **Perdió su objeto: el modo de compatibilidad con v1 se borró** (2026-11-16, `5ed1deed`): el selector tiene un solo modo, el de `:strict` (un campo cuya sección falta es `:missing`; una sección presente y vacía vale `""`); evidencia `runs/subagents/2026-11-16-sin-paridad/REPORT.md` | «olvidémonos de la paridad con v1 hasta que terminemos esta "rearquitecturización"» (`§8`); «borra toda la grasa» (`§9`) |

~~Respondida **en parte** y todavía en la tabla activa: `LATIDO` … Reformulada y abierta: `RENOMBRAR`.~~
(2026-12-12: las dos cerraron, ver «Cerradas el 2026-12-12».)

**Retirada de las preguntas activas el 2026-11-15: D0.** No bloquea ni se le pregunta al
dueño. Sus premisas ya estaban fijadas; el concilio derivó de ellas el contrato de identidad y
continuidad en S–M (`14 §21`, `runs/research/2026-11-15/concilio/d0-contrato-sintesis.md`), y
lo que queda es implementarlo (K1). El texto con que figuraba en la tabla se conserva como
historia; sus alternativas (a) y (b) ya no son elecciones vigentes:

| # | pregunta (histórica) | material | bloqueaba |
|---|---|---|---|
| D0 | ¿Se adopta para todo el kernel "identidad = lugar (estructural para S, semántico para M/G); hash = verificación de mutación"? Revisa `01 §4` principio 3 y las decisiones 1, 3 y 4. Opciones: (a) IDs taxonómicos puros, ningún CAS como identidad; (b) conservar el CAS para objetos de contenido y añadir ocurrencias S, símbolos M contextuales y hechos G en contexto con IDs propios (propuesta P2 de codex). | `docs/v2/drafts/fuentes-identidad.md` (fuentes con direcciones), `docs/v2/drafts/ids-desde-matrix.md`, `docs/v2/14-juego-del-lenguaje.md §21` | K1, K2b, S2, G1 (`12 §1`) |

Respondidas el 2026-10-09 (registradas en `14 §21`): ID estructural roto = borrado (se declara) o
mutación (lo detecta el hash); un símbolo nuevo nace en el contexto del documento y subirlo o
declararlo `equivalent` es curaduría. Los modelos del desk se borran para dejar una versión estable
(se regeneran en M2). Las ramas `close/spec15` y `close/A4` se cerraron (contenido en
`runs/research/2026-10-08/`).

Suspendidas hasta la capa G (G1): las preguntas del borrador del spec 15
(`runs/research/2026-10-08/spec15/15-capa-g.md §12`), que deben revisarse a la luz de
`docs/v2/drafts/capa-g-dudas.md`.
