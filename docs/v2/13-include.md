---
estado: vigente
posee: kimun.include.edn: qué versiona un repo en git
fuentes: [kimun.include.edn, bin/kimun include check]
al: 2026-12-21
---

# SLDB v2 — Fichero de inclusión (`kimun.include.edn`)

> Un repo decide qué del mundo kimun versiona en git. `kimun.include.edn`, en su
> raíz, lo declara; `kimun include check` hace que lo declarado y git concuerden.
> Desde el 2026-12-02 **no hay store**: `include` compara con git y el árbol de
> trabajo, y no construye nada. Autoridad: por debajo de `01` y `02`.

## 1. Qué declara

Cada repo tiene su propio fichero: nada del código fija la elección de este repo.

```clojure
{:include/version 1
 :models ["desk/models/*.edn"]
 :documents [{:glob "desk/atoms/**/*.md" :model "AtomDoc"}
             {:glob "desk/tasks/**/*.md" :model "TaskDoc" :force true}]
 :force #{"desk/atoms/cache.md"}
 :exclude ["desk/inbox/archivo/**"]}
```

| clave | significado |
| --- | --- |
| `:include/version` | versión del formato; hoy `1`. |
| `:models` | globs de descriptores de modelo. Con el store retirado nadie los construye; se conservan en el formato y en el plan (`06`), y este repo los tiene vacíos. |
| `:documents` | reglas `{:glob … :model …}`, **gana la primera coincidencia**; `:force` marca un documento que no ida-vuelta. Hoy `check` solo usa los globs para saber qué está gestionado. |
| `:force` | conjunto de rutas que no ida-vuelta (o `:force true` en una regla). |
| `:exclude` | globs que la declaración **no** gestiona: un camino excluido no produce hallazgo aunque git lo siga. |
| `:store` | **legado**: el formato lo acepta y valida (`{:path "…" :git :ignore|:track}`), pero no se construye ningún store; solo `include gitignore` usa `:path` si está. |

### Globs

`**` cruza separadores (`desk/atoms/**/*.md` también casa `desk/atoms/x.md`),
`*` y `?` se quedan dentro de un segmento. `[abc]`/`[a-z]` toma un carácter del
conjunto (negado con `!` o `^` delante) y nunca `/`; `{a,b}` casa cualquiera de
sus alternativas, con llaves anidadas. Un `[` o `{` sin cerrar, o una clase
vacía, es un carácter literal. Es el mismo glob que `(files patrón)` en las
declaraciones (`06`, `declare about --path`, `declare members`). El **nombre** de un documento es el
tallo del fichero (`desk/atoms/cache.md` → `cache`); dos documentos declarados
con el mismo nombre son el conflicto `:include/conflict` (salida 4).

## 2. Comandos

```bash
bin/kimun include check              # lo declarado frente a git y el árbol (salida 3 si hay deriva)
bin/kimun include check --staged     # solo lo preparado: lo que corre el hook pre-commit
bin/kimun include gitignore --write  # bloque gestionado en .gitignore (idempotente, no toca lo ajeno)
bin/kimun include hook --install     # hook pre-commit; encadena uno existente, no lo pisa
```

`check` compara contra `git ls-files` y el árbol de trabajo, sin abrir store:
informa `:declared-not-tracked`, `:tracked-undeclared`, `:declared-missing` y,
si hubiera store (no es el caso), `:store-*`; falla con `:include/drift` (salida
3) si algo no cuadra. Con `--staged` solo mira el conjunto preparado y rechaza
lo que git sigue bajo un glob gestionado sin estar declarado ni excluido.

`gitignore` escribe entre `# >>> kimun include (managed) >>>` y
`# <<< kimun include <<<` la ruta del store solo si `:store` está declarado
(con `:ignore`, la ruta y su `cache/`) y un `!`-re-include por cada glob
gestionado, de modo que ninguna regla más amplia ignore un fichero declarado.
Nunca toca líneas fuera del bloque.

`hook --install` escribe `.git/hooks/pre-commit` llamando a
`bin/kimun include check --staged`. Si ya hay un hook ajeno, lo copia a
`pre-commit.kimun-prev` y lo encadena; `--uninstall` lo restaura.

`include build` y `include status` se retiraron con el store el 2026-12-02 (texto
histórico en `docs/archive/v2/06-cli-retirada-2026-10-09.md`).

## 3. Cómo lo usa este repo

```clojure
{:include/version 1
 :models []
 :documents []}
```

Los modelos del desk se retiraron el 2026-10-09 y el store el 2026-12-02, así que
la declaración de este repo está vacía: no gestiona ningún glob, el bloque
gestionado de `.gitignore` son solo sus dos marcas, y `bin/kimun include check`
sale limpio. Los `.md` de `desk/` siguen versionados en git como cualquier otro
archivo del repo.
