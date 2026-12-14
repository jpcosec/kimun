# Spec final y roadmap de producción: superficies y operación

Autor: Claude (Fable 5.1). Fecha: 2026-10-13. Solo lectura: no se ejecutaron suites ni se cambió
producto. No se asume resuelta D0 ni D-G; donde el contrato depende de ellas se marca **DUEÑO**.

Etiquetas (una por fila, como pide `produccion/README.md`):
**CÓDIGO** existe en código, con ruta · **CONTRATO** existe como contrato escrito en `docs/v2` ·
**AUSENTE** diseño no escrito en ningún documento · **PROPUESTA** lo que este informe propone ·
**EVIDENCIA** falta prueba o registro · **DUEÑO** decisión pendiente (D0, D-G u otra).

Fuentes: `AGENTS.md`; `docs/v2/06`, `07`, `08`, `10 §6–§8, §11`, `11`, `13`, `14` (§11, §13,
§18–§21); `concilio/v2-review/{pi-core,agy-order,impacto-y-secuencia,claude-product,discusion}.md`;
código: `cli/main.cljc`, `cli/store.cljc`, `cli/errors.cljc`, `cli/out.cljc`, `cli/commands/
{serve,stores,adapters,models,migrate,include}.cljc`, `surface/http.cljc`, `surface/http/
{routes,views}.cljc`, `surface/diagnostics.cljc`, `surface/include.cljc`, `host/fs_store.cljc`,
`host/treesitter.cljc`, `scripts/release.clj`, `release.edn`, `.github/workflows/{ci,release}.yml`,
nombres de tests en `test/kimun/{cli/release_test,cli/stores_test,cli/diagnostics_test,surface/
http_test,parity/durability_test}.cljc`.

## 0. Tesis

Lo que hoy existe es un **producto local de un solo usuario y un solo proceso escritor**, con
contratos de CLI y HTTP bien definidos, verificación de integridad fuerte y una ventana de caída
documentada. Lo que falta para llamarlo "producción" no es código del kernel: es (a) el contrato
de versión del envelope y del include, (b) la política de migración entre formatos, (c) la
superficie HTTP pensada para más de un cliente, (d) observabilidad mínima, (e) release
reproducible con pod, y (f) gates que hoy no se ejecutan en CI. Y, por encima de todo, **D0 cambia
los ids que la CLI y HTTP exponen**: no hay spec "final" de superficies hasta D0.

## 1. CLI y envelope

| requisito | etiqueta | dónde |
|---|---|---|
| Un envelope por comando, `:ok/:error/:exit`, `--format json\|edn\|text\|md\|yaml\|ast` | CÓDIGO + CONTRATO | `cli/out.cljc`, `06 §1` |
| Tabla de códigos de salida 0–7, 70; mapa `:type`→exit | CÓDIGO + CONTRATO | `cli/errors.cljc`, `06 §1` |
| Stacktrace nunca en el envelope; solo con `--debug` a stderr | CÓDIGO | `cli/main.cljc:196-201`, `errors.cljc:66` |
| Descubrimiento del store: `--store` > `$KIMUN_STORE` > walk-up; alias de enlace | CÓDIGO + CONTRATO | `cli/store.cljc:77-100`, `06 §2`; tests `stores_test` (discovery, env, alias) |
| `--wait` / `store/busy` (fail-fast o esperar el lock) | CÓDIGO + CONTRATO | `cli/store.cljc:102-111`, `fs_store.cljc` `with-store-lock`, `10 §7` |
| Versión del **esquema** de `:data` por comando | AUSENTE | ningún campo `:schema-version` en el envelope; `/schema` es v1-shaped (`routes.cljc:185`) |
| Golden envelopes por subcomando | EVIDENCIA | solo 3 (`test/fixtures/cli/s0/{init,check,version}.json`) para 21 grupos |
| Ids de nodo/árbol/arista en `:data` como identificadores estables para consumidores | DUEÑO (D0) | `14 §21`; cualquier cliente que persista `:tree`/`:root`/ids de aristas depende de K1 |
| Nombre de documento = stem; K8 lo cambia a ruta | CONTRATO vigente + DUEÑO (orden K8/K2a) | `13 §1`, `12 §1` K8 |

**PROPUESTA.** Antes del primer tag: `:schema-version` en el envelope (o `:kimun {:version
:schema}`), documentar que los ids son **opacos** hasta D0, y congelar un golden por subcomando
de `docs`, `models`, `find`, `fields`, `stores`.

## 2. HTTP (`serve`)

| requisito | etiqueta | dónde |
|---|---|---|
| Un handler Ring sobre `cli.main/run`; rutas como datos; status desde `:exit` | CÓDIGO + CONTRATO | `surface/http.cljc` `status-of`, `handler`; `routes.cljc:180-254`; `06 §4` |
| Bind por defecto `127.0.0.1:8787`; `--host` para exponer | CÓDIGO | `serve.cljc` spec, `http.cljc` `start!` |
| Bearer token (`--token` o `$KIMUN_SERVE_TOKEN`), comparación en tiempo constante, 401 antes de enrutar, OPTIONS exento | CÓDIGO | `http.cljc` `authorized?`, `constant-time=`, `handler`; tests `http_test` (token, env var, writes bloqueados) |
| CORS opt-in con `Access-Control-Allow-Origin: *` | CÓDIGO | `http.cljc` `cors-headers` |
| Escrituras serializadas dentro del proceso (`:write?` + `locking`) | CÓDIGO | `http.cljc` `call-route` |
| 404/405/400 con envelope; método ≠ GET/POST ⇒ 405 | CÓDIGO | `http.cljc` `handler`; tests |
| Autorización por **rol** (lectura vs escritura), varios tokens, revocación | AUSENTE | un solo token da lectura y escritura |
| Límite de tamaño de cuerpo, rate limit, timeouts | AUSENTE | `parse-json-body` lee el body entero; sin límites |
| TLS | AUSENTE (por diseño local) | `08 §7` no lo prevé; un proxy sería la vía |
| Rutas v1-shaped (`/schema`, `/graph`, `/lint`, `/ast`, `/save` batch) con claves que cambian de nombre | CONTRATO (desviación declarada) | `tests/parity-v1.md` "Rutas HTTP" |
| `POST /save` recibe `{changes: [{id action model payload expected}]}` y delega en comandos | CÓDIGO; validación de `path` en `docs create --path` **P** no verificada aquí | `views.cljc:162-174` |
| Log de acceso (quién, qué ruta, qué actor) | AUSENTE | `serve` imprime una línea de banner y nada más |

**PROPUESTA.** Para un despliegue multiusuario: (1) dos tokens o un token con scope
`read\|write`; (2) `--max-body` y timeout de http-kit; (3) log de acceso en una línea JSON por
request a stderr; (4) `--host 0.0.0.0` solo con token obligatorio (rechazar bind no-loopback sin
token). Ninguna de estas cuatro depende de D0.

## 3. Store: concurrencia, caídas, integridad, upgrade

| requisito | etiqueta | dónde |
|---|---|---|
| Objetos write-once; `commit-tx!` bajo `FileChannel.lock` + monitor JVM; heads por temp+`ATOMIC_MOVE`; log y heads cambian juntos | CÓDIGO + CONTRATO | `fs_store.cljc` `commit-tx!`, `write-atomic!`; `10 §7`; tests `closed_gaps_test` (4 escritores, otro proceso con lock) |
| Ventana de caída clasificada (`:clean/:uncommitted/:inconsistent`); el siguiente commit trunca la cola; `verify` la informa como `:uncommitted-tail` | CÓDIGO + CONTRATO | `store/log-tail`, `fs_store.cljc` `tail-lines`/`truncate!`; `10 §7` |
| **Sin `fsync`**: cubre muerte de proceso, no corte de energía | CONTRATO (límite declarado) | `10 §7` último párrafo |
| `open` sin replay; `check` = open + verify de todo lo alcanzable + cola del log; `verify` = replay completo | CÓDIGO + CONTRATO (`06:82,307` contradice: ver concilio) | `10 §6`; `stores.cljc` `check`/`verify` |
| Caché de objetos **sin tope** por instancia de backend | CÓDIGO (medido en 800 docs) | `fs_store.cljc` docstring; riesgo para `serve` de larga vida: un proceso que atiende muchos requests no libera (cada request abre su backend, mitigado) |
| Diagnóstico por documento con categoría y acción; `health` ⇒ `ok\|degraded\|needs-human` | CÓDIGO + CONTRATO | `surface/diagnostics.cljc`; `06 §3`; tests `diagnostics_test` |
| `stores update` repara solo lo "safe" en UNA revisión | CÓDIGO | `stores.cljc` `update-store`; test `update-composes-one-revision…` |
| Upgrade 1→2 en directorio hermano con backup y `verify-full`; 2→3 en sitio; 3→4 = rebuild | CÓDIGO + CONTRATO | `10 §8`, `10 §11`, `stores.cljc` `upgrade-store` |
| Política de migración 4→5 (K1/K2a cambian ids) | DUEÑO (los cuatro informes de v2-review proponen rebuild; decisión 18 lo permite) | `pi-core.md §6.8`, `discusion.md §3` |
| Commit antes de `spit` del archivo fuente (F25/C1) | CÓDIGO (hecho) · severidad EVIDENCIA (sin prueba de fallo) | `fields.cljc:181-187`, `docs.cljc:118-124`; `12 §1` C1 |
| Backups: `include build --rebuild` mueve a `.kimun.bak-<marca>`; upgrade deja `.format-1-<marca>` | CÓDIGO | `include.cljc:404`, `10 §8` |
| GC / informe de inalcanzables | CONTRATO pendiente | `12 §1` K5, Board task |
| Contrato de parse como digest (`parser-version "1"` fijo) | CONTRATO pendiente (K6) | `host/store_cache.cljc`; `12 §1` K6 |

**PROPUESTA.** (1) Declarar en `08 §7` o en un `OPERATIONS.md` la **matriz de durabilidad**:
proceso muerto ✔, energía ✘, disco lleno ?, NFS ?; añadir `fsync` opcional (`--durable`) si alguna
vez hay despliegue en servidor. (2) F25 como tarea con prueba de fallo inyectado (ya pedido por
agy/Pi). (3) `stores health --json` como **sonda de liveness** documentada (ya devuelve
`:status`); mapear a exit 0/1/2 para orquestadores.

## 4. Include y hooks

| requisito | etiqueta | dónde |
|---|---|---|
| `kimun.include.edn` v1: `:store {:path :git}`, `:models`, `:documents {:glob :model :force}`, `:force`, `:exclude`; cada regla exige `:model` | CÓDIGO + CONTRATO | `surface/include.cljc:86-105`; `13 §1` |
| `include check [--staged]`, `gitignore --write` (bloque gestionado), `hook --install\|--uninstall` (encadena hook ajeno), `build [--rebuild]`, `status` | CÓDIGO + CONTRATO | `cli/commands/include.cljc`; `13 §2`; tests `include_test` |
| Hook pre-commit ejecuta `bin/kimun include check --staged` | CÓDIGO | `13 §2`; depende de `bb` en PATH del commit (dev) o del launcher del bundle |
| Formato 2: documentos genéricos, perfil por store, dos modelos por documento, nombres por ruta | AUSENTE (ningún doc lo especifica) + DUEÑO (dónde vive el perfil) | `claude-product.md §6`; `14 §18.5` |
| Lectura de include v1 por un kimun v2 | EVIDENCIA (no hay v2) | — |
| `:git :track` (store versionado) probado en un repo real | EVIDENCIA | `13 §1` lo admite; este repo usa `:ignore`; no vi test de `:track` con git (P) |

**PROPUESTA.** `:include/version 2` solo cuando spec 16 fije el perfil; mientras, documentar en
`13` que v1 es el único contrato que un adoptante escribe a mano y que v2 lo leerá.

## 5. Adapters y Python

| requisito | etiqueta | dónde |
|---|---|---|
| Protocolo 1 (`--describe`, JSON determinista, exit 0/1/2/3), planificador puro, `sync` con adopción/untrack, alias v1 | CÓDIGO + CONTRATO | `surface/adapters.cljc`, `cli/commands/adapters.cljc`, `11 §2–§7` |
| Proceso hijo con `PYTHONDONTWRITEBYTECODE=1`, cwd del contexto, intérprete `$KIMUN_ADAPTER_PYTHON` | CÓDIGO | `adapters.cljc:99-108` |
| `--output` relativo a la raíz; absoluto o `..` rechazado; `--architecture-spec` canonicalizado dentro del proyecto | CONTRATO + CÓDIGO (parcial: canonicalize en :156; rechazo de `..` en `--output` **P**) | `11 §7.1`; `adapters.cljc:149-158` |
| `argparse-cli`/`click-cli` **importan y ejecutan** la fábrica del proyecto; `--from-python` y `migrate` importan clases v1 | CÓDIGO (por diseño) | `11 §9.2–9.3`; `models.cljc:58-68`; `migrate.cljc:141-142` |
| Aislamiento del proceso hijo (sandbox, límites de memoria/tiempo) | AUSENTE | solo `memcap` manual en `AGENTS.md` |
| Runtime Python como dependencia declarada del bundle | AUSENTE en `08 §2` ("ninguna") | contradice `11 §2` |
| Tests Python (`python/tests`) en CI | EVIDENCIA parcial | `ci.yml` instala Python 3.12; `adapters/python_unittest_test.cljc` los corre desde `bb test` (P) |

**Seguridad operativa (hecho de diseño, no bug).** `adapters sync --factory`, `models define
--from-python` y `migrate --from-v1` ejecutan código del proyecto escaneado con los privilegios
del usuario. Es el mismo modelo que v1 y que cualquier build tool, pero debe decirse en `11` y en
el README: **no ejecutar adapters sobre repositorios no confiables**. Vía HTTP, `serve` **no**
expone `adapters` ni `migrate` (`routes.cljc`): bien; mantenerlo así es un gate.

## 6. Distribución, release y CI

| requisito | etiqueta | dónde |
|---|---|---|
| `bb jar` (uberjar + `git-sha`), `bb release` (bb pinado con sha256, launcher, pod, `SHA256SUMS`), `--local-bb`, `--pin` | CÓDIGO + CONTRATO | `scripts/release.clj`; `08 §3–§5` |
| Launcher sigue symlinks, exporta `KIMUN_POD`, `--` obligatorio; arranque < 500 ms | CÓDIGO + EVIDENCIA | `release_test` (tarball sin bb, symlink); `08 §4` |
| `resources/VERSION` única fuente; desajuste con `release.edn` aborta | CÓDIGO | `release.clj -main`, `release_test` |
| CI: lint, test, oracle, jar smoke, bundle local linux | CÓDIGO (8 corridas verdes al 2026-10-09) | `ci.yml` |
| CI **sin pod**: tests de pod se saltan; bundle de CI sin pod | EVIDENCIA | `bb.edn` task `test`; `release.clj` "bundled without it" |
| Pods sin sha256 (`nil` ×5); `bb release` sin `--local-bb` no aborta por pod sin pin | CÓDIGO (comportamiento) | `release.edn:27-45`; `release.clj` `bundle!` (solo compara si `expected`) |
| Release workflow: tag `v*` = `resources/VERSION`, `environment: release` con revisor humano | CÓDIGO | `release.yml`; `08 §6` |
| Tag publicado, release en GitHub, `dist/` | EVIDENCIA (ninguno) | `git tag`, `gh release list` |
| Compilación del pod por plataforma (cross) | AUSENTE | `08 §4` habla de "staging de CI" `target/pods/<plat>/` que ningún workflow produce |
| Firma de artefactos (sigstore/GPG) más allá de `SHA256SUMS` | AUSENTE | — |
| CHANGELOG / notas de versión | AUSENTE (`generate_release_notes: true` en el workflow) | `release.yml` |
| Cliente Python / wheels | CONTRATO pendiente (C2) | `08 §7`, `06 §6` |

**PROPUESTA (orden por dependencias, sin prioridad).** (1) job de CI que construya el pod
(`cargo`, linux-amd64) y lo deje en `target/pods/linux-amd64/`; (2) `bb release --pin` con ese
pod; (3) decidir y documentar si el alpha sale **sin pod** para las otras cuatro plataformas
(hoy caería a `parse-native`, que es el oráculo: funcional); (4) solo entonces tag `v2.0.0-alpha.1`.
Y **no publicar** mientras D0 pueda cambiar los ids expuestos: una release congela una API.

## 7. Observabilidad

| requisito | etiqueta | dónde |
|---|---|---|
| Envelope como única salida; `--debug` para stacktrace | CÓDIGO | `cli/main.cljc`, `errors.cljc` |
| `journal show` como historial auditable (actor, revisión, operación, documentos) | CÓDIGO + CONTRATO | `06 §3` journal |
| `stores health` como veredicto con acciones | CÓDIGO | `diagnostics.cljc` `health` |
| `bb test` imprime tiempos por namespace | CÓDIGO | `bb.edn` |
| Log estructurado de operaciones (CLI y HTTP), nivel de log, correlación request↔revisión | AUSENTE | `grep println src/` solo da banner de serve y aviso de rebuild |
| Métricas (duración de comandos, tamaño del store, nº objetos) exportables | AUSENTE (`bb store-size` es manual) | `scripts/store_size.clj` |
| Trazabilidad "qué versión de kimun escribió esta revisión" | CÓDIGO parcial: `:engines` en la revisión; `git-sha` en el jar | `02 §5`; `resources/git-sha` |

**PROPUESTA.** Mínimo viable sin tocar el kernel: (1) `KIMUN_LOG=json` que haga a `cli.main/run`
emitir una línea JSON a stderr por comando `{ts cmd store actor revision ms exit}`; (2) `serve`
reutiliza la misma línea por request con `route` y `status`; (3) registrar `kimun/version` y
`git-sha` en `:engines` de cada plan (hoy solo nombre de motor, P).

## 8. Migración y adopción

| cuestión | etiqueta | nota |
|---|---|---|
| `migrate --from-v1` idempotente, por buckets, 1.551 docs en 71 s | CÓDIGO + EVIDENCIA (formato 2/3) | `06 §3`, `05 §2`, `runs/parity/` |
| Consumidores de v1 siguen en v1 | CONTRATO (decisión 18) | `12 §2` |
| Stores existentes de kimun: ninguno fuera del desk (vacío) | CÓDIGO/EVIDENCIA | `12 §2`, `kimun.include.edn` |
| Adopción por un repo nuevo: `stores init` + `include` v1 + modelos template v1 | CÓDIGO; pero **spec 16 los reemplaza** | `07` cabecera, `14 §18.7` |
| Cambio stem→ruta (K8), ids (K1), modelos (M1) | DUEÑO + CONTRATO pendiente | cualquier adoptante antes de eso migra dos veces |

**Riesgo de adopción principal.** Hoy un adoptante escribiría modelos template v1 y nombres por
stem que la dirección ya declaró superados. Mientras no exista spec 16 e include v2, la adopción
externa debe declararse **experimental** en README, o limitarse a `docs ingest` + `find` +
`journal` (la parte sin modelos, que D0 también puede tocar en ids pero no en semántica).

## 9. Gates verificables para llamar "producción" a las superficies

Cada gate nombra qué lo prueba. Ninguno exige resolver D0 salvo donde se indica.

| # | gate | cómo se verifica | estado |
|---|---|---|---|
| G1 | `bb lint && bb test && bb oracle` verdes **con pod** en CI | job de CI con `cargo build` + aviso "pod: available" en el log | EVIDENCIA (solo local) |
| G2 | log de la corrida que respalda `05 §2` en `runs/subagents/<run>/validation.log` | fichero presente con `{:test :pass :fail 0}` | EVIDENCIA |
| G3 | envelope con `:schema-version`; golden por subcomando de `docs/models/find/fields/stores` | `test/fixtures/cli/` ≥ 1 por subcomando; `golden_test` | AUSENTE |
| G4 | `serve` rechaza bind no-loopback sin token; tiene límite de cuerpo y log de acceso | `http_test` nuevos | AUSENTE |
| G5 | F25: fallo de I/O inyectado tras `commit!` deja el store consistente o revierte; edición concurrente detectada por before-image | test de fallo inyectado (agy §5.2) | EVIDENCIA |
| G6 | K6: cambiar `parser-version` no produce `:edited` falso; `parser-unavailable` distinguible | `diagnostics_test` con pod ausente y con digest distinto | CONTRATO pendiente |
| G7 | `release.edn` con sha256 de pod para linux-amd64; `bb release` sin `--local-bb` reproducible dos veces con el mismo `SHA256SUMS` | corrida de CI `release.yml` sobre un tag de prueba | AUSENTE |
| G8 | `include` v1 leído por la versión que introduzca v2; `:git :track` probado con git real | `include_test` | EVIDENCIA |
| G9 | matriz de durabilidad escrita (`08 §7` u `OPERATIONS.md`) y probada: kill -9 durante commit ⇒ `stores verify` ok + `:uncommitted-tail` | test existente de cola + test de proceso externo matado (P) | CONTRATO parcial |
| G10 | ids expuestos declarados opacos o estables | depende de D0 | DUEÑO |
| G11 | `adapters`/`migrate`/`--from-python` documentados como ejecución de código del proyecto; nunca expuestos por HTTP | revisión de `routes.cljc` + párrafo en `11`/README | CÓDIGO (rutas) + AUSENTE (doc) |
| G12 | `stores health` como sonda con exit 0/1/2 documentado | `diagnostics_test` + `06` | PROPUESTA |

## 10. Qué requiere el "spec final" de superficies (y por qué no es final hoy)

1. **Contrato base pendiente de D0**: ids en `:data`, nombres (K8), estados de anclaje
   (`:external`, F2). Hasta D0, el spec de superficies solo puede fijar **forma** (envelope,
   exit codes, rutas) y declarar **opacos** los valores.
2. **Spec 16 ausente**: modelos de anclaje/generación, perfil genérico, include v2, destino de
   `--force`/`strict-roundtrip`/`--backfill`, forma de `:data` de `models`/`docs list`
   (`claude-product.md §3, §6`).
3. **Operación ausente**: observabilidad, límites de `serve`, matriz de durabilidad, política de
   migración 4→5 (rebuild declarado), toolchain real (Rust para el pod, Python para adapters).
4. **Evidencia ausente**: pod en CI, release ejercida, goldens, pruebas de fallo (F25), log de la
   suite.

Lo que **sí** puede cerrarse ahora sin D0 ni G: §2 propuestas HTTP, §6 (1)–(3), §7 mínimo viable,
G1–G9, G11–G12, y la documentación de `08 §2`/`11`/README sobre Python y ejecución de código.

## 11. Preguntas para el dueño (no resueltas aquí)

1. ¿`serve` es una superficie de producción (multiusuario, remoto) o una conveniencia local para
   las UIs de `12 §2`? Cambia si vale la pena rol/scope, límites y log de acceso.
2. ¿El alpha puede publicarse sin pod en macOS/Windows (cayendo a `parse-native`)?
3. ¿Se declara el bundle como "requiere Python 3 para `adapters` y `--from-python`"?
4. ¿Se congela la publicación hasta D0, o se publica un alpha con ids declarados opacos?

## 12. Hallazgos de producto y operación (resumen para el cierre)

Cada línea lleva etiqueta y ruta. **NV** = no verificado en esta sesión (afirmación de
distribución o de CI que no puede comprobarse sin ejecutar).

1. **Las superficies tienen contrato de forma, no de contenido.** Envelope, exit codes, rutas
   HTTP y protocolo de adapters están escritos y en código (`06 §1, §4`, `11 §2–§5`,
   `cli/out.cljc`, `http.cljc`, `routes.cljc`). No hay versión de esquema de `:data` ni en
   envelope ni en `/schema` (CÓDIGO/AUSENTE).
2. **`serve` es seguro por defecto para uso local, no para multiusuario.** Loopback, token con
   comparación en tiempo constante, 401 antes de enrutar, escrituras serializadas, `adapters` y
   `migrate` no expuestos (`http.cljc` `authorized?`/`handler`, `routes.cljc:180-254`). Sin roles,
   límites de cuerpo, timeouts ni log de acceso (AUSENTE).
3. **Durabilidad declarada y acotada.** Lock de fichero + monitor, heads por `ATOMIC_MOVE`, cola
   de log clasificada y truncada por el siguiente commit; sin `fsync` (`fs_store.cljc`
   `commit-tx!`, `10 §7`). Falta la matriz de durabilidad escrita (disco lleno, NFS, energía).
4. **Commit antes de escribir el archivo fuente** (`fields.cljc:181-187`, `docs.cljc:118-124`):
   hecho de código; severidad sin prueba de fallo (coincide con agy H3, Pi §5, Codex).
5. **Ejecución de código del proyecto por diseño**: `adapters --factory`, `models --from-python`,
   `migrate --from-v1` importan módulos del repo escaneado (`11 §9.2–9.3`, `models.cljc:58-68`,
   `migrate.cljc:141`). No está dicho en `11` ni en README como advertencia operativa.
6. **Release: pipeline completo, nunca ejercido.** `release.clj` + `release.yml` con gate humano
   existen; sin tag `v*`, sin release, `:pods :sha256 nil` ×5, CI sin pod (`release.edn:27-45`,
   `ci.yml`). **NV:** que `bb release --out dist` (sin `--local-bb`) complete las cinco plataformas
   en `release.yml`; nunca corrió. **NV:** reproducibilidad byte a byte del jar/bundle
   (`release_test` solo cubre tarball-sin-bb, symlink y deriva de versión).
7. **Toolchain real ≠ `08 §2`.** Rust/cargo para el pod y Python 3 (+`tree_sitter`, `click`)
   para adapters y exportador; `08 §2` dice "ninguna" y "Python solo para el oráculo".
8. **Observabilidad: solo el envelope y el journal.** Sin log estructurado, sin métricas, sin
   nivel de log; `--debug` da stacktrace a stderr (`cli/main.cljc:196-201`). `stores health` ya
   es una sonda utilizable (`diagnostics.cljc` `health`).
9. **Variables de entorno como contrato operativo no documentado en un solo lugar:**
   `KIMUN_STORE`, `KIMUN_SERVE_TOKEN`, `KIMUN_POD`, `KIMUN_PARSER`, `KIMUN_ADAPTER_PYTHON`,
   `KIMUN_PYTHON` (grep `src/`, `scripts/`, `bin/`). Están repartidas entre `06`, `08`, `11`, `04`.
10. **Adopción externa migraría dos veces**: modelos template v1 y nombres por stem están
    declarados superados (`07` cabecera, `14 §18.7`, K8) y no hay spec 16 ni include v2.
11. **Evidencia:** pod no probado en CI; cifra de suite de `05 §2` sin log en `runs/`; 3 golden
    envelopes para 21 grupos (`test/fixtures/cli/s0/`).

## 13. Cross-review de los dos docs maestros

Revisados completos: `spec-final-candidato.md` (194 líneas) y `roadmap-produccion.md` (148
líneas), contrastados con mi informe (§1–§11), `v2-review/{pi-core,agy-order,impacto-y-secuencia,
claude-product}.md` y el código citado en §0. **No se modificó ninguno de los dos.**

**Límites de cobertura.** Contrasté los apartados de superficies y operación (spec §1.2–1.3,
§5.1, §5.3, §8, §9, §10, §11; roadmap §1, §2 filas PROD-*, C2, K6, K8, F25, S1; gates B, D, F;
§5–§6). No revisé contra código los apartados de identidad y G (spec §3–§4, roadmap Gate A/E),
que dependen de D0/D-G y quedan fuera de mi lectura de código (kernel no leído).

### 13.1 `spec-final-candidato.md`

| § | afirmación del spec | contraste | veredicto |
|---|---|---|---|
| §1.2 | "Release multiplataforma, cliente Python y UI son extensiones posteriores" | `release.edn` ya pina bb con sha256 para 5 plataformas y `release.yml` las construye todas; lo que falta es el pod por plataforma y una ejecución real | **matiz**: multiplataforma existe como pipeline (CÓDIGO), no como artefacto (**NV**) |
| §5.1 | `open` sin replay; verificación completa replaya; lock de escritura | coincide con `10 §6–§7`, `fs_store.cljc` | correcto |
| §5.3 | "formato 4 se obtiene con `include build --rebuild`; `stores upgrade` no convierte 3→4" | `10 §11`, `stores.cljc` `upgrade-store` | correcto |
| §8.1 | "`06` contiene al menos un error documental sobre replay de `stores check`" | `06:82,307` vs `store.cljc:342-381` (Pi/agy C) | correcto |
| §8.2 HTTP | lista como PENDIENTE "auth, bind por defecto, CORS, límites, timeouts, concurrencia, rutas sensibles, permisos" | auth (bearer, tiempo constante), bind loopback, CORS opt-in y serialización de escrituras **ya existen** (`http.cljc`, `serve.cljc`, tests `http_test`); faltan límites, timeouts, roles, log | **gap de etiquetado**: separar IMPLEMENTADO (token/bind/CORS/lock) de PENDIENTE (límites/roles/log) |
| §8.2 adapters | "garantías de no escritura" como pendiente | `11 §2` ya lo fija como contrato ("nunca escriben dentro de ROOT"); si hay test que lo pruebe, **NV** | matiz: es CONTRATO; la evidencia es lo que falta |
| §9.1 | sin `fsync` | `10 §7` | correcto |
| §9.2 | "GAP **P25**" | el backlog lo llama **F25** (`12 §1`, `02-findings.md` F25) | **errata** |
| §10 | "no se infiere que estén resueltos por CI, empaquetado o `serve --token`" | correcto como regla; pero omite lo que sí existe y conviene inventariar: comparación en tiempo constante, OPTIONS exento, `adapters`/`migrate` fuera de HTTP, `--output` relativo (`11 §7.1`), backups `.bak-`/`.format-1-` | **omisión**: el threat model parte de cero cuando hay controles verificables |
| §10 | "pin reproducible, hashes, provenance de binarios" del pod | `release.edn :pods :sha256 nil`; `release.clj` solo compara si hay pin | correcto; añadir que **hoy un bundle real saldría sin pod o sin verificar** |
| §11 | cifra `05 §2` sin log local | coincide (mi `claude-madurez.md §4.2`) | correcto |
| — | inventario de `KIMUN_*` como contrato operativo | ausente en el spec | **omisión** (ver §12.9) |
| — | `stores health` / categorías de diagnóstico como contrato existente | spec §10 pide "diagnósticos legibles" sin reconocer `diagnostics.cljc` + `06 §3` | **omisión** |
| — | dependencia de runtime Python y Rust | no aparece en §8 ni §10 | **omisión** (coincide con mi §5, §6) |

### 13.2 `roadmap-produccion.md`

| § | afirmación | contraste | veredicto |
|---|---|---|---|
| §1 | "bundle reproducible" como parte de producción local | reproducibilidad no probada: `bb jar` estampa `git-sha`; no hay test de bytes iguales | **NV**; etiquetar como gate, no como existente |
| §2 PROD-REL | "CI compila/pinea pod" como trabajo pendiente | `ci.yml` no corre cargo; `08 §4` cita un "staging de CI" `target/pods/<plat>/` que ningún workflow produce | correcto; añadir que **no hay diseño de cross-compilación** para 4 de 5 plataformas |
| §2 K3 | "S1 solo si selector depende de pod" | coincide con mi matiz y con `discusion.md` §4.4 | correcto |
| §2 F25/C1 | separar de C1 | coincide con agy H3, Pi, mi §3 | correcto |
| §2 C2 | "interfaz versionada" | no hay `:schema-version`; coincide con mi G3 | correcto |
| Gate B.7 | "esquema CLI/HTTP versionado" | coincide; precisar que afecta también a `/schema` v1-shaped (`routes.cljc:185`) | correcto |
| Gate D.4 | "revisar rutas `serve`" | añadir: `adapters`/`migrate` deben seguir fuera de HTTP (gate G11 de mi §9) | **omisión menor** |
| Gate F.2 | "CI por plataforma: construir/pinear pod si es necesario" | "si es necesario" deja abierta la decisión de alpha sin pod en macOS/Windows; es pregunta al dueño (mi §11.2) | **ambigüedad** a resolver |
| Gate F.5 | "requisitos externos explícitos (Python/click/tree-sitter)" | coincide con mi §5; falta Rust/cargo para quien construya el pod | **omisión menor** |
| §5 | K8→K2a, K6→S1, M1 spec sin esperar P1 | coincide con `v2-review/discusion.md` §2 y §4.1 | correcto |
| §6 | "no afirmar que la CLI/API será compatible" | coincide | correcto |
| — | publicación antes de D0 | el roadmap no dice que **una release congela los ids expuestos**; mi §6 lo propone como condición | **omisión** (propuesta, no error) |
| — | observabilidad | solo "diagnósticos/observability" dentro de PROD-OPS; sin ítem para log estructurado ni para `stores health` como sonda | **omisión** (ver §7, §9 G12) |
| — | PROD-PILOT "pilot en desk" | el desk está vacío hasta M2; el roadmap lo condiciona a M2 | correcto |

### 13.3 Resumen de la cross-review

- **Erratas:** spec §9.2 "P25" → F25.
- **Etiquetado:** spec §8.2 HTTP mezcla lo implementado (token, loopback, CORS, lock de
  escrituras) con lo ausente (límites, roles, log). Separar.
- **Omisiones comunes a ambos:** inventario de `KIMUN_*`; runtime Python/Rust como dependencia
  declarada; `stores health` y las categorías de `diagnostics.cljc` como contrato existente;
  log estructurado como ítem propio; "no publicar antes de D0" como condición de release.
- **No verificado (distribución):** ejecución de `release.yml` para cinco plataformas;
  reproducibilidad de jar/bundle; test de "adapters nunca escriben en ROOT"; `:git :track` con
  git real.
- **Sin contradicciones de fondo** entre los dos maestros y los informes de `v2-review`: ambos
  mantienen "sin prioridades", D0/D-G como gates y rebuild como opción, no decisión.
