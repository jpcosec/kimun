# RS2: contrato de superficie de kimun para sus consumidores

Task `task-rs2-contrato-de-superficie-…-docs-v2-18` (docs/v2/12 `RS2`, owner 2026-12-12).
No commit. Docs only; no code touched.

## Estructura de `docs/v2/18-superficie-para-consumidores.md` (130 líneas)

| § | contenido |
|---|---|
| 0 | **Regla de anillo**: el consumidor entra por paquete Anillo 3/4 montado (`kimun.lock.edn`) o por fuera vía CLI/HTTP/MCP/envoltorio; el núcleo nunca depende del consumidor |
| 1 | deskops (330 sitios) — 10 filas |
| 2 | pron (75) — 7 filas |
| 3 | graph_ui (56) — 6 filas |
| 4 | specIR/spec2viz (37 + 29) — 5 filas |
| 5 | Contrato común: envelope, exit codes (`face/errors.cljc:42-60`), errores como datos, `:lost` |
| 6 | Envoltorio Python: sólo nombres (`kimun.cli`, `.ingest`, `.models`, `.declare`, `.packages`, `.include`, `.serve`), sin implementación |
| 7 | No garantías: nombres internos, forma exacta de `:data` en alpha, paridad con sldb, escritura sobre v1, `.kimun/`, el envoltorio, y que `06 §3` lista grupos retirados |

## Mapeos y estabilidad

28 filas de mapeo: **1 estable** (`extract`/`render`/`validate`, `direct.cljc:91,104,113` +
`ops/models.cljc:56,66`), **18 alpha**, **4 gaps explícitos (`ninguna`)**, más las filas de
superficie de `stores`/HTTP/MCP. Los cuatro gaps decididos (no deuda):

1. `models add` / `stores update` / `bootstrap.py` — sin espejo: kimun es declarativo.
2. Edición de modelos por CLI (`add_model_field`, `edit_model_template`, `promote_model_draft`).
3. Índice de aristas propio (`rebuild_edges`, `check_edges`, `load_edge_index`).
4. Extensiones de proceso en `mcp` (`--extension specir.mcp_extension:register`), `.kg.json`,
   `mindmap-view.json` y las clases de diagrama de spec2viz.

## Gaps de documentación encontrados (no corregidos aquí)

- **`docs/v2/06-superficies-y-cli.md §2-§3` documenta grupos retirados el 2026-12-02** (`docs`,
  `models`, `find`, `edges`, `graph`, `semantic`, `corpus`, `sections`, `predicates`,
  `rebuild-indexes`) y un store `.kimun/` formato 4 que ya no existe. `18 §7` lo declara
  explícitamente y fija `face/cli/main.cljc:26-49` como lista viva. **06 necesita su propia
  pasada de verdad** (fuera de alcance aquí).
- `stores check` de sldb (`models[].documents[].note`) no tiene equivalente con esa forma: hoy se
  cubre con `pkg check` + `doctor` + `include check`, y `18 §1` lo marca alpha con ese reparto.

## Registro y filas actualizadas

- `docs/v2/README.md`: fila `18` añadida después de `17`, mismo formato de tabla.
- `docs/v2/12-ecosistema-y-pendientes.md:117` (`RS2`): nota fechada «Hecho el 2026-12-12» con el
  puntero a `18`; el texto de la fila se conserva.
- Task file: `files:` con los tres documentos.

## Validación

| check | resultado |
|---|---|
| `bin/kimun include check` | `"warnings": []` |
| `deskops graph missing --root .` | `No missing graph references found.` |
| citas `file:line` | **16 únicas**, todas resuelven (spot-check en `validation.log`; 15 verificadas línea a línea + rangos) |

Muestra verificada: `face/cli/commands/pkg.cljc:15` (`check-cmd`), `direct.cljc:91/104/113`,
`ops/models.cljc:56/66`, `commands/stores.cljc:201` (`ingest-v1`), `face/cli/main.cljc:31/32/38/42`
(`view`, `stores`, `serve`, `mcp`), `face/http/routes.cljc:268/269-270/283-286`,
`face/mcp.cljc:40-115`, `face/errors.cljc:42-60`, `face/cli/errors.cljc:8`.

---

# Fix pass (tester FAIL, item 2 + 1 mis-citation)

Tester: `runs/subagents/2026-12-12-rs2/tester-summary.md` (verdict FAIL: invented CLI
equivalents; 1 mis-citation). Only `docs/v2/18-superficie-para-consumidores.md` changed.

## 1. Invented verbs removed — probed, not assumed

```
bin/kimun graph          exit=6 type=cli/usage
bin/kimun find           exit=6 type=cli/usage
bin/kimun include build  exit=6 type=cli/usage
```
`include` has only `check`, `gitignore`, `hook`
(`src/kimun/face/cli/commands/include.cljc:132-136`).

| before | after |
|---|---|
| `:38` deskops `.kg.json`: «`kimun graph` / `kimun view export`» | «**no hay grupo `graph`** (`bin/kimun graph` → `cli/usage`, exit 6). Más cerca: `kimun view export` y `kimun stores ingest --from-v1`; `.kg.json` no tiene formato ni lector» → **ninguna (gap)** |
| `:46` pron corpus/matching: «`kimun find` (recuperación unificada)» | «**no hay `kimun find`** (exit 6). Más cerca: `declare terms`/`about`/`members` y `kimun sparql`; no hay matcher difuso ni embeddings» → **ninguna (gap)** |
| `:47` pron `GraphSnapshot`: «`kimun graph`, `kimun sparql`, `kimun view`» | «**no hay `kimun graph`** (exit 6). Vecindad y cierre por `kimun sparql` con property paths y `kimun view`; no hay `GraphSnapshot` ni sus verbos» → **ninguna (gap)** |
| `:49` pron edges: «`kimun graph`, `kimun include build --rebuild`» | «**no existe**: ni `graph` ni `include build` (exit 6); `include` sólo tiene `check`/`gitignore`/`hook`. Las proposiciones viven en el grafo evaluado, no en un índice de aristas» → **ninguna (gap)** |
| `:57` graph_ui documents: «`declare read`, `kimun fields`, `kimun find`» | «**no hay `kimun find`** (exit 6). Más cerca: `kimun declare read` y `kimun fields`; no hay resolución por índice ni `AmbiguousDocument`» → **ninguna (gap)** |

Rows now: **9 `ninguna (gap)`**, 15 `alpha`, 1 `estable` (unchanged: `extract`/`render`/`validate`).

## 2. Mis-citation corrected

`src/kimun/face/errors.cljc:62-68` (`cli-data`: ex-data minus `:type`) was cited for the
`:message` claim. Now:

> `:message` es el texto de la excepción tal cual (`ex-message`, `src/kimun/face/errors.cljc:83-85`)
> y `:data` es el ex-data reproductor sin `:type` (`cli-data`, `src/kimun/face/errors.cljc:66-69`);
> el envelope lo arma `src/kimun/ops/envelope.cljc:30-31`.

## 3. Re-validation

- **19 citas únicas `file:line`, todas resuelven** (`fix-validation.log`; 12+ revisadas
  individualmente: `direct.cljc:91`, `pkg.cljc:15-26`, `include.cljc:132-136`,
  `stores.cljc:201-210`, `main.cljc:26-49,31,32,38,42`, `http/routes.cljc:268,269-270,283-286`,
  `mcp.cljc:40-115`, `errors.cljc:42-60,66-69,83-85`, `cli/errors.cljc:8`,
  `ops/envelope.cljc:30-31`, `ops/models.cljc:56`).
- `bin/kimun include check`: `"warnings": []`.
- `deskops graph missing --root .`: `No missing graph references found.`
