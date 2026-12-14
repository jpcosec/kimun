# Diagnóstico de madurez, bugs y pendientes — kimun

Fecha: 2026-10-13. Alcance: lectura de dirección, estado, código de kernel/CLI y evidencia de auditorías guardada. No se modificó producto ni se ejecutaron suites. Revisión colaborativa en runs/research/2026-10-13/concilio/.

## Evaluación de madurez

**Alpha funcional avanzada del kernel y CLI; aún no está listo para adopción amplia/producción como producto semántico.** Confianza alta: el alcance y los bloqueos están explícitos en docs/v2/05-estado.md, docs/faq.md y docs/v2/12-ecosistema-y-pendientes.md.

- **Núcleo técnico: fuerte.** Kernel Clojure/Babashka, formatos de store 2–4, CLI amplia, parser Markdown, migración, adapters, diagnóstico y bundle. Evidencia registrada: 890 tests / 9.584 aserciones, 109 namespaces, oracle independiente 9/9 y benchmarks con 1.551 documentos (docs/v2/05-estado.md:13-49,53-70; docs/v2/tests/promises.md). Es evidencia del slice implementado, no evidencia operacional completa.
- **Alcance del producto: parcial.** Evaluador anclado, derivados, cliente Python y motores semánticos siguen sin implementar (docs/v2/05-estado.md:48-49; docs/faq.md:10-16).
- **Identidad/store: bloqueador de arquitectura.** D0 (identidad estructural/semántica y papel del hash) sigue abierto; 14 §21 indica no cambiar código que dependa de esa decisión. K2a/K2b también rediseñan partes centrales del formato 4 (docs/v2/12-ecosistema-y-pendientes.md:21-24; docs/v2/14-juego-del-lenguaje.md:489-519).
- **Integración externa: baja.** El inventario declara que kimun no tiene consumidores en código; consumidores existentes siguen con sldb v1 (docs/v2/12-ecosistema-y-pendientes.md:69-102; docs/v2/05-estado.md, decisión 18). Cliente Python pendiente (docs/v2/08-distribucion.md:151-156).
- **Operación/gobierno: buenos controles, documentación rezagada.** Hay anillos, gates, oracle, CI/release y evidencia reproducible. El estado y HEAD local son del 2026-10-09 y hay discrepancias entre FAQ, Board y CLI.

Madurez estimada: alta para prototipo de kernel de investigación; media como herramienta local de usuario; baja como producto semántico integrado y desplegado.

## Bugs y discrepancias verificables

### Comportamientos confirmados por evidencia guardada

1. **Identidad contextual no es invariante.** El kernel acepta términos sin contexto; probe guardado muestra :same-id true para el mismo nombre/idioma (runs/subagents/2026-10-09-wittgenstein-superset/probe-kimun.log). Choca con P2 (docs/v2/14-juego-del-lenguaje.md:32-34). Fuente de código: src/kimun/kernel/node.cljc; análisis F02 en docs/reviews/wittgenstein-superset/reviews/02-findings.md:13-17. Es un problema de contrato/diseño bloqueado por D0.
2. **Proposiciones recursivas declaradas no se admiten.** Probe guardado da :nested-proposition, accepted false, error :node/invalid (mismo log). Fuente: src/kimun/kernel/node.cljc; F03 en docs/reviews/wittgenstein-superset/reviews/02-findings.md:19-23. Requiere acordar una forma recursiva validable; no es un arreglo aislado.
3. **Sucesión de nodo compartido afecta referencias en todas las ocurrencias.** Probe :replace-shared-node muestra que reemplazar una ocurrencia crea una referencia al sucesor aunque otra ocurrencia siga viva (runs/subagents/2026-10-09-wittgenstein-superset/probe-kimun.log; F07 en docs/reviews/wittgenstein-superset/reviews/02-findings.md:45-49; src/kimun/kernel/revision.cljc). Comportamiento reproducido cuya semántica depende de D0.
4. **Commit de store y escritura del source no son una transacción.** fields/mutation, docs/create y docs/update-typed comitean y luego hacen spit; un fallo de filesystem deja commit persistido y warning (src/kimun/cli/commands/fields.cljc:181-187; src/kimun/cli/commands/docs.cljc:248-254,309-314). La carrera/crash no se reprodujo aquí; C1/F25 ya lo registra como riesgo (docs/v2/12-ecosistema-y-pendientes.md:36,46-47; docs/reviews/wittgenstein-superset/reviews/02-findings.md:157-161).
5. **Formato 4 no fija el contrato completo de reconstrucción.** La caché usa versión global "1" y el árbol se recompone con el parser actual; gramática, perfil, normalización y selector no están registrados como digest. Puede cambiar la raíz con la misma fuente tras un cambio de parser. K6 y F08 ya lo documentan (docs/v2/12-ecosistema-y-pendientes.md:39; docs/reviews/wittgenstein-superset/reviews/02-findings.md:51-61; src/kimun/host/store_cache.cljc; src/kimun/surface/docs.cljc). Riesgo confirmado por lectura; no se reprodujo una actualización de parser.

### Errores de documentación comprobados

1. **FAQ del desk está desactualizada.** docs/faq.md:26-28 dice que include build usa desk/models/*.edn. kimun.include.edn declara models/documents vacíos y explica que esos modelos se retiraron; M2 es regenerarlos después (docs/v2/12:30). El build actual es intencionalmente vacío.
2. **Replay de stores check está mal documentado.** docs/v2/06-superficies-y-cli.md:82 y el docstring de src/kimun/cli/commands/stores.cljc:64-75 afirman replay. El código hace open! y store/verify (stores.cljc:77-79; diagnose :53); en formatos 2–4 open no replaya (src/kimun/kernel/store.cljc:33-40,372-403). stores verify ejecuta verify-full/replay (stores.cljc:210-220). docs/v2/10-escala.md:141-157 describe correctamente la diferencia. Impacto: quien espera que check valide líneas intermedias del log puede usar el comando incorrecto.
3. **Board legado se contradice internamente y con el backlog.** desk/tasks/Board.md marca node-host parity active, pero explica que fue diferido/no es trabajo activo. El backlog actual está en docs/v2/12:63 y se describe como manual/no editable por CLI.

### Riesgos y límites conocidos, no bugs confirmados

- Si se elimina o modifica el source, borrar la caché no permite reconstruir necesariamente la revisión textual histórica (F09, docs/reviews/wittgenstein-superset/reviews/02-findings.md:57-61). Hay que hacer explícita la garantía temporal.
- Nombres de archivos iguales por stem colisionan en include (a/README.md y b/README.md); K8 lo reconoce como limitación y propone identidad cualificada por ruta (docs/v2/12:41). La colisión explícita no es por sí sola un bug no manejado.
- La relación de tags/stores enlazados con autorización contextual de inferencias requiere diseño; K7 depende de G1 (docs/v2/12:40).
- Contrato de status de aristas mezcla valores distintos entre specs; decisiones 24/31 están en revisión. No inferir que “derived” significa verdadero (docs/reviews/wittgenstein-superset/reviews/02-findings.md:25-35).

## Pendientes vigentes

La autoridad operativa es docs/v2/12-ecosistema-y-pendientes.md:19-47; allí no se asignan prioridades.

- **Bloqueadores del dueño:** D0 identidad y D-G verdad/sentido. D0 detiene K1, K2b, S2 y G1–G3 (12:21-24,32-35; docs/v2/drafts/preguntas-abiertas.md).
- **Store/base:** K2a Merkle por ruta y plan fuera del CAS; K3 clase genérica para docs sin modelo; K4 packfiles; K5 índice de nombres/GC; K2b después de K1/K2a (12:23-27).
- **Modelos/parser:** M1 spec 16 (modelos de anclaje/generación); M2 desk después de M1; S1 cerrar divergencia de parser (~3% en Markdown libre); S2 anclas de CST depende de K1 (12:29-32,51-57).
- **Grafo/ecosistema:** P1 separar kimun.graph; G1 rediseño contextual de G; G2 Datalog; G3 embeddings; K7 licencia de inferencia; C2 cliente Python/rutas de UI (12:28,33-40).
- **Integración/calidad:** T01 manifest de capacidades; C1 atomicidad del source; K6 digest de parser/selector; K8 nombres cualificados; DOC1 reescribir 14 e integrar adendas (12:36-42).
- **Otros límites enumerados:** perfil Markdown incompleto, parseo de código como superficie de modelos y Board manual (12:49-67).

## Orden sugerido por dependencias

1. Resolver D0 y D-G con el dueño; no empezar cambios de K1/K2b/S2/G1 dependientes.
2. Avanzar T01, DOC1 y diseños independientes K2a/K3/P1/K6/K8 conforme al grafo de 12 §1.
3. Cerrar C1 con pruebas de fallo de filesystem, before-image y edición concurrente antes de depender de escrituras source críticas.
4. Después de P1/M1, regenerar desk (M2) y avanzar G con fixtures contextuales.
5. No usar paridad con v1 como criterio de cierre del producto semántico; solo cubre el slice portado (docs/v2/tests/parity-v1.md; docs/faq.md).

## Límites

No es auditoría exhaustiva ni revisión de seguridad. Cifras de tests/rendimiento son evidencia fechada el 2026-10-09; no se repitieron. No se ejecutaron bb lint, bb test, bb oracle, benchmarks, include build ni pruebas de fallo. Los comportamientos se llaman reproducidos solo cuando hay probe/log guardado; el resto se etiqueta como lectura o riesgo.


## Hallazgos adicionales del concilio (Pi; revisión de código)

Se incorporan a la clasificación anterior después de contrastar el informe runs/research/2026-10-13/concilio/pi-bugs.md con los contratos y las rutas de código. No se ejecutaron probes nuevos en este pase.

6. **El sample del anchor externo no cumple el contrato.** docs/v2/02-sustrato-computacional.md:98 exige los primeros 200 grafemas NFC; src/kimun/surface/docs.cljc:76-78 usa subs(text, 0, min(80, count(text))), sin NFC ni segmentación de grafemas. Impacta el contenido y el id del nodo external y la reconciliación por similitud. Confirmación por lectura directa; falta un test que cubra texto largo y grafemas compuestos.
7. **Las referencias al archivo quedan orphan según el resolver actual.** La surface crea :sign/:external y edge reference desde la raíz, pero no coloca el external en un árbol (src/kimun/surface/docs.cljc:342-368; docstring declara que no hay ownership). El resolver trata todo :sign que no sea :span como resuelto solo si tiene placements (src/kimun/kernel/anchor.cljc:69-84), mientras docs/v2/02 §6.2 define la regla por posición. Esto apunta a que cada referencia de archivo de un documento by-reference queda orphan y puede entrar a reconciliación; verificar con un caso de surface/store. La solución correcta está abierta: colocar el nodo, especializar la regla o revisar el contrato, teniendo en cuenta D0.
8. **docs update no puede migrar un documento superseded sin archivo.** En src/kimun/cli/commands/docs.cljc:300-308, el binding stored llama read-file! antes de calcular migrate? y read-file! arroja docs/no-file si el path falta (líneas 76-80). Eso impide que la rama migrate? use el source/payload guardado (líneas 302-306). El camino de migración existe; falta tratar el archivo ausente como input nil. Confirmación por evaluación del orden; hace falta test CLI del caso con archivo borrado.
9. **Deuda de escala en docs list.** edges-by-from materializa y ordena todo el conjunto activo de aristas (src/kimun/surface/docs.cljc:81-85), llamado por lectura de documentos. Está documentado como una pasada y no es bug funcional; medir coste con stores grandes antes de optimizar.

Pi no encontró defectos en canonicalización, validación de nodos/aristas, CAS, mmap ni heads; esto reduce el área de riesgo, pero no reemplaza la suite vigente. El intercambio cruzado inicial y las preguntas para los demás agentes están en runs/research/2026-10-13/concilio/discusion.md.


## Hallazgos adicionales del concilio (Claude; contrastados)

1. **Evidencia local de la última suite no alcanza la cifra que 05 publica.** docs/v2/05-estado.md:62-64 dice 890 tests / 9.584 aserciones. Los logs versionados revisados por Claude terminan en 889/9.570 (runs/2026-10-09-F4/validation.log) y 888/9.577 (runs/subagents/S1c-2026-10-09/test.txt); la corrida 890 aparece en CI, pero no hay log equivalente bajo runs/. La suite puede haber pasado; el problema es trazabilidad local frente a AGENTS.md y el closeout exigido.
2. **CI no construye el pod tree-sitter.** .github/workflows/ci.yml:20-31 corre lint, test, oracle, jar y bundle; bb test puede saltarse los tests del pod cuando no está construido. La distribución del parser depende de bb pod/cargo (docs/v2/08-distribucion.md:59). Esto deja fuera del gate de CI una parte del runtime multimodal.
3. **El pin del pod está sin digest.** release.edn:27-47 tiene sha256 nil para todas las plataformas. scripts/release.clj:141-158 solo verifica el digest si existe y puede generar bundle sin pod con warning. No hay publicación/tag confirmado en el estado local del repo según el barrido de Claude. Clasificación: pipeline existe pero no está acreditado como camino de distribución reproducible; no se probó un release.
4. **AGENTS enumera D0 como la única pregunta abierta, pero D-G también está abierta.** AGENTS.md:22-24 dice “today: D0”; docs/v2/drafts/preguntas-abiertas.md incluye D0 y D-G, y 00-nucleo/12 describen ambas. Esto puede hacer que un worker ignore el bloqueo de G1.
5. **README aún dice que desk/models está en el layout.** README.md:66 lista atoms, tasks, models y rituals; el directorio de modelos fue retirado según kimun.include.edn y docs/archive/desk/README.md. Relacionado con FAQ:26-28.
6. **El inventario de toolchain y Python está desfasado.** docs/v2/08-distribucion.md:45-46 dice “dependencias externas: ninguna” y “Python solo” para el oráculo; pero python/README.md:3-5,16-22 describe exportador Python y adapters fuera de proceso (click requiere paquete opcional, README:22), y 08:59 declara cargo/bb pod. El runtime principal puede seguir embebido; la tabla omite dependencias de build/adapters.
7. **La referencia al cliente Python en python/README está rota como referencia, aunque el estado se entiende.** python/README.md:28-30 dice que from kimun import Client es un snippet de 06 §6; 06 §6:330 solo indica que el cliente no existe, sin ese snippet.
8. **El Board es incompleto frente a tasks actuales.** Hay 15 archivos task en desk/tasks, 7 en la lista de desk/tasks/Board.md; ocho tareas de store/identity/G/modelos/selfdoc que corresponden a nodos de 12 §1 no están enrutadas ahí. Dado que el Board es explícitamente legado, es un riesgo de descubrimiento, no una contradicción de autoridad. Además, el README/AGENTS lleva al Board antes que el inventario de dependencias.

Corrección al informe Claude: una mención anterior de que docs/archive/raw/source estaba vacío es falsa; los tres archivos citados por docs/v2/01 sí existen. No se considera hallazgo. El informe de madurez está en runs/research/2026-10-13/concilio/claude-madurez.md; discusión colaborativa, en concilio/discusion.md.


## Riesgos adicionales del grafo de pendientes (Agy; son propuestas de dependencia)

La revisión de backlog de Agy está en runs/research/2026-10-13/concilio/agy-pendientes.md. Sus H1–H9 son deducciones de arquitectura y alcance, no nueve bugs reproducidos. Los puntos que conviene decidir antes de asignar trabajo son:

- **Coordinar K2a con K8/D0/K2b.** Un Merkle por ruta necesita identidad estable por ruta y podría crear un formato híbrido si se implementa antes de retirar estructuras que K2b quiere eliminar. Propuesta: acordar conjuntamente el esquema antes de ejecutar estas tareas en paralelo (12:21-24,39-47).
- **Verificar precondiciones de K3.** La clase genérica por perfil depende de definir el perfil de store/modelos (M1) y de qué parser la produce; si el parser por defecto va a cambiar con S1, K6 debería registrar el contrato primero (12:25,29-32,39; Agy H2/H4).
- **Ampliar el alcance de C1/F25.** El problema de atomicidad afecta escrituras de campos y documentos, no solo selfdoc. El backlog ya lo menciona como nota, pero no como tarea separada con alcance de CLI completo (12:36,46-47; Agy H3).
- **Descomponer el punto de conflicto de P1.** src/kimun/surface/docs.cljc combina cache/resolución, source y documentos tipados/modelos; P1 ya pide coordinar ese namespace, lo que puede convertirlo en cuello de botella (12:28; Agy H5).
- **Aclarar la frontera de G.** El backlog describe tanto wittgenstein Python como un futuro adaptador, y hay spike Datalog in-process; definir motor/protocolo hace el alcance de G1 ejecutable (12:33-35; Agy H7).
- **Tratar F2 dentro del diseño de store.** Un arreglo local del anchor externo podría ser transitorio si K2a/K2b eliminan la arista actual; decidir la semántica de :external para el registro nuevo (Agy H9).

Estas son sugerencias para mejorar el grafo de dependencias, no cambios realizados al backlog.
