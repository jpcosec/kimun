# 19. Vista Polylith de kimun

Corte del 2026-12-14. El dueño aprobó agregar Polylith («podemos agregarlo») como **vista** del
repositorio: no cambia directorios, namespaces ni el empaquetado. Su declaración vive en
`workspace.edn` (raíz), y la vigila `bb polylith` (`scripts/check_polylith.clj`).

Polylith separa tres cosas que kimun ya tenía dispersas:

- **brick = paquete existente.** Cada `pkg.edn` de `kimun/packages/**` y de
  `resources/kimun/vocab/packages/*` es un brick: su `:name` es el `:id` del manifiesto, su
  `:interface` es el archivo de entrada (`:entry` resuelto a ruta del repo), su
  `:implementation` es el directorio del paquete, su `:ring` es el `:ring` del manifiesto y su
  `:requires` es el mapa `paquete → versión` del manifiesto (`{vocab/rdf "1.0.0"}`).
- **base = ensamblaje de una cara.** Los tres puntos de entrada que ya existen:
  `kimun-cli` → `src/kimun/face/cli/main.cljc`, `kimun-serve` →
  `src/kimun/face/http/core.cljc`, `kimun-mcp` → `src/kimun/face/cli/commands/mcp.cljc`.
- **workspace = declaración + manifiestos.** `workspace.edn` reúne los bricks y bases; los
  `pkg.edn` siguen siendo la fuente de cada paquete y `kimun.lock.edn` la del montaje. La vista no
  sustituye a `kimun.lib.pkg` ni a `bb lint`; los refleja.

## Qué hay hoy

`workspace.edn` declara **27 bricks** (6 paquetes de proyecto en `kimun/packages`: `code/symbols`,
`sldb/addresses`, `sldb/cli`, `sldb/docs`, `sldb/migrate`, `sldb/onto`; y 21 vocabularios
compilados `vocab/*` en `resources/kimun/vocab/packages/`) y **3 bases**.

| base | assembly | qué ensambla |
|---|---|---|
| `kimun-cli` | `src/kimun/face/cli/main.cljc` | la CLI (`declare`, `graph`, `models`, `serve`, `mcp`…) |
| `kimun-serve` | `src/kimun/face/http/core.cljc` | el `serve` HTTP sobre los comandos |
| `kimun-mcp` | `src/kimun/face/cli/commands/mcp.cljc` | el servidor MCP sobre stdio |

La cabecera de `workspace.edn` lo dice explícitamente: **los bricks son los paquetes existentes;
esto declara la vista Polylith y no mueve código en este cambio**.

## Regla de dependencias

Manda la misma regla que ya imponen `pkg.edn` y `kimun.lib.pkg.resolver`: un brick sólo puede
requerir **bricks** (nunca una base) de **anillo menor o igual** al suyo (`Ring 1 → 2 → 3 → 4`;
0 es el núcleo y no se declara como brick). El checker lo comprueba en la vista y falla si:

1. falta o no parsea el `pkg.edn` de un brick (o su directorio de implementación);
2. falta el archivo de interfaz/entrada (`:interface` o el `:entry` del manifiesto);
3. `:requires` nombra un brick inexistente o una base;
4. un brick requiere otro de anillo mayor que el suyo;
5. falta el archivo de ensamblaje de una base;
6. la vista se desvía del manifiesto (`:id`, `:ring`, `:requires` o entrada).

Salida limpia: `polylith ok: 27 bricks, 3 bases (workspace.edn)`. Cualquier hallazgo imprime
`POLYLITH: …` y sale 1. `bb lint` sigue siendo el gate de anillos de código (`check_rings.clj`) y
de versiones; ambos conviven.

## Reglas para agregar un brick

1. Crear el paquete con su `pkg.edn` y su archivo de entrada (`:entry` + `:sha256`), como hasta
   hoy; el paquete es la fuente, no `workspace.edn`.
2. Añadir el brick a `workspace.edn` con `:name`, `:interface`, `:implementation`, `:ring` y
   `:requires` copiados del manifiesto.
3. Respetar el anillo: sólo bricks de anillo ≤ el propio, nunca bases.
4. Si el paquete entra en el montaje, actualizar `kimun.lock.edn` como siempre.
5. Correr `bb polylith`, `bb lint` y los tests del paquete; un paquete sin `workspace.edn` o con
   un brick que no corresponda a su `pkg.edn` hace fallar `bb polylith`.

## No objetivos de este cambio

- **No hay reestructuración de directorios** (nada de `components/`, `bases/` ni `development/`):
  los bricks viven donde ya viven sus paquetes.
- **Las interfaces son los archivos/namespaces de entrada del `pkg.edn`**, no se inventan
  interfaces Polylith nuevas ni se parten namespaces.
- **No se agrega la herramienta Polylith** ni un classpath polilítico: `bb` y `bin/kimun` siguen
  leyendo `src`/`resources` como antes.
- La vista no reemplaza la validación de manifiestos, hashes, lock ni anillos: eso sigue en
  `kimun.lib.pkg.*`, `scripts/check_rings.clj` y `bb lint`.
