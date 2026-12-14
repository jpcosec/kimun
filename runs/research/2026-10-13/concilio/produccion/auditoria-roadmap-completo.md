# Auditoría de `roadmap-produccion.md` — scope kimun completo (S/M/G)

Autor: Pi. Solo lectura; no edité el roadmap ni docs/código. Scope fijado por el dueño: **kimun
completo S/M/G, sin releases parciales**. Contraste con `docs/v2/12-ecosistema-y-pendientes.md §1`
(backlog), `AGENTS.md` y `concilio/produccion/producto-operacion-review.md`; revisión de
`g-profundo/` para no reintroducir correcciones. Distingo **[backlog literal]** de **[propuesta]**.

## 1. Inventario: backlog literal vs roadmap

Cotejo de los 22 ítems de `12 §1` con la tabla §2 del roadmap (todos aparecen):

| `12 §1` | dep literal | en roadmap | dependencia que el roadmap le pone |
|---|---|---|---|
| D0 | — | D0/K1-contract + D-G | "principio respondido" [ok] |
| K1 | D0 | K1 | D0 [ok] |
| K2a | — | K2a | "K8 en esquema; coordinar P1" [propuesta] |
| K2b | K1, K2a | K2b | K1+K2a [ok] |
| K3 | — | K3 | **"M1 (perfil) + K2a"** ← `K2a` no está en backlog ni en §5 |
| K4 | K2a | K4 | K2a [ok] |
| K5 | K2a | K5 | K2a "coordinar K1/K2b" [ok + propuesta] |
| P1 | — | P1 | "coordinar K2a/K3" [ok] |
| M1 (spec) | — | M1/spec16 | — [ok] |
| M1 (impl) | P1, K1 | M1-impl | P1+K1+spec16 [ok] |
| M2 | M1 | M2 | M1-impl [ok] |
| S1 | — | S1 | "K6 antes de switch" [propuesta] |
| S2 | K1 | S2 | **"D0 + S1 + K6"** ← pierde `K1`; S1/K6 son propuestas |
| G1 | D0, D-G, M1, T01 | G1 | igual [ok] |
| G2 | G1 | G2 | G1 [ok] |
| G3 | G1, K2a | G3 | G1+K2a [ok] |
| C1 | — | "F25/C1" | mezcla dos cosas distintas (ver §2) |
| C2 | K2a, P1 | C2 | K2a+P1 [ok] |
| T01 | — | T01 | — [ok] |
| K6 | — | K6 | — [ok] |
| K7 | G1 | K7 | G1 [ok] |
| K8 | — (alinear K2a) | K8 | "coordinar y cerrar antes de congelar K2a" [propuesta, §5 lo dice] |
| DOC1 | — | DOC1 | — [ok] |

`12 §1` enuncia además "En paralelo hoy, sin esperar al dueño: T01, K2a, K3, K6, K8, P1, M1(spec),
S1, C1(+F25), DOC1; esperan a D0: K1, K2b, S2, G1". El roadmap **respeta** ese reparto y §5 lo
declara; el único desvío no explicado es **K3→K2a** y la sustitución **S2: K1→D0**.

## 2. Tareas ausentes del roadmap (con respecto a `12 §1` y al producto integral)

1. **C1 vs F25 sin separar.** Backlog C1 = "selfdoc: guarda de before-image al escribir y chequeo
   del grafo kgdb"; F25 es la atomicidad de la CLI (`fields`/`docs`). El roadmap los funde en una
   fila con evidencia ambigua ("pruebas… diseño pendiente"). `acuerdo-cierre §5` ya pedía
   separarlos.
2. **Deuda "parser de código como superficie de modelos"** (`12 §1`, Deuda: `treesitter-symbols`
   vs pod). No hay tarea; sin ella M1/K3 no cubren código, y `14 §2` dice que kimun trata texto
   **y** código.
3. **Concesión de M/G de `02 §6.2`**: hoy `:symbol`/`:fact` resuelven "por existir en el CAS";
   `02 §6.2` dice que el hito 7 la endurece a "pertenece a algún árbol `:context`". Con D0/K1
   (identidad por lugar) esto cambia y **no está** en el roadmap (ni explícito en K1/G1).
4. **Convención de `:symbol/:proposition` anidada / vocabulario `L_i`** (`14 §4`, `12 §1` Deuda
   "composiciones del descriptor"): sin tarea.
5. **Protocolo de adaptadores `propositions`** (`11 §1`, `14 §11`, `12 §3`) para ingerir hechos
   `(R A B) @ctx`: no está; G1/G2 lo necesitan como frontera M→G.
6. **Board legado / lectura de trabajo** (`12 §1` Deuda; `AGENTS` lo manda leer): no hay tarea de
   DOC1/limpieza, aunque `claude-madurez` y `agy` lo señalaron.
7. **Gobierno de variables/entorno y toolchain** (`08 §2` desfasado; `KIMUN_*` repartidas): no hay
   deliverable; `producto-operacion-review §12.9` lo pide.
8. **`14 §18.8` azúcar observado en el nodo** (requiere saber qué nodos tienen anclaje): implícito
   en G pero sin tarea/condición.
9. **Explícitos de `12 §1` como invariante**: `include check` limpio, `bb oracle`, paridad — el
   roadmap §4 menciona lint/tests/oracle/parity pero **no `include check`** (sí aparece en M2).

## 3. Orden y dependencias: problemas (no edité el roadmap)

- **[propuesta mal etiquetada] K3→K2a** (fila K3): no está en `12 §1` ni en §5. El registro de
  caché por documento ya existe en formato 4; K3 necesita el **perfil (M1)** y **K6**, no K2a.
  Quitar o justificar.
- **[sustitución] S2: D0+S1+K6** en vez de **K1** (backlog). D0 es la decisión, K1 la
  implementación; el roadmap usa D0 y pierde el eslabón. S1/K6 son propuestas: etiquetarlas.
- **K2a con "K8 en esquema"**: es [propuesta] y §5 la declara; la fila debería marcarlo para no
  leerse como dependencia del backlog.
- **K6→S1(default)** y **K3→S1**: §5 los declara propuestas; correcto, no repetir como hechos.
- **D0 aparece doble**: como fila "D0/K1-contract" y como dependencia de K1; consolidar para que
  "D0 ya no es una disyuntiva abierta" no se lea como "D0 cerrada del todo" (queda el ciclo de
  vida move/rename; ver §6).
- **Gate C** ordena K8/K2a → K1/K2b → K3 → K4/K5 → F25. Es coherente con el backlog, pero deja
  **K2a diseñada antes de K1**: el `acuerdo-cierre §3` avisa de no congelar el formato con ids
  provisionales. El roadmap debería marcar K2a como "diseño/prototipo" hasta K1.
- **Gate D "S1 y S2"** después de Gate C (K1 hecho) — ok; pero S2 depende de K6? no es backlog;
  etiquetar.

## 4. Criterios vagos o no verificables

- **PROD-0** ("ADR en 05; límites medibles"): sin métricas concretas; es el gate del alcance, pero
  no define qué mide (p. ej. latencia de `docs show`, tamaño de store, nº de docs).
- **PROD-OPS**: "runbook y ejercicio de recuperación documentado" — sin escenarios (kill -9, disco
  lleno, NFS, lock stale, corrupción, borrado de caché). `producto-operacion-review` G9 lo detalla.
- **PROD-SEC**: "security review y negativas específicas" — sin lista de casos (path traversal,
  symlinks, bind no-loopback sin token, límite de body, roles).
- **PROD-REL**: "para cada plataforma declarada" — las plataformas dependen de PROD-0 (circular);
  falta gate de reproducibilidad (dos corridas, mismo `SHA256SUMS`) y de pod pinado.
- **PROD-PILOT**: "informe de pilot y decisión explícita de salida" — sin criterios de éxito.
- **Gate C exit** ("fuente y store convergen tras fallos recuperables") y **Gate E exit** ("sin
  autoridad implícita del actor/LLM") son buenas frases, pero no tests.
- **Exit global** ("cada trabajo requerido por `12 §1` está cerrado"): incompleto mientras falten
  las tareas de §2 (deuda de diseño).
- Falta mencionar **memcap** (`AGENTS.md`) para corridas pesadas y **evidencia de la suite** en
  `runs/subagents/<run>/validation.log` como gate explícito (está en Done, no en Exit).

## 5. Gates faltantes para producción integral

Tomando `producto-operacion-review §9` (G1–G12) y mi `spec-kernel-review.md`:

1. **G-ENV**: `bb lint/test/oracle` **con pod** en CI + log local de la suite que respalde `05 §2`
   (hoy no existe; `producto-operacion-review` G1/G2).
2. **G-SCHEMA**: `:schema-version` del envelope + golden por subcomando (G3); y `/schema` de
   `serve` versionado.
3. **G-SERVE**: bind no-loopback exige token; límite de body; timeout; log de acceso; roles
   lectura/escritura (G4).
4. **G-ATOMIC**: F25 con fallo de I/O inyectado y edición concurrente (G5) — separado de C1.
5. **G-K6**: cambiar `parser-version` no produce `:edited` falso; `parser-unavailable` distinto
   (G6).
6. **G-REL**: pod pinado (sha256) por plataforma y reproducibilidad (G7).
7. **G-INCLUDE**: include v1 leído por v2; `include check` limpio como invariante (G8).
8. **G-DUR**: matriz de durabilidad (proceso muerto ✔ / energía ✘ / disco lleno ? / NFS ?) probada
   (G9).
9. **G-MIG**: política de migración (rebuild vs upgrade) con mapping y rollback, aunque el dueño
   aún no la fije.
10. **G-EXTERNAL / F2**: el ancla `reference root→external` queda `orphan` porque `02 §6.2` exige
    posición (`kernel/anchor.cljc`) y la surface no coloca el `:external` (`surface/docs.cljc`).
    Interactúa con K1/K2a/K2b; no está en el roadmap.
11. **G-PORTS**: `LazyMaps`/`ObjectCache`/`heads-memo`/`commit-tx!` (`kernel/ports.cljc`,
    `host/lazy.cljc`, `host/fs_store.cljc`) como artefactos de K2a/K2b; ausentes.
12. **G-CACHE-VERIFY**: si `stores verify` debe recomputar `merkle-root` de árboles `:cached?`
    (hoy solo el resolver lo comprueba).
13. **G-G-SEM**: para G, gate de justificación (`why`) hasta span y aislamiento cross-context con
    prueba negativa (presente como "exit" pero sin test).

## 6. Errores de `g-profundo/` a no reintroducir

- **Ausencia ≠ False** y **no hay UNKNOWN**: no re-preguntar ni asumir mundo cerrado
  (`pi-tractatus-completo.md §9`; `acuerdo-cierre`).
- **No colapsar** proposición falsa / `~p` / hecho negativo (2.06) / ausencia
  (`revision-pi-tractatus.md §2–3`).
- ***unsinnig* no es 5.4733** (es 4.003, 4.1272, 6.53); 5.512 mal parafraseado.
- **Sentido/admisibilidad no es gate**: `00 §1.2/§4.1` + `14 §3–4, §8` ya lo reparten (contexto
  declara `L_i`; M tipa; la matriz es índice derivado) — `decision-gates-pi.md`.
- **D0**: el principio está resuelto; no reabrir "CAS como identidad". Queda solo el ciclo de vida
  move/rename.
- **Falsedad textual vs derivada** no es pregunta nueva: es D-G (`00 §4.2–§4.3`).

## 7. Dictamen

El roadmap ya cubre el scope completo (S/M/G, sin releases parciales) y respeta el reparto del
backlog, con tres defectos a corregir: **(i)** la dependencia no justificada **K3→K2a** y la
sustitución **S2: K1→D0**; **(ii)** **C1/F25** siguen fundidos y faltan tareas de la *Deuda de
diseño* de `12 §1` (código como superficie de modelos, concesión M/G de `02 §6.2`, protocolo
`propositions`, perfil `L_i`, Board, `KIMUN_*`); **(iii)** los **gates de producción** son
demasiado vagos y omiten CI-con-pod, `:schema-version`, `serve` endurecido, durabilidad,
reproducibilidad de release, `include check` y F2/puertos del kernel. No introduje ninguna de las
correcciones de `g-profundo/` como hecho. No decido contenido: las deps y gates se marcan como
propuesta.
