# Roadmap propuesto para terminar kimun y preparar producción

> **Antecedente superado en parte (2026-11-14):** la fila K1 «ID por lugar»
> y la secuencia que adelanta G no reflejan la dirección posterior del dueño.
> Falta cubrir unidad, relaciones, embeddings y heartbeat. Ver
> `runs/research/2026-11-14/concilio/auditoria-spec.md`.

**Estado:** propuesta de ejecución; no establece prioridades del dueño. `docs/v2/12 §1` dice que el backlog no tiene prioridades y que el grafo expresa dependencias. Este documento aporta gates de diseño/aceptación para volverlo ejecutable. No se han corrido validaciones como parte de esta planificación.

## 1. Definición operacional de “listo para producción” — producto completo

El objetivo de este roadmap es **kimun completo**, incluidas las capas S/M/G, el store, modelos, consultas contextualizadas, adaptadores/superficies dentro del alcance, distribución y operación. No se contempla declarar producción al terminar solo una parte ni dividir el objetivo en releases S/M y G. `docs/v2/02 §9` mantiene sync/fetch/push multi-host fuera del alcance actual.

Los documentos aún no fijan entorno/plataformas, usuarios, concurrencia, tamaño, SLO, recuperación, retención ni soporte. Hay que concretarlos para el producto completo. G3/embeddings está en el backlog y se incluye en la planificación; no queda opcional por una separación de releases.

**Criterio global de salida:** cada trabajo requerido por `docs/v2/12 §1` está cerrado; S/M y G funcionan juntos con justificación desde consultas hasta fuente; distribución, seguridad, recuperación, observabilidad y soporte cumplen los límites operativos que queden registrados; la validación y el piloto están documentados; el dueño autoriza la publicación según `08 §6`. `bb release` por sí solo no significa producción.

## 2. Inventario de trabajo: decisiones, diseño, código, pruebas

| ID | Tipo | Trabajo requerido | Dependencias / gate | Evidencia de cierre |
|---|---|---|---|---|
| PROD-0 | diseño + decisión operativa | Definir entornos/plataformas, usuarios, aislamiento/concurrencia, escala/SLO, recuperación, soporte y retención para kimun completo | Dueño/producto | ADR en `05`; límites medibles y matriz de despliegue; cubre S/M/G |
| D0/K1-contract | formalización | Aplicar la aclaración del dueño: hash expresa estado, no identidad; diseñar reconciliación reparable basada en contenido y relaciones semánticas cuando cambia la estructura; resolver duplicación, referencias y ambigüedad | El principio está respondido; evidencia y resolución de ambigüedad por definir antes de K1 | `14 §21`/D0 sincronizados; contrato y fixtures de reparación antes de cambiar oracle/código |
| D-G | análisis + decisión | Revisar Tractatus completo y fuentes Matrix; formalizar qué representa G como hecho/contenido, relación con proposición, verdad/falsedad, sentido, soporte/anclaje, ausencia de mapeo, negación, contradicción, autoridad y derivación | Revisión de fuentes; aprobación del dueño para semántica aún abierta | G1 deriva de análisis citado y contrato aprobado; sin imponer evaluador clásico ni añadir `UNKNOWN` como tercer valor por inferencia |
| DOC1 | diseño documental | Integrar adendas 14, actualizar 01/06/07/11/12/13/AGENTS/FAQ donde el contrato quedó atrás; incluir deuda del Board y catálogo de variables/toolchain | autoridad README | enlaces/tabla de autoridad claros, status separado de objetivo e historia; instrucciones reproducibles desde checkout limpio |
| T01 | diseño/evidencia | Manifest C01–C28 del superset Wittgenstein con required/deferred/excluded, fixtures y evidencia | independiente en backlog | mapping auditable y cobertura sin celdas implícitas |
| K6 | diseño + código | Digest contrato parser/perfil/normalización/selector/clase; categorías de drift distintas | Independiente; antes de parser default switch | fixtures de contrato cambiado/falta parser/cambio source/rebuild mismatch |
| K8 | diseño + código | Nombres cualificados por ruta y alias corto no ambiguo | coordinar y cerrar antes de congelar K2a | homónimos y rename cubiertos en include/CLI/links/export/adapters |
| C1 | diseño + código | Selfdoc: guarda de before-image al escribir y chequeo del grafo kgdb (`12 §1`) | Independiente en backlog | corpus/selfdoc, before-image y consistencia del grafo comprobados |
| F25 | diseño + código (gap conectado a C1) | Atomicidad de mutaciones CLI entre escritura de fuente y commit del store | Propuesta de tarea separada; fijar protocolo antes de implementar | fallos I/O inyectados, edición concurrente, recuperación sin estado fuente/store inconsistente |
| S1 | diseño + código | Cerrar divergencia parser tree-sitter Markdown vs native; definir criterio/default | K6 antes de switch; `04 §11.2` | corpus + propiedades, versión/pod reproducible y decisión de default |
| P1 | diseño + refactor | Definir API base/grafo; separar `kimun.graph.*`; regla nueva de rings; partir `surface/docs` | coordinar K2a/K3 | grafo depende de base; lint impide inversión; superficies conservan contratos hasta su versionado |
| M1 / spec 16 | diseño | Formalizar clase, perfil, selector, modelos de anclaje/generación, instancia/source/generated, herencia, errores, migración | Spec puede avanzar sin D0; implementación depende P1/K1 según backlog | aprobación de contrato, ejemplos ejecutables en fixtures, no ambigüedades de reemplazo/reclasificación |
| K2a | diseño + código | Merkle por ruta sobre trackeado, registro mínimo, plan fuera de CAS/caché | K8 en esquema; coordinar P1; K2b espera K1 | costo incremental por cambio; rebuild y cache delete reproducibles |
| K1 | diseño + código | ID por lugar/estructura según D0; hash como verificación; declaración de pérdida soporte | D0 | oracle nuevo, fixtures duplicado/movimiento/deletion, revisión de graph evidence |
| K2b | código | Quitar mmap por IDs internos y relaciones redundantes de documento | K1 + K2a | forma del store, verify/reachability, recuperación/rebuild con evidencia |
| K3 | diseño + código | Ingesta sin modelo con clase genérica/perfil por store | Backlog: —. Propuesta: contrato de perfil genérico; parser específico solo si el perfil lo exige. No asumir K2a/S1 como dependencias | include/docs ingest, roundtrip de cache, clasificación explícita |
| S2 | diseño + código | Anchors por rango de bytes/nodos CST, conversión inequívoca a unidad grafema NFC | Backlog: K1. S1/K6 solo si el formato de anchors o parser elegido lo requiere (propuesta técnica a probar) | drift/reconcile por leaf y offsets Unicode |
| M1-impl | código | Selector EDN, clases/herencia inmutables, anclaje y generation models | P1 + K1 + spec 16 | golden/property/negative; paridad v1 reclasificada por feature/bug |
| M2 | operación/fixture | Regenerar modelos y desk include bajo el contrato nuevo | M1 implementado | `bb desk` en store real, include check, revisión semántica de desk |
| K4 | código/performance | Packfiles por bloques para reducir coste de filesystem | K2a | benchmark real de bytes físicos/latencia, restore/GC compatible |
| K5 | código/operación | Índice de nombres y GC de objetos inalcanzables | K2a (coordinar K1/K2b) | GC no borra pin/head/cache viva; verificación posterior |
| G1 | diseño | Reescribir capa G tras leer paper, Matrix/wittgenstein y Tractatus completo; sentido, verdad y esquema contextual | Backlog: D0 + D-G + M1 + T01. D0: principio respondido, formalización K1 pendiente; D-G: respuesta parcial del dueño, representación restante pendiente | spec aprobado, análisis primario citado, casos con justificación hasta spans; no reutilizar spec15 como contrato |
| K7 | diseño + código | Licencias de inferencia/ruteo separadas de búsqueda/link visibility | G1 | prueba negativa de query cross-context sin promoción explícita |
| G2 | código | Consulta Datalog/contexto; Datalevin pod e in-process fallback según decisión 30 | G1 | backend parity, procedencia/why, limits/performance |
| G3 | código | Embeddings multilingües sobre anchors como índice derivado | G1 + K2a | modelo/versionado/licencia, evaluación dog/perro/hund, cache rebuild |
| C2 | código/producto | Cliente Python y HTTP graph UI routes | K2a + P1; interfaz versionada | package/wheels o decisión de solo subprocess; HTTP contract tests |
| PROD-SEC | diseño + código | Threat model para FS paths, `serve`, token/CORS, adapters, pods, datos/secretos; cubrir path traversal, symlinks, bind no-loopback, límite de cuerpo, timeout y roles | PROD-0 | revisión con pruebas negativas por vector; SBOM, provenance y licencias revisadas |
| PROD-OPS | diseño + código | Backup/restore, upgrade/rollback, corrupción, locks/fsync, diagnósticos/observability; definir soporte de disco lleno, lock stale, kill del proceso, pérdida de energía y NFS según entorno declarado | PROD-0 + K2 layout | runbooks ejecutados en entorno limpio; matriz de durabilidad probada y límites documentados |
| PROD-REL | release | CI corre lint/tests/oracle con pods pinados; matrices por plataforma, dos builds reproducibles, firma, checksums, channels y rollback | S1/pods, PROD-SEC | mismo `SHA256SUMS` en builds repetidos; bundle verificado en entorno limpio por plataforma declarada |
| PROD-PILOT | rollout | Pilot integral en copia del desk y corpus representativo opt-in; probar migración copy-only, rendimiento, recuperación y soporte | S/M/G integrado, PROD-0 | informe con límites de éxito definidos en PROD-0 (latencia/tamaño/errores/recuperación) y decisión de salida |
| CODE-SURFACE | diseño + código | Parser de código como superficie de modelos, además del adaptador actual de símbolos (`12 §1`, deuda §1) | M1/P1; definir formatos de lenguaje/perfil | al menos un flujo de código de punta a punta, anchor a spans/nodos y diagnóstico reproducible |
| G-INGEST | diseño + código | Cerrar protocolo `propositions` entre adaptadores, M y G (`11 §1`, `14 §11`, deuda de `12 §3`) | M1 + G1; coordinar P1/C2 | contrato versionado de mensajes, identidad/contexto/evidencia y pruebas de adaptador |
| G-LI | diseño | Declarar vocabulario admisible `L_i` por contexto; calcular `S_i` como índice derivado, no autoridad persistida (`14 §3–4, §8`) | G1 | casos de sentido, tipo e inferencia por contexto; ausencia no se interpreta como False |
| F2-ANCHOR | bug + diseño | Resolver anclas externas sin posición que hoy quedan `orphan` por el contrato de `anchor` (`02 §6.2`, `surface/docs.cljc`) | coordinar K1/K2a/K2b | fixtures de ancla externa intacta/cambiada/eliminada y verificación en store real |
| K2-PORTS | diseño + código | Auditar/adaptar `LazyMaps`, `ObjectCache`, `heads-memo` y `commit-tx!` al store por ruta | K2a/K2b | cierre de puertos/adapters sin dependencia invertida; recuperación y lecturas consistentes |
| CACHE-VERIFY | diseño + código | Definir si `stores verify` reconstruye/recalcula raíces Merkle de árboles `:cached?` | K2a + K6 | contrato explícito y fixtures cache presente/eliminada/corrupta |

## 3. Roadmap por gates

Los gates describen “qué debe estar diseñado antes”; no priorizan entre tareas paralelas.

### Gate A — Fijar objetivo completo y traducir decisiones a contratos

1. Definir PROD-0 para kimun completo (entornos, plataformas, concurrencia, escala/SLO, recuperación, soporte y retención), sin excluir G.
2. Registrar la aclaración de D0 —hash = estado, no identidad; estructura reparable— y cerrar el contrato de reconciliación de identidad semántica/ciclo de vida de K1 según `spec-final-candidato.md §3.3`.
3. Revisar el Tractatus completo y las fuentes obligatorias indicadas en `drafts/capa-g-dudas.md`; derivar de esa revisión la propuesta G1 sin traducir de antemano las categorías a campos de evaluación de base de datos, y consultar al dueño solo las decisiones semánticas que sigan abiertas.
4. Registrar decisiones en `05`/`14`; actualizar preguntas abiertas, contradicciones de autoridad y enlaces. No empezar K1 antes de fijar su tabla de identidad; no empezar G1 sin revisión primaria y contrato aprobado.

**Exit:** reconciliación semántica reparable y su tratamiento de ambigüedades tienen contrato; la semántica G está trazada a fuentes primarias y explica las relaciones entre hecho, proposición, verdad/falsedad, negación y ausencia de mapeo sin colapsarlas; el alcance operativo de producción es medible.

### Gate B — Convertir dirección en contratos verificables

1. DOC1 actualiza la capa de autoridad y marca texto vigente/implementado/superado/histórico. Corregir `06` (“check abre por replay”) y la tabla histórica Q13 de `14`.
2. Escribir spec 16 M1: perfil genérico, selector, clase, fuente/generado, múltiples generaciones, datos e interfaces.
3. Especificar include v2 y K8 conjuntamente, incluidas migración de v1 y alias.
4. Especificar K6, protocolo de parse y eventos de invalidez.
5. Especificar store objetivo K2a/K2b y opciones de migration/rebuild/rollback sin fijar una elegida por inferencia.
6. Definir atomicidad FS/store, y frontera de paquete graph/evaluator.
7. Establecer esquema CLI/HTTP versionado y soportabilidad del adapter protocol.

**Exit:** no quedan formatos/API/estados/errores con alternativas silenciosas; hay fixtures contractuales, trazabilidad a autoridad y compat table.

### Gate C — Base/store segura y direccionable

1. P1 define API limpia y lint de rings; separar `surface/docs` en responsabilidades base vs grafo.
2. Implementar K8/K2a layout por ruta con test de reconstrucción, rename, missing files, case, links.
3. Con el principio D0 registrado y el contrato de identidad/lifecycle de K1 cerrado, implementar K1/K2b y nuevo oráculo; verificar que IDs históricos/dedupe y procedencia tengan conversión definida.
4. Implementar K3 según perfil genérico y K6 antes de cambiar parser predeterminado.
5. Añadir K4/K5 tras pruebas de reachability, pins, cache y recovery.
6. Cerrar F25, incluir fallo de filesystem en diseño de commit y una estrategia de recuperación observable.

**Exit:** cache puede borrarse; store reconstruible/verificable; fuente y store convergen tras fallos recuperables; corrupción reporta accionable; límites de escala cumplen PROD-0.

### Gate D — S/M completas e integradas

1. Implementar S1 y S2 con la unidad de anchor fijada.
2. Implementar selector/clases y los modelos separados de anclaje/generación.
3. Definir y aplicar include v2; regenerar desk (M2) como source salvo evidencia de instancia durable.
4. Revisar todos los comandos de `06`, rutas `serve`, `:data`/schema, exit codes y migration; mantener solo compatibilidad documentada.
5. Actualizar promesas/tests/parity y ayudar a la documentación del usuario (install, backup, diagnostics).

**Exit:** instalar, include, ingest, query physical, editar/reingestar y recuperar desde backup sin rutas de migración implícitas; evidencia por hito archivada según `AGENTS.md`.

### Gate E — Grafo contextual G completo e integrado

1. Con G1 aprobado, decidir frontera de proceso y persistencia: protocolo Matrix/wittgenstein vs motor interno; no mezclar verdad, soporte, sentido y autoridad.
2. Implementar representación contextual, evidencia por arista, derivación y resolución explícita de conflicto conforme al modelo ontológico/semántico aprobado. No codificar como equivalentes hecho, proposición, valor de verdad, negación ni ausencia de mapeo.
3. Implementar licencia K7; la búsqueda física no autoriza inferencia/ruteo entre contextos.
4. Añadir G2 y G3, que forman parte del backlog completo; documentar evaluación del backend, licencias/modelo, calidad y reconstrucción del índice de embeddings.
5. Validar justificaciones desde respuesta hasta source span, casos ambiguos/conflictivos y aislamiento cross-context.

**Exit:** consultas deterministas/reproducibles con `why`, resultados etiquetados por contexto, sin autoridad implícita del actor/LLM y con evidencia verificable.

### Gate F — Preparación de producción y piloto del producto completo

1. Threat model y seguridad de `serve`, adapters/pods, paths, permisos y secretos.
2. CI por plataforma: construir/pinear pod si es necesario, verificar hashes de dependencias, correr lint/tests/oracle, smoke test de bundle completo.
3. Escribir runbooks para backup/restore, upgrade/rebuild, corrupción, lock, cache delete, versiones y rollback.
4. Hacer pilot del producto integrado en copia del desk y corpus representativo; no migrar stores de consumidores v1 por decisión 18.
5. Publicar versionado, changelog, soporte, checksum/signature, matriz probada y requisitos externos explícitos (Python/click/tree-sitter/etc.).

**Exit:** todos los gates del PROD-0 completo satisfechos, evidencia bajo `runs/subagents/`, bundle integral probado en entorno limpio y autorización humana de publicación según `08 §6`.

## 4. Definición de listo por tarea

Una tarea de código está **Ready** solo si: el requisito apunta a sección autoritativa; decisiones necesarias están cerradas; inputs/outputs/errores y compatibilidad están descritos; tests objetivos están diseñados; y los límites no incluidos están escritos.

Está **Done** solo si: implementación, fixture dorado, propiedades y negativos (cuando aplican), `bb lint`, `bb test`, paridad estricta, `bin/kimun include check` y `bb oracle` requeridos pasan; matrices de promises/parity se actualizan; el log de validación existe en `runs/subagents/<run>/validation.log`; toda corrida pesada usa `memcap` según `AGENTS.md`; la documentación de implementación queda sincronizada; se crea commit por tarea con trailer exigido por `AGENTS.md`.

Una tarea de diseño está **Done** solo si se puede entregar a una implementación sin decidir formato, semántica, error handling, persistencia o seguridad durante el coding; si necesita una decisión del dueño, queda como propuesta sin marcar cerrada.

## 5. Dependencias del backlog y ajustes propuestos

- Mantener exactamente la ausencia de prioridades. Proponer una arista `K8 -> K2a` o declarar K8 como input requerido de diseño de K2a; hoy `12` solo dice “alinear con K2a”.
- K6 debe ser prerequisito para cualquier cambio de parser que altere interpretación/caché; backlog no registra explícitamente `K6 -> S1`.
- K3 no depende textualmente de S1. Su prerequisito de diseño es decidir perfil/clase genérica; su prerequisito técnico depende del parser elegido. Añadir esa condición sin fijar tree-sitter por anticipado.
- Spec M1 debe producirse sin esperar P1; su implementación conserva los prerequisitos P1/K1 escritos en `12`.
- Separar F25 (atomicidad source-store para mutaciones normales) de la guarda selfdoc C1 o ampliar C1 con alcance y responsable; hoy la descripción de C1 no cubre de forma clara todas las mutaciones.
- Mantener G1 bloqueado por D0+D-G+M1+T01; registrar como diseño ausente la frontera entre wittgenstein y `kimun.graph` sin bautizarla decisión formal hasta que el dueño lo acepte.

## 6. Qué no debe afirmarse todavía

- “Kimun está listo para producción” basado en la suite histórica o en tener jar/release scripts.
- “D0 está completamente especificada”: el dueño aclaró que hash no es identidad, pero hay que incorporar el principio y cerrar ciclo de vida/IDs por capa antes de K1.
- “G tiene un modelo final de verdad”: falta terminar la revisión del Tractatus completo y registrar el contrato G acordado.
- “El default de tree-sitter es seguro”: diverge en el corpus libre y no hay contrato digest K6 implementado según la dirección.
- “Todos los stores se migran con upgrade” o “solo habrá rebuild”: decisión de formato futuro ausente.
- “La CLI/API será compatible”: no hay schema version en docs ni una matriz de consumidores kimun desplegados.
- “El proceso de escritura es atómico de extremo a extremo”: commit store y escritura del archivo son efectos diferentes.

## Referencias

`docs/v2/README.md`; `00-nucleo.md`; `02-sustrato-computacional.md`; `03-estandares-de-codigo.md`; `04-superficie-markdown.md`; `05-estado.md`; `06-superficies-y-cli.md`; `08-distribucion.md`; `10-escala.md`; `11-adaptadores.md`; `12-ecosistema-y-pendientes.md`; `13-include.md`; `14-juego-del-lenguaje.md`; `drafts/preguntas-abiertas.md`; `drafts/capa-g-dudas.md`; `AGENTS.md`; concilio `v2-review/`.
