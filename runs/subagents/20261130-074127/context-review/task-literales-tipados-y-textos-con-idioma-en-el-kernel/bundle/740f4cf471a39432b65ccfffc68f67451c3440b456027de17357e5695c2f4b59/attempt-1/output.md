REFORMULACION
El nodo `task.code` encarga implementar literales tipados XSD y textos con idioma en el kernel, manteniendo los escalares actuales y sus ids. Propósito: cubrir la pieza semántica ya aprobada para fechas, duraciones, decimales y textos con idioma. Resultado: literales `{:literal ... :datatype "xsd:..."}` y `{:literal ... :lang "..."}` reconocidos como `:literal`, leídos mediante `#xsd/<tipo>`, `#lang/<etiqueta>` y `#inst`, validados, persistidos en `kernel.graph.db` y Datalevin, consultables por Datalog y mostrados con tipo. Repo: worktree `/home/jp/proyectos/kimun-literales`, rama `feat/literales`, desde `main`. Límites: fuera términos anónimos, colecciones, IRI por contexto, vocabularios, QUDT y comparación por valor. Es un nodo ejecutable, no un agregado.

AMBIGUEDADES
1. «como A cuando hoy se admite un literal»: no enumera qué posiciones A admiten literal hoy; obligaría a inventariar el código o inventar la lista.
2. «el error graph/bad-literal con el tipo y la forma»: no fija claves, `ex-data` ni mensaje; obligaría a inventar el contrato de error.
3. «las operaciones del SDK y las respuestas que hoy muestran un literal»: no identifica operaciones ni respuestas concretas; obligaría a inventar el inventario.
4. «#inst "..." se lee como xsd:dateTime con su forma lexica ISO»: no define zona, precisión ni normalización del reader; obligaría a inventar la forma léxica exacta.
5. «etiqueta BCP 47»: no dice si se valida ni qué ocurre con una etiqueta inválida; obligaría a inventar validación y error.
6. «el mapa cae en el subconjunto EDN que canon ya imprime»: no especifica orden ni representación canónica de claves; obligaría a inventar si canon no lo cubre.

DRY-RUN
Lecturas hipotéticas: TaskDoc, `docs/v2/drafts/diseno-modelo-semantico-del-grafo.md`, `decisiones-pendientes.md`, `kimun.kernel.graph.types`, `kimun.kernel.query.datalog`, `lib.session`, `lib.declare`, esquema Datalevin, canon, fixtures y pruebas. Cambios previstos: nuevo `kimun.kernel.graph.literal`; ampliar node-kind, lector, esquema y Datalog; actualizar salidas, fixtures y docs. Dependencias: worktree/rama, comandos `bb`/`bin/kimun` con `flock`, y `REPORT.md` del coordinador. Validaciones futuras: `bb test`, `bb oracle`, `include check`, `declare anchors`, pytest/vitest/build/playwright. No se ejecuta nada.

FUTURO
El ejecutor produce evidencia en `runs/subagents/2026-11-30-task-literales-tipados/`; el coordinador escribe `REPORT.md`; un humano decide aceptación/merge y, si corresponde, el Board enruta el siguiente ritual.
