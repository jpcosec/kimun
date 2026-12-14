# Las declaraciones comparten funciones: el código ya lo hacía, la documentación lo negaba

Corte del 2026-12-14. La entrada del drawer
`task-declaration-files-cannot-share-helper-functions` partía de un límite de los lectores de
deskops: cada contexto podía requerir relaciones, no un `defn`, y los trece lectores llevaban
el mismo bloque de helpers copiado. En kimun el mecanismo ya existe y está probado:

- `kimun.lib.declare.declare` exporta en los metadatos de cada archivo los `fn?` públicos de
  su contexto (`::helpers`) y los inyecta en el prelude de los contextos que los requieren
  (`evaluate-file`, `build-imports`); `:refer` y `:as` funcionan, y los `defn-` y los `def` que
  no son funciones siguen rechazados (`declare/unknown-relation`).
- `test/kimun/lib/declare/declare_helpers_test.cljc`, prueba
  `shared-helpers-work-in-reading-and-generated-recipes`, ya cubre el caso que importa a los
  lectores: una `(reading …)` y una receta de `generated` llaman a un helper requerido
  (`mk-term` de `lib.base`) y producen la proposición/texto.

Lo que estaba mal eran dos documentos:

- el docstring de `read-project` decía «Only RELATIONS are imported (never the `def`s of
  another context)» — falso para los `fn?`;
- la fila `declare read` de `docs/v2/06-superficies-y-cli.md` decía solo «puede traer
  relaciones de otro del mismo conjunto».

Ambos se corrigieron: se importan relaciones y funciones públicas (`defn`/`fn`), no otros
`def`. No se cambió código.

## Validación

- `directed.txt`: `kimun.lib.declare.declare-helpers-test`, 4 pruebas, 27 aserciones, 0 fallos.
- `mutation.txt`: quitando los helpers del prelude de imports (mutación temporal de
  `declare.cljc`, restaurada con `diff`), 3 pruebas fallan con error: sin el mecanismo, ni las
  declaraciones ni los lectores ni las recetas resuelven el helper.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

## Límite

Los lectores de deskops siguen copiando su bloque de helpers (`sync-helpers.py`); ahora pueden
hacer `(:require [deskops.helpers :refer [slug …]])`, pero migrarlos es del repo deskops, no de
kimun.
