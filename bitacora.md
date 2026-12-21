# Bitácora

Análisis, cambios y planificación de kimun, en orden cronológico inverso (lo más reciente arriba).
Aquí va lo transitorio; lo que dura vive en su fuente única (mapa y principios en `docs/README.md`). Cada entrada
tiene cuatro partes: **Análisis**, **Cambios**, **Planificación** y **Evidencia**.

---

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

0. **Borrar el legacy del inventario de arriba**, con sus referencias, en un trabajo aparte:
   decidir qué de `10`, `07`, `12`, `02 §5` y `14 §20` aún describe algo vigente (si lo hay, se
   reescribe en su fuente) y qué se borra sin más. Queda pendiente de la confirmación de JP.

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
