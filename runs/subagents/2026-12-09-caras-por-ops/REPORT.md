# Caras solo por ops, y el SDK partido por capacidad (2026-12-09)

Paso 4 del plan (estructura), después del trinquete de `check_rings` (`8d00876c`).

## Qué cambió

Deuda de caras (`pending-crossings`): 70 cruces en 18 namespaces → **0**. Una cara que
requiera `kernel` o `lib` (salvo `kernel.base.err`) hace fallar `bb lint`.

| Commit | Qué | Deuda |
|---|---|---|
| `cc9757be` | lógica de sesiones del resident → `kimun.ops.workspace` | 70 → 49 |
| `467ffc6c` | `declare` (read, anchors, add, remove, terms, about, members, generate, preview) → `kimun.ops.declare` | 49 → 38 |
| `0c8dc94c` | `include` → `kimun.ops.include`; chequeo de paquetes → `ops.pkg` | 38 → 35 |
| `d2a49ad8` | `repl`, `sparql`, `stores` → `ops.workspace` y `kimun.ops.stores` | 35 → 26 |
| `f7c2d37e` | `vocab compile/check` → `kimun.ops.vocab` | 26 → 22 |
| `f4a2efab` | `direct`, `fields`, HTTP `routes`/`views` → `kimun.ops.models` | 22 → 0 |
| `d36eb025` | `ops/sdk.cljc` partido por capacidad | — |

Las caras quedan con tabla de opciones, despacho y sobres (`out/ok`, `out/failure`, códigos de
salida); las firmas públicas que usan el resident y los tests no cambiaron.

`f4a2efab` además saca de `pending-crossings` las entradas de `lib-deps` que `8d00876c` había
copiado ahí por error (claves que no eran namespaces: no tenían efecto, pero mentían).

## SDK

`ops/sdk.cljc`: 2278 líneas, 52 requires y un mapa de 901 líneas → 1322 líneas y 47 requires,
más:

- `ops/sdk/catalog.cljc` (441): el catálogo, datos.
- `ops/sdk/files.cljc` (58): fuentes de declaraciones, lector confinado, lista de archivos.
- `ops/sdk/{graph,rdf,corpus,scxml,types}.cljc`: cada uno `(fns ctx)`, que `make-sdk-fns`
  mezcla; `ctx` = `root`, `current-db`, `read-now`, `ensure-writable!`, `session-box`,
  `repo-files`.

En `sdk.cljc` quedan autoría, declaraciones, contribuciones, propuestas y hooks: comparten
estado local (`log!`, `save!`, `read-events`…) y partirlos pide antes sacar ese estado.

## Pendiente

- Partir el resto de `sdk.cljc` (autoría / contribuciones / hooks).
- `lib-deps`: el ciclo declare→pkg→rdf→session→declare sigue; está congelado, no resuelto.
- Contadores de trabajo y razones visibles de vuelta al camino lento (propuesto antes).
- Agregados en `:find` (`(count ?p)`) devuelven null en los dos motores.

## Evidencia

`bb-test.txt`: suite completa sobre `d36eb025`, 776 tests, 2 fallas, ambas en
`lint_test`: afirmaban reglas que el trinquete de `8d00876c` ya había cambiado (`lib.models`
→ `lib.session` permitido; una cara → `kernel.action.hooks` permitido). La suite completa no se
había corrido después de `8d00876c`. Corregidas en el commit del reporte: ahora prueban las
reglas vigentes, incluidos los casos prohibidos. Al final del archivo, `lint_test` re-corrido:
11 tests, 0 fallas.
