# Promesas de la spec → tests que las prueban

Trazabilidad entre cada enunciado normativo de `docs/v2/02-sustrato-computacional.md` y
`docs/v2/04-superficie-markdown.md` y el test que **fallaría si la promesa se rompiera**. Un test
que compara la función consigo misma no cuenta. El estado de lo implementado lo dan los tests y
`05-estado.md`.

Leyenda: `ok` probado · `oracle` probado además por una implementación independiente.

## §2.1 — contenido canónico

| promesa | test |
|---|---|
| NFC antes de imprimir; NFD y NFC ⇒ mismos bytes canónicos | canon_test/nfc-equivalence |
| claves de mapa y sets sin orden; vectores con orden; un espacio | canon_test/printed-form, map-key-order-insensitive, set-order-insensitive, vector-order-sensitive |
| floats/ratios/#inst/#uuid/chars rechazados (también anidados) | canon_test/rejects-non-admitted |
| enteros sin `+` ni ceros; keywords con caracteres especiales | canon_test |
| normalize idempotente y estable al hash | canon_test/normalize-is-idempotent-and-hash-stable |

## §04 — superficie Markdown (perfil SLDB-MD)

| promesa | test |
|---|---|
| inv. 8: `(cst/text (cst/parse s)) == s` ∀ `s` (`\r\n`, tabs, blancos finales, sin salto final, vacío) | cst_test/lossless-for-any-string, lossless-edge-cases |
| reglas de segmentación §3.1 (fences `~` vs `` ` `` y longitud, quote cortado por blanco, listas por familia de marcador, blanco+indentado, continuación perezosa, html/table hasta blanco) | cst_test/segmentation-rules |
| inv. 9: `(parse (render A)) == A` ∀ `A` canónico (`gen-ast`) | roundtrip_test/parse-render-identity (10×300 en desarrollo, 150 en suite) |
| `render` idempotente | roundtrip_test/render-is-idempotent |
| escapes: todo grafema escapable y todo inicio de línea peligroso vuelven literal (párrafo y heading) | roundtrip_test/escapes-round-trip |
| inline §5: cada regla de `:unparsed`, `snake_case` literal, code span con backticks internos, links con énfasis, `<`/`_`/`!`/`]` | inline_test/profile-rules |
| orden canónico y validez de marcas §4; offsets en grafemas; NFC antes de offsets | inline_test/marks-canonical-order, grapheme-offsets |
| deletreos canónicos (heading, viñetas, numeración desde `:start`, soft breaks, quotes, fences, blancos indentados en items) | roundtrip_test/canonical-spellings |
| fixture dorado `profile.md` ⇄ `profile.ast.edn`, render byte a byte | roundtrip_test/golden-profile |
| fixture `outside-profile.md`: informe congelado, opacos verbatim, estable | plan_test/golden-outside-profile |
| `TextSegmenter`: `(apply str (graphemes s)) == s`, clústeres UAX #29 | inline_test/grapheme-offsets (emoji ZWJ, é) |

## Pista S0 — CLI `kimun` y distribución (docs/v2/06, 08)

| promesa | test |
|---|---|
| `kimun --version` lee `resources/VERSION`; `version` es alias | cli/main_test/version-matches-resources-VERSION |
| envelope `{:ok :command :store :revision :data :warnings}` / `{:ok false :error :exit}` en json/edn/text | cli/main_test/edn-format-round-trips-the-envelope, text-format-is-human-readable, json-format-renders-namespaced-types-as-strings |
| primer token desconocido ⇒ superficie del evaluador (stub `:eval/not-available`, exit 6 hasta S4) | cli/main_test/unknown-first-token-is-the-evaluator-stub |
| opción desconocida / `--format` inválido / valor ausente ⇒ exit 6 | cli/main_test/unknown-option-is-a-usage-error |
| anillo `kimun.*` y regla "sin `def` mutable en anillo 0" | lint_test |
