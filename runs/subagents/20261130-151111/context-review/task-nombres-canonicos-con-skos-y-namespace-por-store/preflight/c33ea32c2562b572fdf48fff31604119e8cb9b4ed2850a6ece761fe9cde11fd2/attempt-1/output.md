REFORMULACION
Nodo ejecutable (`task.code`). Encargo: implementar nombres canónicos con SKOS y namespace por store. Resultado: contexto `vocab.canon` con nombres sin prefijo y mapeos `skos:exactMatch`/`closeMatch`; declaraciones `store-namespace`/`store-link`; `ref` entiende `ns:nombre`; `resolve-ref` resuelve entre stores; el compilador Turtle usa el IRI del store. Repo: worktree `/home/jp/proyectos/kimun-canon`, rama `feat/canon-names`, desde `main` con `task-compilador-de-vocabularios...` integrada. Límites: fuera propuesta de canónicos por Jev, razonar sobre `exactMatch`, cargar declaraciones externas y cambios web salvo pruebas; `AGENTS.md` no cambia.

AMBIGUEDADES
1. “`(skos/prefLabel <n> #lang/es "<traducción>")`”: no se dan traducciones al español; obliga a inventar cada una.
2. “se agrega cualquier otro grupo de (A) que tenga términos en al menos tres vocabularios y una relación afirmada entre ellos”: no define si la relación debe conectar todos los términos o basta un par, ni cómo elegir ancla; obliga a inventar el criterio.
3. “escrito a mano (no compilado) y ordenado como los compilados”: no fija el orden; obliga a inferir una convención no citada.
4. “coincide sin distinguir mayúsculas o ... coincide normalizado (minúsculas, sin espacios ni guiones)”: no cubre acentos ni otra puntuación; obliga a inventar la normalización.
5. “un símbolo sin calificar que ... nombra un término de vocab.canon”: no define coincidencia exacta, sensibilidad a mayúsculas ni qué símbolos cuentan; obliga a inventar la resolución.

DRY-RUN
Lecturas: TaskDoc, salida de la tarea de vocabularios, `AGENTS.md`, §5.2 del draft, `sources.edn`, contextos `vocab.*`, pruebas de `ref` y compilador Turtle. Cambios previstos: `vocab-overlaps` y fixtures; `canon.clj` manual; `namespace.clj` con `kimun` y `desk`; parser/render de `ns:nombre`; `resolve-ref` con `:matches`/`:canonical`; IRI de store en Turtle; pruebas y evidencia (`overlaps.edn`, medición de `:`, anchors). Dependencias: vocabularios compilados y fixtures. Validaciones futuras: `bb test`, `bb oracle`, `include check`, anchors idénticos, pytest/vitest/build/playwright, pytest semántico y `resolve-ref` de ejemplo.

FUTURO
El coordinador escribe `REPORT.md`; si la medición halla `:` en algún nombre, un humano decide su tratamiento; más adelante Jev u otro modelo propone canónicos con política; la aprobación de traducciones o grupos adicionales queda fuera del ejecutor.
