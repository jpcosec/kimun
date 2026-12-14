# Madurez de kimun — coherencia entre dirección, README/CLI, validación, release, adopción y evidencia

Autor: Claude (Fable 5.1). Fecha: 2026-10-13. Cierre **parcial** a pedido del dueño: lectura
completa de la dirección y contraste con código, workflows, release, desk y `runs/`; no se
ejecutaron suites ni comandos pesados (solo `gh run list`, `gh release list` y `git ls-remote`
de lectura). No se modificó producto ni documentación.

Leyenda de certeza: **C** confirmado por lectura directa de la ruta citada · **P** plausible
(inferido de dos fuentes, sin reproducir) · **R** riesgo/deuda ya reconocido por la dirección.

## 1. Veredicto

kimun es un **kernel de investigación maduro con una CLI amplia y bien contratada**, en estado
**alpha congelado por decisiones de diseño abiertas**. La dirección es coherente consigo misma
(00 → 14 → 05 → 12 → AGENTS cuentan la misma historia, con los mismos avisos de revisión) y el
CLI real coincide con su inventario documentado. Las brechas de madurez están en los bordes:
el único store que existe está vacío por orden del dueño, no hay consumidores, no hay release
publicada, la cifra de suite citada en `05` no tiene log en `runs/`, y quedan referencias
documentales rotas o desfasadas de bajo coste.

## 2. Evaluación por dimensiones

| dimensión | nivel | base |
|---|---|---|
| Dirección (docs/v2) | **alta** coherencia, **bloqueada** | `00-nucleo.md` 3.3/4.2, `14 §21`, `05` decisión 46, `12 §1` (K1, K2b, S2, G1 esperan D0), `drafts/preguntas-abiertas.md` (D0, D-G). Los tres documentos de contrato (`01`, `02`, `07`) llevan el aviso de revisión en cabecera (`01:7-11`, `02:3-5`, `07:3-7`). |
| README y CLI real | **alta** | Los 21 grupos de `src/kimun/cli/main.cljc:32-56` son exactamente los de `06 §3`; el tour del README (`README.md:25-33`) usa solo subcomandos y opciones que `06` documenta; `--help` (`main.cljc:66-137`) enumera todos los grupos. |
| Validación | **alta** en lo local, **media** en CI | `bb.edn` `test` depende de `lint`; `scripts/check_rings.clj` aplica `03 §1/§3`; `bb oracle` 9/9 (`runs/subagents/S1c-2026-10-09/oracle.txt`); paridad 518/590, 0 brechas, `strict: ok` (`…/coverage.txt`). CI (`.github/workflows/ci.yml`) corre lint/test/oracle/jar/bundle pero **no construye el pod** (`bb pod` exige cargo), así que los tests de pod se saltan en CI (`bb.edn` task `test`, aviso "pod tests are skipped"). Últimas 8 corridas de CI en `main`: verdes (2026-10-09). |
| Release | **media**: pipeline existe, nunca ejercido | `release.edn` versión `2.0.0-alpha.1` = `resources/VERSION`; `release.yml` con gate humano (`environment: release`). Pero: 0 tags `v*` locales y remotos (`git tag`, `git ls-remote --tags`), 0 releases en GitHub (`gh release list` vacío), `dist/` no existe, y los sha256 de los pods son `nil` en `release.edn:27-45` (un bundle real sale sin pod verificado; `scripts/release.clj:143-158` solo avisa "bundled without it"). |
| Adopción | **nula**, por decisión | `12 §2`: "kimun no tiene consumidores en código"; decisión 18 (`05 §3`) mantiene v1 en v1. El desk propio, único `.kimun` existente, se construye **vacío** (`kimun.include.edn`, `13 §3:78-86`): dogfooding suspendido hasta M1/M2. |
| Evidencia | **alta** para S1/S1b/S1c/A1/A2, **con huecos** | `runs/subagents/` (6 corridas con lint/test/oracle/coverage/include-check); `runs/research/2026-10-08/` (spikes, dossiers, gate del 15, bitácora). Huecos en §4. |

## 3. Fortalezas (C)

- **Una sola narrativa de dirección.** `docs/v2/README.md` fija autoridad y orden; `14` trae su
  recuadro "cómo leer" (`14:14-23`) con el estado por sección; `00-nucleo.md` nombra como abiertas
  D0 y D-G, igual que `drafts/preguntas-abiertas.md` y `12 §1`. No encontré contradicción entre
  00, 05, 12 y 14 sobre qué está decidido y qué no.
- **Contrato de CLI verificable.** Envelope, códigos de salida y tabla de grupos (`06 §1, §3`)
  corresponden al código (`main.cljc`, `errors.cljc`); `test/fixtures/cli/` guarda envelopes
  dorados; `test/kimun/cli/release_test.cljc` prueba el bundle y el symlink (`08 §4`).
- **Invariantes mecanizados.** Anillos y docstrings por `bb lint`; promesas → tests en
  `tests/promises.md`; oráculo Python independiente para los ids canónicos; marcador de paridad
  regenerable (`scripts/parity/coverage.py --strict --allow-open-prefix`, flags confirmados en
  `coverage.py:38-40,195-196`).
- **Higiene de ramas y evidencia.** `main` única (`git branch -a`, `git worktree list`); el spec 15 y
  A4 rescatados en `runs/research/2026-10-08/` antes de borrar ramas; bitácora del coordinador
  (`plan-cierre.md`) con fechas y commits.
- **Política de memoria y workers** explícita en `AGENTS.md` tras los OOM del 2026-10-08.

## 4. Brechas

> Corrección 2026-10-13: una versión anterior de este informe afirmaba que `docs/archive/raw/`
> estaba vacío. Falso: `docs/archive/raw/source/` tiene 67 ficheros, incluidos los tres que
> `README.md:67` y `01:13,52` citan. El error fue un `ls … | head` truncado. Hallazgo retirado.

### 4.1 Contradicciones documentales (C, bajo coste de arreglo)

1. `docs/faq.md:27` dice que el desk se construye desde `desk/models/*.edn`; esos modelos se
   retiraron el 2026-10-09 (`AGENTS.md` "Layers and the desk", `13 §3`, `docs/archive/desk/README.md:78`).
2. `README.md:66` lista `models` entre las fuentes del desk; `desk/models/` no existe.
3. `python/README.md:28` remite a un snippet `from kimun import Client` en `06 §6`; `06 §6` (línea
   330) no contiene ese snippet, solo la nota de que el cliente no existe.
4. `06:82` y `06:307` afirman que `stores check` "abre por replay"; `05 §1` dice que `open` lee
   cabezas sin replay y `10 §6` distingue `open` de `verify-full`. Coincide con el hallazgo del
   informe `diagnostico.md` (replay solo en `stores verify`). **P** (no leí `stores.cljc`).
5. `AGENTS.md:22` dice "today: D0" como única decisión abierta; `drafts/preguntas-abiertas.md` y
   `00-nucleo.md` 4.2 listan también D-G.
6. `08 §2:45-46` ("dependencias externas: ninguna"; "Python solo para el oráculo") omite que la
   capa M depende de un pod Rust (`bb pod`, cargo, `pods/treesitter/`) y que los adaptadores
   incluidos son Python (`python/kimun/adapters/`). `08 §3` sí lista `bb pod`; la tabla de
   toolchain quedó desfasada. `README.md:42-47` tampoco menciona `bb pod` antes de `bb test`.

### 4.2 Evidencia (C)

8. `05:62` cita "890 tests / 9.584 aserciones" (commit `c34d85a6`). Ningún log bajo `runs/` tiene
   esa cifra: `runs/2026-10-09-F4/validation.log` termina en `{:test 889 :pass 9570}`, S1c en
   `{:test 888 :pass 9577}`; `grep` de `:test 890` en `runs/` no devuelve nada (y `9584` solo casa
   con un sha256 en `source-inventory.json`). La corrida existe como CI (`gh run list`, run 37965571857) pero no
   como evidencia en el repo, que es lo que `AGENTS.md:63` exige.
9. La evidencia del carril F4 vive en `runs/2026-10-09-F4/validation.log`, fuera de
   `runs/subagents/<run>/validation.log` que fija `03 §5:81` y `AGENTS.md:63`; las demás
   corridas usan `test.txt`/`bb-test.txt` en vez de `validation.log`. Convención no aplicada.
10. `docs/research/autopoiesis/` (2026-10-10, fuentes para D0) está **sin commitear** (`git status`),
    no lo nombra `AGENTS.md` ni `12 §1`, y es insumo de la decisión que bloquea el kernel.

### 4.3 Backlog y desk (C)

11. Dos backlogs no sincronizados: `desk/tasks/Board.md` enruta 7 tasks (frontmatter), pero
    `desk/tasks/` tiene 15 `task-*.md`; 8 (layer-g, stable-store, structural-and-semantic-ids,
    separate-graph, packfiles, model-less-documents, markdown-v2-anchoring, selfdoc-before-image)
    no están en el Board y sí corresponden a nodos de `12 §1` (G1, K2a, K1, P1, K4, K3, M1, C1).
    `12 §1` es la autoridad declarada; el Board, legado "a mano". El lector de `AGENTS.md` paso 6
    llega primero al Board.
12. El Board marca `active` tareas que su propia nota declara no activas (Node parity, decisión 14).
13. El desk como "store kimun" es hoy un store vacío: ningún atom, task ni checklist entra al
    store hasta M1→M2 (`13 §3`). La afirmación de `AGENTS.md` "the desk is a kimun store" es
    verdadera en forma y vacía en contenido.

### 4.4 Release y distribución (C)

14. Nunca se ha publicado: sin tag `v*`, sin release, sin `dist/`. `README.md:17-22` presenta la
    instalación por bundle como camino principal; hoy el único camino real es el checkout con `bb`.
15. Pods sin digest (`release.edn :pods … :sha256 nil`) y sin staging en CI (`ci.yml` no corre
    `bb pod` ni cargo): un `bb release` de tag produciría bundles sin pod o con pod no verificado,
    y el parser caería a `parse-native` en el usuario final (`08 §4`). **R** parcialmente reconocido
    ("nil = unpinned local build", `release.edn:6-7`).
16. Python de los adaptadores no se prueba en CI (`python/tests/` no aparece en `ci.yml`; solo
    indirectamente vía `kimun.cli.adapters-test`).

### 4.5 Pendientes de roadmap que pesan sobre la madurez (R, ya en `12 §1`)

- D0 bloquea K1, K2b, S2, G1: el kernel actual implementa un contrato (`02`) que la dirección
  ya declaró en revisión. Cualquier adopción externa hoy adoptaría ids que pueden cambiar.
- Evaluador anclado, derivados, cliente Python, motores: no implementados (`06 §6`, `05 §1`).
- K6 (contrato de parse registrado como digest): sin él, un cambio de parser cambia la raíz del
  formato 4 con la misma fuente (`12 §1` K6, F08).

## 5. Qué cerraría más madurez con menos trabajo

1. Corregir 1–6 (una tarde de documentación).
2. Guardar en `runs/subagents/<fecha>/validation.log` la corrida que respalda `05 §2` (o bajar la
   cifra de `05` a la última con log).
3. Retirar el Board de la lista de lectura de `AGENTS.md` o regenerarlo desde `12 §1`.
4. Commitear `docs/research/autopoiesis/` y enlazarlo desde `12 §1` D0.
5. Antes del primer tag: `bb release --pin` para los pods y un job de CI que construya el pod
   (o declarar en `08` que el bundle alpha va sin pod).

## 6. Fuentes revisadas

`AGENTS.md`; `README.md`; `docs/v2/README.md`; `docs/v2/00-nucleo.md`; `05-estado.md`;
`06-superficies-y-cli.md` (completo); `08-distribucion.md` (completo); `12-ecosistema-y-pendientes.md`
(completo); `13-include.md` (completo); `14-juego-del-lenguaje.md` (cabecera, recuadro, §1–§2, §18–§21);
`03-estandares-de-codigo.md` (completo); cabeceras de `01`, `02` (más §9 hitos y §10 invariantes), `04 §11`, `07`,
`10`, `11`; `docs/v2/tests/promises.md` (§2–§5), `tests/parity-v1.md` (completo);
`drafts/preguntas-abiertas.md`, `drafts/sesion-2026-10-08-09.md`; `docs/faq.md`; `desk/tasks/Board.md`,
listado de `desk/`, `desk/tasks/task-stable-store-…`, `task-layer-g` (frontmatter);
`docs/archive/desk/README.md`; `docs/research/autopoiesis/README.md`, `validation.txt`, `manifest.json`;
`kimun.include.edn`; `.gitignore`; `bb.edn`; `release.edn`; `bin/kimun`; `.github/workflows/{ci,release}.yml`;
`scripts/release.clj` (grep), `scripts/check_rings.clj` (grep), `scripts/parity/coverage.py` (grep);
`src/kimun/cli/main.cljc:25-140`; `src/kimun/host/treesitter.cljc` (grep); `src/kimun/surface/include.cljc:95`;
`python/README.md`; listados de `src/`, `test/`, `pods/`, `resources/`, `runs/`;
`runs/2026-10-09-F4/validation.log` (cabecera y cola); `runs/subagents/S1c-2026-10-09/{test,oracle,coverage,include-check}.txt`;
`runs/research/2026-10-08/README.md`, `plan-cierre.md` (cola); `runs/research/2026-10-13/diagnostico.md` (§1–§2);
`git log`, `git tag`, `git branch -a`, `git worktree list`, `git ls-remote --tags`, `gh run list`, `gh release list`.

No revisado (fuera del cierre parcial): cuerpo de `01`, `02`, `04`, `07`, `10`, `11`; código del
kernel y de los comandos; `docs/reviews/wittgenstein-superset/`; los informes de gate del spec 15.
