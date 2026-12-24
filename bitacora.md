# Bitácora

Análisis, cambios y planificación de kimun, en orden cronológico inverso (lo más reciente arriba).
Aquí va lo transitorio; lo que dura vive en su fuente única (mapa y principios en `docs/README.md`). Cada entrada
tiene cuatro partes: **Análisis**, **Cambios**, **Planificación** y **Evidencia**.

---

## 2026-12-21 (c) — Orden del desk

**Cambios** (todo con `deskops`/`sldb`, sin editar archivos modelados a mano):
- `deskops doctor` pasa de 7 errores y 2 alertas a sano. Los siete modelos `Task*Doc` estaban registrados
  desde `deskops.models`, que ya no los exporta; ahora vienen de `sldb_generated` vía `sldb models inherit deskops:<Modelo>`.
- `.sldb/core/` (derivado, ya ignorado en `.gitignore`) deja de estar versionado: eran 325 archivos.
- Se borran las 22 revisiones de `desk/reviews/` (tareas ya cerradas y una píldora retirada); persisten en git.
- `desk/tasks/Board.md` deja de enrutar siete tareas que ya no existen y de apuntar a `docs/archive/`.
- Se borra el plan cerrado `polylith-bricks-y-repl` del drawer; queda `taxonomia-de-ontologias`.
- Se quitan de `desk/config.json` las claves `versions` y `sandbox`, que deskops no lee.
- Las 8 notas del inbox (specIR → kimun) pasan a 8 tareas, una por pedido, con la nota como referencia,
  y el inbox queda vacío: Hydra, EARL, doctor con proposiciones vigentes, `sh:node` anidado, comandos de plugin
  con SHACL y `check --context`, guarda SCXML, listas RDF y `declare add --context`, adaptador semántico y
  `--from-v1`, y declaraciones generadas que git ignora.

**Pendiente**: ninguna de esas tareas pasó por la revisión de contexto frío (preflight); se hace al despacharlas.

## 2026-12-21 (b) — Corrección de principios: no hay histórico ni legacy

### Análisis

JP corrigió dos cosas de la entrada anterior:

1. **Este workflow no admite histórico ni legacy.** La primera versión decía «lo histórico no se
   edita, se marca» y agregaba `historico` como estado. Está mal: lo que deja de ser verdad se
   borra; persiste en git y se referencia por commit. Si está en el repo es ruido, porque quien lee
   no sabe si vale.
2. **Hay una sola fuente de verdad**, y se busca desde lo más cercano a la realidad hacia lo más
   abstracto. Si algo está dicho en dos lugares, se referencia y no se repite. El principio 1 estaba
   formulado como «un dueño por hecho»; ahora abre la sección y dice eso.

Consecuencia: el legacy que ya está en el repo contradice los principios. Inventario (2026-12-21):

- `docs/v2/10-escala.md` (se autodeclara histórico; unas 25 referencias desde `02`, `05`, `06`,
  `12`, `14` y el README de `docs/v2`).
- `docs/v2/07-modelos-como-nodos.md`: su propia nota del 2026-12-14 dice «documento histórico»; en
  la entrada anterior se le puso `estado: vigente`, lo cual era un error (Jev lo había señalado).
- `docs/archive/` (5,1 MB) y las menciones a él (`docs/README.md`, `13-include.md`, `06`).
- Filas del store retirado en `12-ecosistema-y-pendientes.md`, y las secciones del store en
  `02 §5` y `14 §20`.
- La sección «Mecanismos diferidos o reemplazados» del README de `docs/v2`, que existe solo para
  gestionar ese legacy.
- `drafts/arquitectura-anillos-plugins.md` (declarado superado).

### Cambios

- `docs/README.md` y `AGENTS.md`: principio de fuente única al frente, y «lo histórico se marca»
  reemplazado por «aquí no hay histórico ni legacy». Estados válidos: `vigente`, `borrador`,
  `generado`.
- `docs/v2/README.md`: se quitó el estado `historico`; `10-escala` figura como legacy pendiente de
  borrar; se quitó la fila de `09-evaluador-anclado` (ya no existe en `docs/v2`).
- `docs/v2/10-escala.md`: se quitó la cabecera de estado.

### Planificación

> **2026-12-24:** JP decidió que entre bricks no hay capas ni anillos y que las dependencias las lee
> `poly` del código (`docs/v2/19-polylith.md`). Con eso quedan sin objeto los puntos 4 y 5, y del 1 la
> parte de `brick.edn` (ya no existe), conos y reglas de anillo.

Ya no hay punto 0 aquí: se ejecutó (abajo).

### Cambios (borrado del legacy, rama `docs-sin-legacy`)

Borrado, sin más (persiste en git, antes de este commit):

- `docs/archive/` entero y toda mención a él (`README.md`, `docs/README.md`, `docs/operacion-agentes.md`,
  `.gitignore`, `13`, `06`, `01`, `14`, `05`, drafts y reviews).
- `docs/v2/10-escala.md`, `docs/v2/07-modelos-como-nodos.md`, `docs/v2/drafts/arquitectura-anillos-plugins.md`.
- `docs/architecture/spec2viz/` (seis diagramas del kernel con store; los cuatro del store y los dos de
  anillos/superficie describían el pool, las revisiones y el CAS retirados).
- `02`: §1 (paralelo con Git), §2 (pool de nodos), §3 (árboles y aristas), §5 (revisiones y
  transacciones), §6 (anclaje con revisiones), §9 (roadmap por analogía con Git).
- `04 §8` (mapeo al pool) y filas de tests de `store->ast`/`update-plan`.
- `05`: todas las notas fechadas del encabezado, las cifras del store real y del formato 4, y las
  decisiones 1–6, 9–11, 13, 15, 16, 27, 40, 43–45 (los números no se reutilizan).
- `06`: §2 (store), §5 (mapeo de la era del store), las filas de `stores init|check|verify|show|update|
  reconcile|link|unlink|links`, de `include build|status`, y las secciones `find`, `corpus`,
  `rebuild-indexes`, `edges`, `predicates` y la tabla vieja de `graph`.
- `12`: las notas de cabecera, el complemento de cierre, las filas del store retirado y las cerradas
  (K2a, K2b, K3, K5, P1, S1, G2, C1, RS2, C2, T01, K6, K8, DOC1) y las tablas de consumidores de 2026-10-09
  y 2026-11-15.
- `14`: §20 (Merkle por ruta de lo trackeado), el Tema VI (§10 y §17), P13, las decisiones 27, 33, 39,
  40, 43–45, los avances K1a–K1h y S2b de §21, §13 y §14 reescritas cortas.
- `tests/promises.md`: las secciones de pool, árboles, revisiones, backend de archivos, formato 3 y
  deuda del store.
- `08`: la fila y la historia de `knowledge`; la descripción del cliente Python diferido.

Reescrito en su fuente (lo que seguía siendo verdad):

- `02` es ahora una página corta con el contenido canónico (§2.1), stand-off (§4), capas de superficie
  (§7), runtime (§8) e invariantes (§10); los números de sección se conservaron para no romper citas.
- `01 §4` reescrito sin pool ni revisiones (principios vigentes: la realidad en las fuentes, identidad
  semántica, árboles como índices, lo derivado se reconstruye, los límites se declaran).
- `14 §19` reescrito como caché / ambiente / grafo y `§2` sin store.
- `12` queda como tabla corta de pendientes abiertos (D0, K1, M1, M2, S2, G1, G3, K7, RS1) que enlaza a
  `desk/`.
- `docs/v2/README.md`: sin sección «Mecanismos diferidos», sin filas de `07` ni `10`, sin legacy en la
  tabla de autoridad.

Pendiente por revisar (código, fuera de esta rama): `projects/kimun/test/kimun/doc14_contract_test.cljc` y
`projects/kimun/test/kimun/spec16_models_contract_test.cljc` fijan texto de los documentos borrados; los docstrings
de `components/typing`, `components/analysis` y `components/doctor` citan archivos borrados;
`desk/tasks/Board.md` cita `docs/archive/`.

---

## 2026-12-21 — Orden de la documentación: fuente única

### Análisis

**Contexto.** Kimun está en etapa experimental: lo que hoy es cierto mañana muta. La documentación
es estática y se desfasa sola. No existe ninguna wiki: hay una sola superficie (`docs/`); el «mapa
de conocimiento operable» (docs generados desde el grafo) es una dirección, no algo construido.

**Auditoría con Jev** (TypeSafe System One, `runs/research/2026-12-21-jev-docs/`): 181 secciones de
22 documentos, ocho sondas sobre afirmaciones cuyo valor actual conocemos por el código, más el
estado que cada documento declara en su apertura. Los resultados de Jev son señales: cada hallazgo
se verificó con `grep` antes de contarlo.

Contradicciones verificadas:

1. El README de `docs/v2` presenta `10-escala.md` como dueño del formato vigente del store; el
   propio `10` dice (nota del 2026-12-14) que es histórico, y `AGENTS.md` dice que no hay store.
2. El conteo de componentes aparece como 29 (README raíz, `05`, `08`), 30 (`principios`) y 36
   (`19-polylith`). Hoy se obtiene con `ls components | wc -l`.
3. Los nombres de módulos viejos (`kimun.kernel.*`, `kimun.lib.*`, `src/kimun`) siguen en `03`,
   `05`, `06`, `18` y `principios`.
4. «Anillo» significa dos cosas: el esquema de datos (0 núcleo canónico, 1 gramática, 2 motores,
   3 proyecciones, 4 caras) y el `:ring` de los `brick.edn` (donde 3 es `ops`). Además, el borrador
   de diseño pone `query`/`support`/`action` en el anillo 2 y la decisión `D3` los saca del núcleo
   estricto, pero sus `brick.edn` dicen `:ring 0`.
5. El orden de lectura para quien llega empieza por borradores; casi ningún documento declara su
   estado; `AGENTS.md` no decía nada de bricks ni conos (una sola mención de Polylith).

Ruido descartado: la sonda `src_layout` marcó como «viejo» documentos que describen bien el layout
nuevo (`18`); el estado por documento que infiere Jev tiene confianza baja (0.2–0.5 en varios).
No se afirmó nada que no se verificara a mano.

**Limpio:** ninguna sección afirma como vigente la paridad con sldb v1 ni el `ops` monolítico.

**Hallazgo de fondo.** Kimun todavía no se declara con su propio lenguaje. `specir-core` existe
(10 clases, 13 relaciones), pero ningún brick lo usa para declararse; los 43 `brick.edn` son un EDN
paralelo; `scripts/check_rings.clj` sigue con tablas a mano; y los conos de `projects/*/deps.edn`
están escritos a mano (los `brick.edn` de las bases tienen `:requires []`: el cono calculado
desde los manifiestos da 0 componentes, el escrito a mano lista 32, 33 y 35). Los conos de `mcp`,
`http` y `cli` abarcan casi todo el repo (32, 33 y 35 de 36 componentes); solo `core` es chico (6).
El patrón de desarrollo (cómo se agrega un brick, qué es un cono) no estaba escrito en ningún lugar.

**El cómo ya está resuelto** (deskops, sldb, specIR, `docs/operacion-agentes.md`). Lo que faltaba es
el **qué**: para cada clase de hecho, cuál es su fuente única.

### Cambios

- `docs/README.md`: taxonomía de fuente única (una clase de hecho, un dueño), principios de trabajo,
  árbol «dónde va un hecho nuevo» y cabecera de estado de los docs.
- `AGENTS.md`: reducido a una puerta corta (qué es, qué leer según la intención, versión corta de
  los principios, el cómo y reglas duras); lo operativo vive en `docs/operacion-agentes.md`.
- `bitacora.md` (este archivo) y cabecera de estado en los 22 documentos principales.
- `docs/v2/`: cabecera de estado en cada documento, tabla de autoridad con columna `estado`,
  contradicciones 1–4 corregidas, nombres viejos actualizados donde describen lo vigente, y el
  patrón de desarrollo (cono, cómo se agrega un brick) en `19-polylith.md`.

**Segunda corrida de Jev** (después de los cambios, `runs/research/2026-12-21-jev-docs/despues/`):

- Documentos que declaran un estado `vigente`/autoridad: 10 → 15; históricos reconocidos como
  tales bajan de 6 a 2 porque dejaron de parecerlo por error (`01`, `06`, `07`, `12` y `14` son
  vigentes; `10` y los archivos históricos sí).
- Documentos sin estado declarado: 4 → 3 (`AGENTS.md`, `faq`, `operacion-agentes`); se les añadió
  cabecera después de esa corrida.
- Propósito poco claro en la apertura: 3 → 1 (`README.md` de la raíz, 0.21).
- **Sin cambio:** la sonda del store sigue encontrando 12 secciones que lo describen como vigente
  (`02 §5`, `04 §8`, `10 §9–11`, `14 §20`): son secciones de documentos que se leen como historia
  pero no lo dicen en la propia sección. La sonda `src_layout` (20 → 22) sigue siendo ruido: marca
  documentos que describen bien el layout nuevo. Es un límite de la auditoría, no una mejora lograda.
- Pendiente: marcar localmente `02 §5` y `14 §20` como diferidos (hoy solo lo dice el README de
  `docs/v2`, «Mecanismos diferidos o reemplazados») y revisar el README de la raíz.

### Planificación

Pendiente, en este orden:

1. **Kimun se declara con `specir.core`.** Cada brick como pieza (puertos, `requires`, efectos,
   `does_not`); el cono pasa a ser una consulta (clausura de dependencias) y no una lista escrita;
   `projects/*/deps.edn`, las tablas de componentes y las reglas de anillo (shapes SHACL juzgadas
   por `doctor`) se derivan de ese grafo. Decidir antes si `brick.edn` se vuelve proyección de la
   declaración o queda como manifiesto físico bajo ella.
2. **Docs como proyección.** Con la cabecera de estado, la tabla de autoridad es una consulta
   (`declare read` sobre los propios docs); lo derivable (conteos, conos, estado) se genera.
3. **Chequeo barato** de estado, cifras y nombres viejos en `bb lint` (regex, sin Jev). La auditoría
   con Jev queda como evidencia puntual; es pesada para repetirla.
4. **Alinear `D3` con los manifiestos**: decidir si `query`, `support` y `action` salen del
   anillo 0 o si `D3` se corrige.
5. **Aclarar el vocabulario**: dos palabras distintas para el esquema de datos (anillos) y el orden
   de capas del código (kernel < lib < ops < face).

### Evidencia

- `runs/research/2026-12-21-jev-docs/` — `run.py` (la batería), `docs.json`, `sections.json`.
- Conteo de conos y `:requires` de las bases: lectura directa de `components/*/brick.edn`,
  `bases/*/brick.edn` y `projects/*/deps.edn` (2026-12-21).
