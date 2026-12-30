---
estado: vigente
posee: kimun.include.edn: qué versiona un repo en git y qué lee kimun aunque git lo ignore
fuentes: [kimun.include.edn, bin/kimun include check]
al: 2026-12-30
---

# SLDB v2 — Fichero de inclusión (`kimun.include.edn`)

> Un repo decide qué del mundo kimun versiona en git. `kimun.include.edn`, en su
> raíz, lo declara; `kimun include check` hace que lo declarado y git concuerden.
> kimun no tiene store: `include` compara con git y el árbol de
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
| `:models` | globs de descriptores de modelo. Nadie los construye; el formato los acepta y este repo los tiene vacíos. |
| `:documents` | reglas `{:glob … :model …}`, **gana la primera coincidencia**; `:force` marca un documento que no ida-vuelta. Hoy `check` solo usa los globs para saber qué está gestionado. |
| `:force` | conjunto de rutas que no ida-vuelta (o `:force true` en una regla). |
| `:exclude` | globs que la declaración **no** gestiona: un camino excluido no produce hallazgo aunque git lo siga. |
| `:generated` | globs de lo que git ignora y kimun lee igual (abajo). |
| `:store` | el formato lo acepta y valida (`{:path "…" :git :ignore|:track}`); no se construye ningún store, solo `include gitignore` usa `:path` si está. |
| `:sources` | mapa `{"nombre" "ruta"}` de carpetas de **solo lectura** fuera del proyecto (abajo). |

### Las carpetas de solo lectura (`:sources`)

```clojure
:sources {"codigo" "/ruta/absoluta/o/../relativa"}
```

Un proyecto declara así una carpeta de la que solo lee: sus archivos aparecen en la
lista de archivos, en `(reading (files "@codigo/**/*.clj") …)` y en `(at "@codigo/src/x.clj" …)`
con el nombre `@nombre/ruta-dentro`, nunca con la ruta absoluta, de modo que el mismo
hecho vale en otro equipo donde la carpeta esté en otro lado (basta cambiar la declaración).
El nombre solo es de una fuente cuando `nombre` está declarado: un `@algo/…` sin declarar
es una ruta del proyecto como cualquier otra (se lee y se escribe). Si un nombre declarado
choca con una carpeta `@nombre` real del proyecto, la declaración da `:include/invalid`
al leerla. Un patrón `@nombre/…` sin declarar solo avisa de «fuente no declarada» si además
ningún archivo del proyecto calza bajo ese prefijo.

Límites: nunca se escribe por ese nombre (`edit-file`, `POST /save`, `fields set`,
`generate` y el journal lo rechazan con `:path/forbidden`); no se lee `.git` ni `.kimun`
de esa carpeta ni enlaces que salgan de ella; si la carpeta es un repositorio git se
respeta lo que su git ignora, y si no lo es se lee todo salvo lo anterior. Declarada pero
inexistente, o con un archivo ilegible, el error nombra la carpeta o el archivo y lo demás
se lee igual. Una lectura cuyo patrón apunte fuera del proyecto sin declarar lo dice en
`:reading-errors` en vez de dar 0 en silencio. Las anclas de esos archivos se comparan con
el git del proyecto, que no las conoce: quedan `:unknown :file-not-at-since`, que es la
verdad. `kimun grep` sí las busca; `kimun fields`, `extract`
y `validate` son para documentos del proyecto: no abren los de estas carpetas.
Aparte de esto, `:include/external-roots` no cambia: sigue autorizando las
escrituras del journal.

### Lo generado que git ignora

kimun no lee lo que git ignora, salvo lo que `:generated` marca:

```clojure
:generated ["kimun/specir/extraido.clj" "data/extraido/**/*.md"]
```

Sirve para lo que se recalcula y no se versiona, como lo extraído del código. Vale igual para las
declaraciones (`kimun/**/*.clj`) y para los archivos que lee un `(reading …)`. Lo versionado y lo
nuevo que git no ignora no necesitan marca, y fuera de un repositorio git nada se oculta.

La marca se quita a mano cuando deja de hacer falta. `kimun check` (sin nombre) avisa por los dos lados:
`include/ignored-declaration` es una declaración ignorada y sin marcar, que nadie lee;
`include/generated-unused` es un glob que no casa con ningún archivo ignorado: aquí todavía no se
generó, o la marca ya sobra.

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
informa `:declared-not-tracked`, `:tracked-undeclared` y `:declared-missing`; falla con `:include/drift` (salida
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

## 3. Cómo lo usa este repo

```clojure
{:include/version 1
 :models []
 :documents []}
```

La declaración de este repo está vacía: no gestiona ningún glob, el bloque
gestionado de `.gitignore` son solo sus dos marcas, y `bin/kimun include check`
sale limpio. Los `.md` de `desk/` siguen versionados en git como cualquier otro
archivo del repo.
