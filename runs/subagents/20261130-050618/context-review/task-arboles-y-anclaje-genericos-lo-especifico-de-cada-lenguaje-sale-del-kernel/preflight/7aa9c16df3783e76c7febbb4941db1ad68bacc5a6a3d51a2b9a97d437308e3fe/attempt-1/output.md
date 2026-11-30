## REFORMULACION

**Propósito:** sacar del kernel lo específico de lenguaje (Markdown y Clojure) para que árboles y anclaje queden genéricos y agregar un lenguaje no toque el kernel. **Resultado:** `kimun.kernel.trees` solo contiene el contrato `language`; `kimun.kernel.anchoring` ancla/comprueba/re-ancla despachando por `:languages` sin requerir Markdown ni Clojure; estos viven en librerías registradas desde `kimun.lib.languages`; comportamiento de declare anchors, certeza, CLI, MCP, HTTP y bridge idéntico. **Repo/entorno:** worktree `/home/jp/proyectos/kimun-kernel2`, rama `feat/kernel-fuera`, tras integrar `task-sacar-del-kernel-lo-que-no-es-kernel`. **Límites (fuera):** unificar los dos caminos Markdown, lenguajes nuevos, `kimun.legacy` por dentro (solo requires).

## AMBIGUEDADES

1. "la funcion publica que hoy recibe host, proposiciones y opts" — no nombra la función; obliga a inventar su identificador.
2. "el resultado de estado que hoy da mark-states" — `mark-states` no se define; obliga a inventar forma y valores.
3. "la huella como hoy" / "el error declare/bad-locator existente" — remiten a comportamiento actual ausente del input; obliga a inventar formato.
4. "y los que aparezcan" (llamadores de `declared`) — conjunto abierto; obliga a inventar criterio de búsqueda.
5. "con sus externas" (check_rings) — no enumera dependencias permitidas; obliga a inventarlas.
6. "anclas de kimun/*.clj" — no dice cuáles ni qué actualizar; obliga a inventar.
7. "(b) ... ancla de archivo entero, o :unsupported con reason" — la "o" ofrece dos conductas; obliga a elegir sin input.
8. "certeza de Sosten" — término no definido; obliga a inventar qué se compara.

## DRY-RUN

Hipotético, sin ejecutar. **Lecturas:** taskdoc y drawer, `mecanismos/modulos.md`, namespaces actuales de `kernel.trees`/`kernel.anchoring`, tests espejo, consumidores de `declared`, `check_rings`, docs citados. **Cambios previstos:** crear `kernel.trees.language` (contrato+validador); añadir `:languages` a la función pública de anchoring y despacho por `:accepts?`; `git mv` de los namespaces listados a `lib.markdown`/`lib.clojure`/`lib.analysis`; extraer mapas `language` y `lib.languages/default`; pasar `:languages` en llamadores; actualizar `check_rings`, docs y anclas. **Dependencias:** tarea previa integrada, rama rebasada, `flock`/`memcap`/pod tree-sitter. **Validaciones futuras:** `bb test`, `bb oracle`, include check, `declare anchors` byte a byte, pytest/vitest/build/playwright.

## FUTURO

El coordinador escribe `REPORT.md`; un humano decide integración/merge y acepta la evidencia; el nodo previo debe estar integrado y la rama rebasada.
