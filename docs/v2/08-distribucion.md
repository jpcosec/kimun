---
estado: vigente
posee: topología de repos, toolchain, bundles e instalación
fuentes: [bb.edn, release.edn, versions.edn]
al: 2026-12-24
---

# kimun — Distribución y topología

> Cómo se construye, empaqueta, publica e instala `kimun`; y la topología de repos que lo
> hace posible. CLI y envelope: `06`; estado y decisiones: `05`. Lo previsto pero no
> implementado se marca como pendiente, sin verbos en presente.

## 0. Nombres

| nombre | qué es | repo | pip / binario |
|---|---|---|---|
| **`kimun`** (Mapudungun *kimün*, saber) | este producto: kernel SLDB v2 y modelos, en Clojure/bb | `jpcosec/kimun`, local `~/proyectos/kimun` | binario `kimun`; el único estado local es el puntero opcional `.kimun/seen.edn` (`$KIMUN_STORE`/`--store`); no hay cliente pip `kimun` (`C2` diferida) |
| **`pron`** (Mapudungun, el cordel anudado de registro) | la base de conocimiento de provenance **y** el evaluador que la opera, en un paquete Python que depende de `sldb` y `kgdb`. **Vivo**: lo importa `kinesis` | `jpcosec/pron`, local `legos/pron` | pip `pron`, binario `pron` |

Reglas: el código se llama `kimun.*`; el paquete Python instalable de v1 es `pron`. El envoltorio
Python `python/kimun` es alpha (`18 §6`).

## 1. Topología de repositorios (procedimiento)

| paso | acción | estado |
|---|---|---|
| A1 | Un humano crea `github.com/jpcosec/kimun` vacío (gate de publicación, §6). `git clone -b refactor-target git@github.com:jpcosec/sldb.git tools/kimun && git branch -m main && git remote set-url origin git@github.com:jpcosec/kimun.git && git push -u origin main --tags`. La rama era un worktree del mismo repo: clonarla **preserva los 140 commits** sin `filter-repo`. Tras el push: environment `release` con *required reviewer* humano | hecho (S0) |
| A2 | En `tools/sldb`: tags `v1-frozen` (sobre `main`) y `v2-seed-2026-09` (sobre `refactor-target`); banner en su README: *frozen, superseded by kimun*; `git worktree remove tools/sldb-refactor-worktree` tras confirmar que `tools/kimun` tiene todo. `iso-lab/worktrees/sldb` se mantiene (pina v1). No se borra ninguna rama | hecho (S0) |
| A3 | kgdb: tag `v1-frozen`, CLI deprecado. Previsto: copiar los contratos pydantic (`contracts/{base,node,io}.py`, `query/language.py`) a `python/kimun/graph/` y reimplementar `graph.py` sin networkx. Hoy no existe `python/`. Lo muerto no se copia | pendiente (S6) |
| A4 | Previsto: copiar los 13 anchors de `pron` a `resources/grammar/` como gramática por defecto y traer `pron/.sldb` (el comando `migrate --from-v1` se borró el 2026-11-15). Hoy `resources/` no tiene `grammar/`. **No se borra código de `pron`**: sigue vivo | pendiente (S7) |

Regla: `pron` **no se toca desde aquí** (se desarrolla en paralelo, con `kinesis` como
consumidor); la migración se prueba sobre una copia en un directorio temporal, nunca in place.

## 2. Toolchain

| hecho | valor |
|---|---|
| host del CLI | **Babashka** para el cliente (`05` decisión 14); el servicio que corre los comandos, en la **JVM** (JP, 2026-12-23, mientras sea experimental). El kernel sigue siendo `.cljc`; la paridad Node queda en el drawer para la UI |
| política de lenguajes | decisión 19 (`05`): la lógica de alto nivel en Clojure (kernel `.cljc`, superficies, CLI); servicios nativos (Rust, C, Zig, Go…) solo si son portables y empaquetables por plataforma; plugins en cualquier lenguaje. Frontera documentada: procesos aparte con protocolo (pods) |
| versión pinada | `bb 1.13.219` (la instalada localmente; `release.edn` la fija) |
| JVM | **se exige** para ejecutar y no va en el paquete; la versión mínima es la que prueba CI (`kimun.service-link/min-java`). Para construir el jar del servicio hace falta además la CLI de Clojure |
| dependencias externas | Java (arriba). El cliente no trae otras: `cheshire`, `clj-yaml` y `babashka.fs` vienen en bb; las del servicio van dentro de su jar |
| Python | solo para `scripts/canon_oracle.py` (`bb oracle`) y el envoltorio `python/kimun` (`18 §6`) |

## 3. Tareas de `bb.edn`

| task | qué hace |
|---|---|
| `bb lint` | docstrings, librerías declaradas, bricks puros sin estado y manifiestos `pkg.edn` (`scripts/check_code.clj`) |
| `bb arch` | auto-indexa y valida `kimun/architecture.clj` (`scripts/check_arch.clj`: cada namespace en su brick y 0 ciclos; requiere pod tree-sitter, separado del `bb lint` rápido) |
| `bb kondo [--strict]` | valida `.clj-kondo/config.edn` y ejecuta `clj-kondo --lint components bases` si está instalado (regla L8; con `--strict` falla si falta el binario) |
| `bb test [filtro…]` | los tests que corren en Babashka: los del cliente (bricks de `projects/cli`) y los de `projects/kimun` que lanzan un script de bb (selección en `scripts/test_selection.clj`); depende de `lint`. La suite completa es `scripts/test_jvm.sh` (`19`) |
| `bb versions check\|sync\|outdated` | versiones directas declaradas una vez en `versions.edn` (`scripts/versions.clj`); `check` (el que corre `bb lint`) falla si un manifiesto se separa de `versions.edn` |
| `bb budget [args…]` | presupuesto de trabajo sobre `desk/` (`scripts/bench/desk_budget.py`): tiempos de lectura/consulta en frío, con residente y tras editar; sale 1 por encima del presupuesto |
| `bb coverage [args…]` | cobertura de namespaces y vars por anillo sobre `components/*/src/**/*.cljc` y `bases/*/src/**/*.cljc` (`scripts/check_coverage.clj`) |
| `bb oracle` | oráculo independiente en Python (`scripts/canon_oracle.py`) |
| `bb test-python` | pruebas Python bajo `tests/` (`unittest`: tabla de tareas de `bb.edn` y rutas de docs vivos); no forma parte de `bb test` |
| `bb wheel` | construye el wheel del cliente Python (`python/`, `18 §6`) en `target/python/` con `uv`; su versión sigue a `resources/VERSION` en forma PEP 440 (`python/tests/test_version.py`) |
| `bb semantic-env` | crea el venv del adaptador semántico (`adapters/semantic/.venv`) e instala sus dependencias fijadas; `kimun.semantic-engine.process` lo usa (`python -m kimun_semantic`) |
| `bb embeddings-env` | crea el venv del adaptador opcional de embeddings (`adapters/embeddings/.venv`, fastembed + modelo multilingüe); con él activo `search-terms` rankea por embeddings (`:ranker "embedding"`), `KIMUN_EMBEDDINGS=0` lo apaga |
| `bb lean` | compila las pruebas Lean 4 de `formal/lean` (invariantes de los compiladores deterministas; sin `sorry`) |
| `bb cli <args>` | ejecuta `kimun.cli.main/-main` (base `cli`, desarrollo; `bin/kimun` es su envoltorio) |
| `bb pod` | `cargo build --release` del pod tree-sitter en `pods/treesitter/` (capa M, decisión 29); en runtime lo resuelve el lookup de §4 (`KIMUN_POD` → caché de usuario → dev → `lib/` del bundle) |
| `kimun pod install [--version V]` · `kimun pod path` | instala el pod de la release en la caché de usuario `~/.kimun/pods/<versión>/<plataforma>/` (verificado contra `SHA256SUMS` y `MANIFEST.edn`) o dice qué pod resuelve el lookup y por qué (§4); es la vía de un proyecto que vendoriza kimun |
| `bb release [--platforms p…] [--out d] [--jar j] [--service-jar j] [--local-bb] [--pin] [--without-pod]` | `scripts/release.clj`: reconstruye los dos jars salvo el que se le pase; descarga el `bb` pinado por plataforma y comprueba su sha256 (o usa el local con `--local-bb`, para tests), monta `dist/`, comprime y firma con `SHA256SUMS`; `--pin` reescribe los sha256 de `release.edn`. `bb release --build-jars DIR` solo arma los jars |

Los jars salen de dos projects de Polylith y estampan `resources/git-sha`. `lib/kimun.jar` es el `bb uberjar` de
`projects/cli` (el cliente, sin componentes del dominio). `lib/kimun-service.jar` junta en un solo jar los fuentes,
recursos y librerías de `projects/service` (su `clojure -Spath`) y se corre con `java -jar`.

- **Clases compiladas.** El build compila todo namespace de los `src` de `projects/service` y mete las
  clases en el jar, con fecha posterior a la de su fuente (si no, Clojure recompila); sin eso, cada
  servicio compila kimun desde fuente al partir. Un namespace que no compila aborta el build, y una
  clase que ya trae su librería es la de la librería. La JVM que compila usa un hash de identidad
  constante para que dos builds den el mismo jar (`scripts/release.clj`, `compile-kimun!`;
  `release_test`). Un checkout de desarrollo corre desde fuentes.
- **Caché de lectura.** Lo que emiten los `(reading …)` se guarda en `<raíz>/.kimun/reading-cache/`
  si el proyecto tiene `.kimun/`; si no, en `$XDG_CACHE_HOME/kimun/reading-cache/<hash de la raíz>/`
  (`~/.cache` sin la variable): leer nunca crea `.kimun/`. La clave lleva el contenido del archivo,
  el lector con sus declaraciones y el build de kimun y del pod; los lectores `:ids` no se guardan.
  `KIMUN_NO_READING_CACHE=1` la apaga. Se puede borrar cuando se quiera
  (`kimun.source-reading.cache`).

## 4. Layout de release y launcher

```
dist/kimun-2.0.0-alpha.1-linux-amd64/
  bin/kimun          ; launcher POSIX
  bin/kimun.cmd      ; launcher Windows
  lib/bb                 ; babashka pinado (bb.exe en windows)
  lib/kimun.jar          ; uberjar del cliente, lo corre lib/bb
  lib/kimun-service.jar  ; el servicio, lo corre el Java de la máquina
  lib/kimun-service.jar.sha256 ; identidad de su build, la que compara el cliente
  lib/pod-kimun-treesitter   ; pod tree-sitter de la capa M (.exe en windows)
  adapters/semantic/     ; código Python del adaptador semántico y sus requirements, sin venv
  VERSION                ; 2.0.0-alpha.1
  LICENSE
dist/kimun-2.0.0-alpha.1-linux-amd64.tar.gz     (.zip en windows)
dist/SHA256SUMS
```

```sh
#!/bin/sh
SELF="$0"                                   # sigue symlinks: ~/.local/bin/kimun -> <bundle>/bin/kimun
while [ -h "$SELF" ]; do
  LINKDIR="$(cd "$(dirname "$SELF")" && pwd)"
  SELF="$(readlink "$SELF")"
  case "$SELF" in /*) ;; *) SELF="$LINKDIR/$SELF" ;; esac
done
DIR="$(cd "$(dirname "$SELF")/.." && pwd)"
KIMUN_POD="$DIR/lib/pod-kimun-treesitter"; export KIMUN_POD
KIMUN_SEMANTIC_ADAPTER="$DIR/adapters/semantic"; export KIMUN_SEMANTIC_ADAPTER
exec "$DIR/lib/bb" --jar "$DIR/lib/kimun.jar" -- "$@"
```

- El pod se resuelve por un lookup determinista, el mismo en todo lector
  (`kimun.tree-sitter.interface/lookup-pod`): **(a)** `$KIMUN_POD`; **(b)** la caché de
  usuario `~/.kimun/pods/<versión-kimun>/<plataforma>/pod-kimun-treesitter`; **(c)** el build de
  desarrollo `pods/treesitter/target/release/…` de este checkout; **(d)** el `lib/` del bundle
  junto al `bb` en ejecución (`<dir del bb>/../lib/…`). El launcher del bundle lo apunta vía (a)
  (`KIMUN_POD="$DIR/lib/…"`), así que dentro de un bundle (a) y (d) son el mismo pod. Sin pod en
  ningún sitio, leer Markdown sigue siendo `:markdown/parser-unavailable`, ahora nombrando en el
  mensaje (y en `:looked`) cada lugar mirado y el comando de instalación.
- **Vendorizar kimun (2026-12-14).** Un proyecto que vendoriza el código de kimun (`bb
  vendor-update`) no tiene ni el build de desarrollo ni el `lib/` de un bundle, así que antes no
  había forma soportada de conseguir el pod y Markdown no se podía leer (decisión 13). Ahora:
  `kimun pod install [--version V]` baja el bundle de la release para esta plataforma de GitHub
  (`gh` si está, si no `curl`), lo verifica contra el `SHA256SUMS` de la release, extrae solo
  `lib/pod-kimun-treesitter` en un temporal, comprueba su sha256 contra el `:pod :sha256` del
  `MANIFEST.edn` del bundle, y solo entonces lo instala en la caché (b) — nada se instala si una
  verificación falla (`:pod/verify-failed` 3, `:pod/download-failed` 7, `:pod/usage` 6).
  `kimun pod path` imprime qué pod resuelve el lookup y por qué (`:candidates` con el `:exists?`
  de cada lugar). La alternativa manual sigue siendo fijar `KIMUN_POD`; desde un `bb` propio,
  `(kimun.tree-sitter.interface/install-pod! {:version "…"})` hace lo mismo sin pasar por
  la CLI. Un bundle `--without-pod` tampoco lee Markdown tal cual, pero su `kimun pod install`
  rellena la caché y a partir de ahí sí.
- Un bundle lleva el pod
  compilado **para su plataforma** o el build falla (exit 2, dice qué falta): las únicas fuentes
  son `target/pods/<plataforma>/` (staging de CI) y, solo si la plataforma es la de esta máquina,
  el build de desarrollo; nunca el binario de otra plataforma. `--without-pod` construye un
  bundle sin pod a propósito: su `MANIFEST.edn` dice `:pod nil` y su launcher quita
  `KIMUN_POD`; **nota (2026-12-01, decisión 13):** Markdown se lee solo con el pod, así que ese
  bundle no lee Markdown (`:markdown/parser-unavailable`) hasta que `kimun pod install` rellene la caché; ya no hay `KIMUN_PARSER`. `MANIFEST.edn` registra siempre el sha256 de lo empaquetado;
  `release.edn` `:pods` `:sha256` se verifica solo si no es `nil` (hoy lo es, aunque
  `v2.0.0-alpha.2` ya publicó bundles con pod: sus hashes no se fijaron en `release.edn`). `bb release` hace smoke de `version` a través del pod empaquetado (solo en la
  plataforma de la máquina). `--local-bb` solo vale para la plataforma de la máquina.

- SHACL, SPARQL y OWL corren en Python. El bundle trae el código del adaptador, no el intérprete: hay
  que apuntar `KIMUN_SEMANTIC_PYTHON` a un Python con los paquetes de `adapters/semantic/requirements.txt`.
  Sin él, `:semantic/unavailable` dice si falta el código o el intérprete. Cambiar la variable vale
  desde la llamada siguiente: cada intérprete tiene su propio residente.
- Instalación típica: `ln -s <bundle>/bin/kimun ~/.local/bin/kimun`; el launcher resuelve el enlace (test `release_test`, caso symlink).
- El cliente arranca el servicio de `lib/kimun-service.jar` con el `java` de `JAVA_HOME`, o si no está
  definido el del `PATH`. Sin él, o si es anterior al mínimo, el comando falla con `resident/no-java`
  (`06`). `--version`, `--help` y `resident` no lo necesitan.
- El `--` es obligatorio: sin él `bb` se queda con `--version`, `--help` y `version` y responde por sí mismo.
- El launcher no toca `PATH` ni variables: un tarball descomprimido en cualquier ruta
  funciona en una máquina sin `bb` (con Java) (test `release_test/tarball-runs-without-bb-on-path`).
- `resources/VERSION` es la única fuente de la versión: `kimun --version` la lee del
  classpath y `bb release` la copia a `VERSION`; un desajuste con `release.edn` aborta el release.
- Arranque medido en `release_test`: < 500 ms para `--version`.

## 5. `release.edn` y matriz de plataformas

```clojure
{:version   "2.0.0-alpha.1"
 :bb        "1.13.219"
 :platforms [:linux-amd64 :linux-aarch64 :macos-amd64 :macos-aarch64 :windows-amd64]
 :sha256    {:linux-amd64 "…" :linux-aarch64 "…" :macos-amd64 "…" :macos-aarch64 "…" :windows-amd64 "…"}
 :pods      {:linux-amd64 {:asset "pod-kimun-treesitter-linux-amd64" :bin "pod-kimun-treesitter" :sha256 nil}
             …}}
```

`:pods` nombra el pod tree-sitter de cada plataforma; en `release.edn` su `:sha256` sigue en
`nil` (la release `v2.0.0-alpha.2` publicó los pods como assets; `--pin` solo fija pods staged
por CI).

| plataforma | asset de bb | archivo | notas |
|---|---|---|---|
| linux-amd64 | `babashka-<v>-linux-amd64-static.tar.gz` | tar.gz | la que prueba CI |
| linux-aarch64 | `…-linux-aarch64-static.tar.gz` | tar.gz | |
| macos-amd64 | `…-macos-amd64.tar.gz` | tar.gz | |
| macos-aarch64 | `…-macos-aarch64.tar.gz` | tar.gz | |
| windows-amd64 | `…-windows-amd64.zip` | zip | launcher `bin/kimun.cmd` |

Los sha256 se fijan una vez con `bb release --pin` contra los assets de GitHub de babashka y
se revisan en el diff del commit; un asset cuyo digest no coincide aborta el build.

## 6. Workflows y gobernanza

- `.github/workflows/ci.yml` (push y PR): compila el pod (`bb pod`), crea el entorno del
  adaptador semántico (`bb semantic-env`) y corre sus tests pytest; luego `bb lint`,
  `bb test`, `bb test-python` y `bb oracle`; smoke del bundle local
  (`bb release --local-bb --platforms linux-amd64`, descomprimir y, sin `bb` en `PATH`, correr
  `bin/kimun --version` y un comando contra su servicio). La suite completa y `poly check`
  van en el job `jvm`.
- `.github/workflows/release.yml` (tag `v*` y `workflow_dispatch` con `platforms`):
  - job `pod`: matriz de las 5 plataformas (`linux-amd64`, `linux-aarch64`, `macos-amd64`,
    `macos-aarch64`, `windows-amd64`) compila el pod de cada una y lo sube como artefacto.
  - job `build` (necesita `pod`): baja los pods a `target/pods/<plataforma>/`, corre
    `bb semantic-env` + pytest del adaptador, `bb lint && bb test && bb test-python &&
    bb oracle`, exige en tag que `${GITHUB_REF_NAME}` sea `v$(resources/VERSION)`, construye
    los bundles con `bb release --platforms "$plats" --out dist` (por defecto las 5; sin pod
    de una plataforma el build falla), verifica que el bundle linux-amd64 lleve su pod y corra
    (`MANIFEST.edn`, pod ejecutable, `--version` con el envelope de kimun) y sube `bundles`.
  - job `publish` (solo en tag): baja `bundles` y crea la GitHub Release con los tar.gz/zip y
    `SHA256SUMS`; está protegido con `environment: release`, cuya regla es un *required
    reviewer* humano.
- Por qué el gate: la regla ID-5 de `hum-ecosystem`
  (`core/knowledge/protocols/house_rules.md:63`) exige aprobación
  humana para lo que sale de la topología —*published artifacts* incluidos—; el build es
  reversible, la publicación no.
- El repo nuevo también es un artefacto publicado: A1 lo crea un humano.

## 7. Instalación local y pendientes

**Local (hoy).** Descomprimir el tarball y enlazar `bin/kimun` en `~/.local/bin`, o usar
`~/proyectos/kimun/bin/kimun` (dev, requiere `bb` local). El editable pip `pron` (desde
`legos/pron`) **se queda**: es otra herramienta (§0) y no choca con nada de `kimun`.
`sldb` v1 **sigue en PATH** y `.sldb/` coexiste con `.kimun/`.

**iso-lab (repo aparte).** Previsto: el `bb` pinado por `release.edn` (mismo sha256) en la
imagen base y `kimun` en su `manifest.yaml`; este checkout no tiene `docker/` ni
`manifest.yaml`.

**Envoltorio Python.** Su contrato y su estabilidad (alpha) están en `18 §6`; el camino estable fuera de Clojure es `subprocess` + envelope (`06`).
