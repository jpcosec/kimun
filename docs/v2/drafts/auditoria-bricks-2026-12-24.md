---
estado: borrador
posee: qué bricks siguen mal cortados y qué código sobra, al 2026-12-24
fuentes: [components, projects, docs/v2/19-polylith.md]
al: 2026-12-24
---

# Auditoría de cortes de bricks (rama refactor/partir-rdf, be174687, 2026-12-24)

Método. Comprobado: `poly check` (exit 0; warning 207: sobran parse-contract y triple-class); ciclos simulados sobre los
`require` y `lazy-call` reales de `src` (no los de tests); referencias = archivos / apariciones de los ns movidos.
«Sin uso» = sin referencias fuera de su brick (búsqueda por texto). Guía Polylith: leí component y base; no hallé página
de interface ni de varias interfaces: ese criterio viene del encargo y de 19-polylith.

## Cortes, por valor

**1. Borrar código muerto** (sin ciclos posibles; lo de más valor por menos trabajo)
- `parse-contract` (207 líneas + interface + test) y `triple-class` (257 + i + t): nadie los requiere. triple-class no tiene
  decisión en docs/v2. parse-contract sí aparece en 04-superficie-markdown.md:407 (vigente) como contrato que se
  «registra siempre»: nadie lo llama (markdown.anchors recibe `:parse-contract` del que llama). Corregir ese párrafo.
- `analysis.query` (155 + test): no tiene interface y solo lo usa su test.
- `workspace-io.clj-edit` (81): solo lo usan su interface y un test.
- Refs a tocar: deps.edn, projects/kimun/deps.edn, bb.edn, io_oracle_test.
- Decidir aparte: `workspace-io.provider` (107) no lo construye nadie en producción (test y contrato). Borrarlo deja el
  protocolo `WorkspaceIO` sin implementación y toca package-contract. No encontré decisión que lo pida (supuesto: es puerto futuro).

**2. Partir `workspace-io`** (8 interfaces, cosas sin relación; `-io` no dice nada). Sin ciclos, probado todo junto: 28 archivos / 80.
- activity → `journal` (757 líneas; usa action, session y projection: no es I/O). Solo: 18 / 42.
- author → `git` (es identidad git; requiere solo base). 8 / 12.
- files + grep → `project-files`. 12 / 30.
- clj-edit → borrar (1). Si se quiere conservar: `clojure`, también sin ciclo.
- Quedan edit (solo lo usa sdk) y provider: según (1), renombrar a `text-edit`.

**3. Partir `analysis` y `views`** (analysis son cuatro cosas que no se llaman entre sí)
- views.model + traversal + graph → `graph-model`; analysis, io → `graph-analysis`; search → `search` o brick propio;
  ast-compact → `ast-compact`. analysis desaparece; views queda con una interface. Sin ciclos: 31 / 96.
- El orden importa: sacar graph-analysis sin sacar antes views.model da el ciclo graph-analysis ↔ views (comprobado).
- Ya existe un brick `search`, que consume analysis.search: fundirlo ahí. Comprobado sin ciclo (4 archivos / 9).

**4. Git por un solo lado.** Ejecutan git por su cuenta: git.core, include.core (`git`, `git-out`, `repo-root`),
workspace-io.activity (`git-run`, `repo-root*`), workspace-io.provider y doctor. Llevarlos a `git` (solo requiere base: sin ciclo).
include deja de exportar git-out/repo-root (cli/commands/include.cljc). Refs: ~5 archivos (estimado).

**5. `out` y `envelope` son la misma puerta dos veces.** out reexporta ok/failure/exit-code/type-name de envelope: 130 llamadas
van por `out/`, 44 por `env/`. Dejar constructores en envelope y `out` solo con `emit` (o meter emit en envelope y borrar out).
29 archivos requieren out. Sin ciclos. Mecánico; mejora media. `errors` queda aparte: es otra cosa (tipo de error → exit code).

**6. `seen` carga utilidades ajenas.** `eval-ro`/`eval-rw` (32 llamadas desde la cli, nada que ver con el puntero) →
project-session, que no depende de seen: sin ciclo. `write-project-file!` (1) → project-files. seen queda en puntero + cambios.
~6 archivos de la cli.

**7. Funciones de interface sin uso fuera del brick** (quitar de la interface)
- workspace-io: append/remove/replace-top-level-form, search-docs, make-workspace-io, git-merge3, read-activities,
  blob-bytes, mirror-activity!, unified-diff, include-external-roots, normalize-edits, find-spans, span-too-large?
- capabilities (6 de 8): normalize-capability, make-catalog-provider, merge-providers, provider->code-mode-entries,
  what-if, accept-what-if! (solo tests; drafts/diseno-polylith-bricks-y-paquetes.md:424 propone what-if). Además accept-what-if!
  es lógica dentro de la interface: pasarla a la implementación.
- project-session: base-plugins, declaration-or-lock-path?, project-dir, project-files, project-propositions
- base.schema/validate, action.executor/execute, plugin/plugin-catalog, include/managed-globs (la interface; core usa config)
- contract: query-source, io-list-files, io-apply-edits!, io-record-write!, io-revert!, reader-parts (métodos de protocolo que
  nadie llama; no son borrables sin cambiar el protocolo)

**8. Duplicación menor hacia `host`.** `sha256-bytes/str/file` repetido en pkg.manifest y vocabulary.core (host ya tiene sha256-hex);
`utf8-bytes` privado en code, markdown, yaml, clojure, analysis.ast-compact y host.hash. Exponerlos en host.interface. ~7 archivos.

**9. `pkg.governance` → `pkg-governance`** (opcional). 286 líneas de lint estático, cero requires de kimun, lo llama solo pkg.resolver.
2 refs, sin ciclo. Barato; mejora chica.

**10. Nombres** (hacer junto a los cortes, no solos)
- `plugin` → son los comandos de la sesión (incluidos eval/types/view): `commands`.
- `trees` → solo guarda el contrato de un lenguaje: `language-contract` (`language` chocaría con `languages`).
- Docstrings de seen y workspace aún dicen «`runtime` component»: ese brick no existe.

## Bien como está (no cortar)

- **action** (4 interfaces): un solo asunto. executor (14 líneas) podría fundirse en hooks; no vale la pena.
- **base** (5 interfaces): sin ciclos al sacar ref+schema (29 archivos) o merkle (5), pero ganancia chica. El nombre es flojo y choca
  con «base» de Polylith; renombrarlo toca ~96 archivos: no ahora.
- **markdown** (7 interfaces): un lenguaje; varias interfaces están bien. Sacar anchors+tables no da ciclo (14 archivos), pero
  code, clojure y yaml también llevan sus anchors: sería inconsistente.
- **notation** (3): spec-export/read saldría limpio (8 archivos), pero solo lo consume sdk y es la ida y vuelta de la misma notación.
- **views** tras (3); **typing** (members es chico y del mismo concepto); **anchoring** (declared + marks); **pkg** manifest + resolver.
- **support**: dominio («sostén»), nombre ya usado en los docs. **contract**: cuatro protocolos en un lugar; repartirlos solo agrega deps.
- **host**, **envelope**, **errors**, **sldb-v1** (integración con un tercero, bien nombrado), **include** (salvo git, punto 4).
- **project-session** (653 líneas, mezcla lectura incremental y apertura de Datalevin): no cortar ahora; la parte Datalevin cae con
  Datomic (supuesto). **workspace**: un asunto. **detector**, **doctor** (depende de ~20 bricks: es lo propio de un diagnóstico).

## No revisado / límites
session, query, graph, datalevin, sdk y bases quedan fuera (session.engine-mappings tampoco tiene quien lo requiera: avisar al que
toque session). No corrí tests ni `bb`; los ciclos son simulados, no ejecutados tras mover código. No se editó nada del repo.
