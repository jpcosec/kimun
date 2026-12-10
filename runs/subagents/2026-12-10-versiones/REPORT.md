# Todo a la última versión estable (2026-12-10)

Pedido de JP: «¿por qué estamos usando cosas añejas? ¿por qué no usamos las últimas versiones
estables para todo?». Disparado por el pod de Datalevin 1.1.0 que corrompía el store.

| Componente | Antes | Ahora | Nota |
|---|---|---|---|
| babashka (máquina y release) | 1.13.219 | 1.13.231 | `:min-bb-version` sube a 1.13.231; digests de `release.edn` tomados de los `.sha256` del release |
| Datalevin (pod) | 1.2.10 (en la práctica 1.1.0) | 1.2.11 | 1.2.12 salió el 2026-12-09 pero aún no está en el pod-registry; cambiar `pod-version` cuando esté |
| Clojure / test.check (deps.edn) | 1.12.0 / 1.1.1 | 1.12.8 / 1.1.3 | 1.13 solo en alpha |
| tree-sitter (crate) / tree-sitter-md | 0.26 / 0.5.3 | 0.27 / 0.5.4 | API: `child(u32)`, `QueryMatch::captures()` |
| pyoxigraph (+ wcwidth en el lock) | 0.5.13 | 0.5.14 | el resto ya estaba al día |
| Prototipo web | — | todo a `latest` | `@xyflow/react` 13 (`useStore` → `useInternalNode`), vite 8, markdown-it 15, @astryxdesign 0.7.22, Playwright 1.65.2 |

Lo único que no está en la última: **lexical** queda en 0.52 (la última es 0.54) porque
`@astryxdesign/richtext` 0.7.22, la última, declara lexical `^0.52.0` como dependencia par.

## Bugs que destapó babashka 1.13.231

El sci nuevo rechaza `defn` con dos aridades de igual cantidad de parámetros. Antes la segunda
pisaba a la primera en silencio, así que la primera era código muerto:
- `kimun.lib.session.session/sync-engine!`: `[_host eng db]` y `[eng db opts]`; todas las
  llamadas usaban la segunda.
- `kimun.lib.declare.amend/redirect-form` y `rename-form`: la primera aridad delegaba a una de
  4 argumentos que no existe.

Quedan las aridades que se usaban. Los 162 namespaces de `src` cargan.

## Verificación

- `bb test`: 785 tests, 0 fallas (`bb-test.txt`).
- Adaptador semántico: 17 tests con Python 3.13 y el lock nuevo.
- Prototipo web: build ok; vitest 168 tests y Playwright 13 e2e, todos pasan.

## Después: un solo archivo (`versions.edn`)

Pedido de JP: «¿hay alguna forma de que quede declarado en un solo archivo?».

- `versions.edn` declara todas las versiones directas, y cada entrada que queda atrás lleva su
  razón en `:held`.
- `scripts/versions.clj` (`bb versions check|sync|outdated`):
  - `check` (sin red, lo corre `bb lint`) falla si un manifiesto no coincide; probado
    bajando pyoxigraph y Datalevin a mano;
  - `sync` escribe los manifiestos y regenera los locks (`cargo metadata`, `uv pip compile`,
    `npm install`); probado en un worktree con un cambio en cada ecosistema;
  - `outdated` consulta GitHub, el pod-registry, Maven, crates.io, PyPI y npm: 48 entradas,
    13 atrás, todas en `:held` (lexical), y Datalevin 1.2.12 anotado como «no instalable aún».
- `bb release --pin` escribe los hashes de babashka también en `versions.edn`.
