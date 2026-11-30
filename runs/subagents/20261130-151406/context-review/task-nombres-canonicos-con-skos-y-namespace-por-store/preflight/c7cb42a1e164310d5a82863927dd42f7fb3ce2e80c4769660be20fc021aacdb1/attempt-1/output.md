REFORMULACION
Propósito: introducir nombres canónicos SKOS y namespace por store para evitar prefijos en declaraciones. Resultado: `vocab.canon` con conjunto inicial cerrado y enlaces `skos:exactMatch`/`closeMatch`; `store-namespace`/`store-link`; `ref` capaz de parsear `ns:nombre`; resolución entre stores con `:matches` y `:canonical`; IRI de store en el compilador Turtle. Repo: worktree nuevo `/home/jp/proyectos/kimun-canon`, rama `feat/canon-names`, desde `main` con la tarea de vocabularios integrada. Límites: no propone canónicos Jev ni otro modelo; no razona sobre `exactMatch`; no carga declaraciones de otro store; no cambia la web salvo lo que rompa pruebas.

AMBIGUEDADES
1. “cuyo :key es el nombre canónico en minúsculas”: no define si `:key` ya está normalizado o conserva forma original; obligaría a inventar el emparejamiento grupo→canónico.
2. “ns = prefijo de vocabulario”: no enumera prefijos ni cómo derivar `vocab.<ns>`; obligaría a inventar la tabla de resolución.
3. “un término externo con :exists true…”: no define forma, nombre ni IRI devuelto para `store-link`; obligaría a inventar el contrato de respuesta.
4. “el orden de los compilados”: no aclara si el orden es global o por vocabulario; obligaría a inventar el criterio exacto.
5. “lo que rompa sus pruebas”: alcance indeterminado para cambios web; obligaría a inventar el límite.

DRY-RUN
Lecturas: TaskDoc, `AGENTS.md`, `resources/kimun/vocab/sources.edn`, `kimun.kernel.base.ref`, compilador Turtle, tests y fixtures. Cambios previstos: operación `vocab-overlaps`; `resources/kimun/vocab/canon.clj`; `kimun/namespace.clj`; parseo/render de `ns:nombre`; resolución entre stores; IRI de store en Turtle; nota en `docs/v2/drafts/diseno-modelo-semantico-del-grafo.md §5.2`. Dependencias: tarea de compilación de vocabularios integrada; `flock`, `bb`, `bin/kimun`, Playwright y Python semántico disponibles. Validaciones futuras: `bb test`, `bb oracle`, `bin/kimun include check`, `declare anchors` idénticos, pruebas web y semánticas, y `resolve-ref` para `dcterms:creator` y `kimun:RingZeroNamespace`; evidencia en `runs/subagents/2026-11-30-task-nombres-canonicos/`. Sin ejecutar nada.

FUTURO
Otro nodo escribe `REPORT.md`; un humano decide candidatos fuera del conjunto inicial y acepta la política futura de propuestas de Jev.
