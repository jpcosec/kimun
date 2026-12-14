# Qué cambia en kimun según `docs/v2` y cómo abordarlo

Revisión de diseño e impacto, contrastada con el código presente en `src/kimun/` y el estado escrito en `docs/v2/05-estado.md`. No se ejecutaron suites ni se modificó código. El corpus mezcla contrato objetivo, decisiones confirmadas, preguntas abiertas, estado implementado y material histórico; la tabla de autoridad de `docs/v2/README.md` y el recuadro “cómo leer” de `14-juego-del-lenguaje.md` son esenciales para no confundirlos.

## Lectura ejecutiva

La dirección reciente transforma kimun desde un motor de persistencia content-addressed que indexa árboles de documentos/modelos, hacia una base que conserva anchors y hashes del ambiente, calcula estructura como caché verificable, y pone modelos/clases/hechos en un paquete de grafo separado. Las superficies de CLI, Markdown, búsqueda e include que existen hoy son un punto de partida útil; no representan todavía ese modelo final.

El cambio de mayor riesgo es identidad: el kernel actual identifica cada nodo con el hash de su contenido (`src/kimun/kernel/node.cljc`, `kernel/edge.cljc`, `kernel/tree.cljc`, `kernel/revision.cljc`). La dirección de `14 §21` dice que el hash debe detectar mutación y que la identidad es una posición estructural para S y contextual/semántica para M/G. D0 deja abierta la adopción global y su diseño concreto. Por eso no es seguro implementar cambios de identidad, anclas por rango ni partes de G como si la decisión ya estuviese cerrada.

La migración puede tratarse como retrack/rebuild y no como compatibilidad con despliegues, porque `05 §3`, decisión 18 declara que kimun no está desplegado ni tiene consumidores de código y sus stores pueden regenerarse. Aun así, los contratos de formato, diagnósticos y reingesta deben cambiar de forma explícita y verificable.

## Qué existe hoy y qué cambia

| Área | Código/estado actual | Dirección objetivo / delta |
|---|---|---|
| Kernel e identidad | Objetos `:class/:kind/:content` con `id = H(canonical-bytes(...))`; aristas por esos IDs. Hay árboles por posición, revisiones, sucesión, evidencia, anclajes y reconciliación. | Mantener detección de mutaciones pero añadir identidad por lugar/contexto (o decidir otra convivencia con CAS). D0 revisa ids, aristas/enlaces, revisiones y oráculo canónico; es un cambio transversal, no un cambio de algoritmo hash aislado. Ver `02 §2, §3, §6`, `14 §21`, `drafts/preguntas-abiertas.md`. |
| Persistencia | Formato 4 saca árboles/bloques de documentos con archivo a `cache/`, pero las revisiones siguen usando mmaps por IDs, planes resueltos en CAS y relaciones por documento; el árbol se recompone y valida contra raíz. | K2a reorienta store estable a Merkle por ruta de lo trackeado y elimina o mueve el plan fuera de CAS. K2b retira mmap ordenado por IDs y aristas redundantes. K4 packfiles y K5 nombres/GC se apoyan en el nuevo layout. Ver `10 §11`, `14 §19–20`, `12 §1`. |
| Documento y modelos | `surface/docs.cljc` opera documentos con/ sin modelos; modelos EDN opacos, template con extract/render, contrato recordado en evidencia; el desk hoy no declara modelos/documentos. | Cada documento es instancia de clase: genérica por perfil o gobernada. Separar modelo de anclaje (qué estructura entra) del de generación (qué texto se produce), herencia de clases, datos de instancia y selectors sobre estructura. M1 debe especificar estas semánticas; después implementar y regenerar desk (M2). `07` documenta principalmente el modelo viejo y se declara superado por `14 §18`. |
| Markdown / parseo | Perfil cerrado SLDB-MD, parser nativo más vista optativa tree-sitter; paridad de corpus/desk 1099/1099, divergencia aproximada del 3% en Markdown libre impide cambiar default. | Cerrar divergencias (S1), después anchors de nodos/rangos de CST (S2), condicionado a K1/D0. Preservar perfil cerrado y opacos; tree-sitter no significa aceptar CommonMark entero. Ver `04 §11`, `12 §1`. |
| Grafo / G | Hay vistas de grafo, aristas semánticas, tags y exports; M/G existen como formas de datos, no como evaluación contextual completa. | P1 separa `kimun.graph.*` del store/kernel y establece anillos; luego M/G evolucionan como paquete aparte. G requiere definir verdad × sentido y licencias/ruteo contextual. D-G sigue abierto; G1 también depende de D0, M1 y T01; G2 Datalog y G3 embeddings van después. No confundir el grafo derivado actual con la capa G prevista. |
| Include, adaptadores, interfaces | `include` arma un store desde configuración; adaptadores protocolo 1 transforman código en documentos; CLI y `serve` exponen varias superficies. No hay cliente Python kimun desplegado. | Include debe declarar clases genéricas además de modelos y soportar nueva noción de trackeado. Adaptadores deben producir estructuras/anchors coherentes con M1 y la identidad. C1 agrega protección before-image para escritura de sources; C2 cliente Python/rutas HTTP depende de K2a y P1. La superficie crece después del contrato, no lo determina. |
| Distribución | Toolchain bb, jar, bundle/release están descritos en `08`; consumidor kimun en código: ninguno según `12 §2`. | La topología empaquetada existe, pero adopción e integraciones (cliente Python, graph UI, migración de consumidores v1) son trabajo separado. v1 sigue v1 según decisión 18. No tratar el hecho de tener `bb release` como evidencia de producto desplegado. |

## Secuencia recomendada por dependencias

No son prioridades de producto; es un orden de diseño/implementación para evitar rehacer interfaces. El grafo normativo está en `12 §1`; las precisiones debajo describen gates y coordinación.

1. **Resolver o cercar decisiones de dueño.** D0 debe precisar identidad global, IDs estructurales/semánticos, ocurrencias, referencias y transición de datos; D-G debe separar soporte/anclaje, verdad y sentido. Hasta entonces se pueden documentar, diseñar pruebas y trabajar módulos declarados independientes, pero no modificar contratos que dependan de esos ejes. Las respuestas parciales en `fuentes-identidad.md` no cierran D0.
2. **Preparar contratos y cimientos independientes en paralelo.** T01 completa el manifest de capacidades; K6 define digest del contrato parser/selector y estados `source-changed`/`contract-changed`/`parser-unavailable`/`rebuild-mismatch`; K8 elimina colisiones de nombres por rutas cualificadas; DOC1 hace explícito qué sección es objetivo/implementación/historia. Coordinar K8 con K2a. Acordar la frontera `surface.docs` con P1 para evitar que dos trabajos editen el mismo punto de composición.
3. **Diseñar store estable (K2a), genéricos (K3) y partición P1.** K2a fija identidad de rutas/hojas y proyección trackeada antes de rediseñar formato; K3 registra documentos sin modelo mediante clase genérica del perfil. P1 mueve modelos, edges semánticas y graph/G a `kimun.graph.*` con lint de anillos. La secuencia tiene dependencias sin declarar en la tabla actual: M1 requiere la API de P1; K3 afecta include/docs; ambas interfaces deben acordarse con K2a.
4. **Cerrar modelo de superficie.** Especificar M1/spec16 (selectors, clase/genérico, anclaje versus generación, herencia y fuentes/generados). En paralelo S1 puede cerrar las clases de divergencia del parser; ejecutar S2 solo tras resolver D0 y el diseño de anchors. Después M2 regenera los modelos del desk y valida la nueva forma de `kimun.include.edn`.
5. **Completar store y robustez.** K2b depende explícitamente de K1 y K2a; K4 y K5 dependen de K2a. Integrar migración/rebuild, atomicidad/source before-image (C1) y comprobación de include. Sin kimun desplegado, un rebuild puede ser la ruta de transición, siempre guardando mapping/evidencia suficiente para revisar el cambio.
6. **Construir G y consumidores.** G1 solo luego de fuentes del dueño, D0/D-G, M1 y T01. G2 consulta Datalog después de G1; G3 embeddings después de G1+K2a. K7 (autorización/ruteo) cuelga de G1. C2 cliente Python/UI depende de K2a y P1. Distribución/release se usa para probar una capacidad concreta, no como sustituto de estas dependencias.

## Riesgos y comprobaciones de diseño

- **Cambio de identidad contamina todo el esquema.** Impacta ids de nodo/arista/revisión, edge evidence, referencias, hashing canónico, datos históricos, paths de árboles y `bb oracle`. La propia `12` reserva el cambio de `bb oracle` a K1. Primero especificar casos de identidad y sucesión: duplicados idénticos en posiciones distintas, mismo hecho de fuentes distintas, mutación versus borrado, referencias colgantes y reanclaje.
- **Store base y grafo no pueden tener acoplamiento circular.** `03 §1` exige que kernel sea puro y que ring 3 consuma rings 0–2; P1 debe especificar qué API exporta la base y qué autoridad conserva el grafo. `surface.docs` es zona de coordinación nombrada en el backlog.
- **Caché necesita contratos invalidables.** Hoy `host/store_cache.cljc` deriva clave de fingerprint, clase y versión global del parser. K6 propone digest compuesto del perfil, gramática, normalizador, selector y clase. Sin ello, una caché podría parecer válida al cambiar parser o selector.
- **Nombres cortos no son identificadores estables.** Include documenta tallo de archivo como nombre y conflicto global; K8 propone nombres por ruta y alias cortos. Hay que diseñar primero resolución, referencias cruzadas, stores enlazados, export y CLI.
- **No confundir “todo el texto es AST” con “todo el texto persiste”.** La decisión vigente de `14 §18–20` persiste/hashea solo proyección trackeada y trata estructura como caché. Una solución que guarde todo el AST en store estable reintroduce el costo que el formato 4 quiso evitar.
- **La paridad v1 es regresión de features, no autoridad arquitectónica.** Decisión 18 conserva v1 congelada; bugs y round-trip forzado de templates no son objetivos. A la vez, el invariante de paridad y los tests de `03 §5` deben actualizarse con contratos deliberadamente cambiados, no simplemente retirarse.
- **Atomicidad entre store y archivo.** En el contrato actual, docs escribe el archivo después del commit; una caída puede dejar grafo/store y source desfasados. C1/f25 y la frontera de efectos tienen que definir before-image/rollback/recovery observable.

## Desajustes documentales que afectan la ejecución

1. `06 §2` describe `stores check` como apertura por replay; `05 §1` y `10 §6` dicen que formato 4 abre desde heads sin replay. Usar la descripción de `10` para el backend actual y corregir `06` en DOC1.
2. `13` aún expresa `:documents` con `:model` obligatorio; `14 §18` y `10 §11` dicen que se admiten documentos genéricos (`generic/<ext>`), y `12` registra K3 pendiente. La gramática de include todavía no describe el objetivo genérico.
3. `14` contiene adendas que revisan a `01`, `07`, `11` y `12`; `README` establece expresamente esa prioridad. Hay que mantener marcado el texto superado de `07`, el framing de P12/G en `14 §1`, y los antiguos supuestos de árbol completo/autoridad única.
4. `14 §5` y §7 fijan un estado de verdad/status que el propio documento marca en revisión por D-G. El núcleo `00` ya evita decidir ese punto; `05` decisiones 24 y 31 también están marcadas en revisión. No implementar el `proposed`/TRUE/FALSE como autoridad final hasta resolverlo.
5. `AGENTS.md` del repo menciona D0 como decisión abierta, mientras `docs/v2/00` y `drafts/preguntas-abiertas.md` registran D0 **y D-G**. Los briefings de trabajo deberían nombrar ambos gates.
6. `05` cifra suite 890/9.584 con corrida del 2026-10-09, pero el diagnóstico previo no encontró un log local que respalde esa última cifra. El presente análisis no vuelve a ejecutar suite; antes de afirmar estado actual debe archivarse evidencia según `AGENTS.md`.

## Qué contaría como plan listo para ejecutar

Antes de tocar el kernel: decisión D0 asentada en `05`/`14`; diseño de IDs con ejemplos y fixtures; esquema de store estable con procedimiento de rebuild y diagnóstico; frontera base/grafo y nuevas reglas de anillos; protocolo versionado para parser/selector; y tabla de compatibilidad de CLI/include/nombres. Antes de reanudar G: D-G decidido, fuentes revisadas y spec nuevo, no reutilizar directamente spec 15 archivado. Para cada hito, `03` requiere fixture dorado, propiedades, negativos y trazabilidad promesa→test; el cierre requiere evidencia en `runs/subagents/` y commit conforme `AGENTS.md`.

## Fuentes

- Autoridad y orden: `docs/v2/README.md`.
- Núcleo: `docs/v2/00-nucleo.md`.
- Contrato técnico: `docs/v2/01-orden-filosofico.md`, `02-sustrato-computacional.md`, `03-estandares-de-codigo.md`, `04-superficie-markdown.md`.
- Estado, superficies e implementación prevista: `docs/v2/05-estado.md`, `06-superficies-y-cli.md`, `07-modelos-como-nodos.md`, `08-distribucion.md`, `10-escala.md`, `11-adaptadores.md`, `13-include.md`.
- Revisión de principios y pendientes: `docs/v2/14-juego-del-lenguaje.md`, `12-ecosistema-y-pendientes.md`, `drafts/preguntas-abiertas.md`, `drafts/sesion-2026-10-08-09.md`, `drafts/fuentes-identidad.md`, `drafts/capa-g-dudas.md`.
