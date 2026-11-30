## REFORMULACION

Encargo: en un worktree `/home/jp/proyectos/kimun-kernel`, rama `feat/kernel-modulos`, cortar los cruces entre módulos del kernel descritos en `docs/v2/drafts/diseno-kernel-en-modulos.md` §1 y partir `plugins.authoring`. Resultado observable: los puntos (1)–(8) del Scope hechos (requires eliminados y verificados por grep, `authoring` dividido con `kimun.plugins.write-seen`), sin mover ni renombrar archivos ni cambiar comportamiento de CLI, MCP, HTTP ni bridge, con suite e invariantes verdes y evidencia en `runs/subagents/...`. Límites: no tocar `kimun.legacy` (no existe), no renombrar namespaces, no cambiar nombres de CLI/MCP.

## AMBIGUEDADES

1. "Los seis cruces de §1 no existen" frente a Scope "(1)…(8)": hay ocho puntos; obliga a inventar cuáles son los seis o el mapeo.
2. Destinos alternativos sin elegir: "(o a un namespace de consulta)" (2); "(o se invierte la delegacion: declared-anchors usa kernel.ref)" (4); "(surface.markdown.anchors o surface.markdown.ast)" (5). Obliga a inventar la elección.
3. "sin cambiar el comportamiento de CLI, MCP, HTTP ni bridge" choca con "(a) … si .kimun/seen.edn existe se lee aunque no haya store.edn; las pruebas … se ajustan". Obliga a decidir cuál prevalece.
4. "declare anchors (cli/commands/declare) se alinea igual": no define "igual"; obliga a inventar el cambio.
5. "un namespace nuevo kimun.plugins.write-seen": no indica archivo/ubicación ni si `host.seen` existe; obliga a inventar estructura.
6. "Un corte por cruce" con ocho puntos: ¿seis u ocho cortes? Obliga a inventar la granularidad.
7. Validación "flock /tmp/kimun-bb.lock ~/bin/memcap 3 bb test": "memcap 3" y ruta no explicados; obliga a inventar la invocación.
8. "evidencia esta en runs/subagents/2026-11-29-…" frente a fecha 2026-11-30 y run `20261130-031001`; obliga a inventar el directorio.

## DRY-RUN

Lecturas previstas: TaskDoc, `diseno-kernel-en-modulos.md` §1, `mecanismos/modulos.md`, fuentes de los namespaces citados, `seen_test`, `declare_anchors_test`, `test_bridge.py`, e2e, `bb.edn`, `bin/kimun`. Cambios: ocho cortes con su prueba dirigida (traducción a `kernel.datalog`; consulta fuera de `kernel.db`; certeza en `sexpr-sdk`; `canonical`/`endpoint-ref`; `aligned-spans`; `parser-version` a `host.treesitter`; `seen-baseline` vía `host.seen`; split de `authoring`). Dependencias: crear worktree/rama, existencia de `host.treesitter`/`host.seen`. Validaciones futuras: los cinco comandos de Validation. Nada ejecutado.

## FUTURO

El documento §1 fija el alcance real de "seis cruces"; un humano elige las alternativas (2)(4)(5) y resuelve la contradicción (3). La tarea siguiente hará el renombre "mecánico". El REPORT recoge ajustes de pruebas.
