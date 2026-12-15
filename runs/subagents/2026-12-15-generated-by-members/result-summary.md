# Generación por miembros de una clase leída — evidencia

Commit: 97334dc0 feat(declare): generation by members of a read class

## Validación ejecutada (local, flock + memcap 3)
- `bb lint` — rings and docstrings ok: 294 files, 27 packages; versions ok.
- `bb test kimun.cli.generate-sets-test kimun.cli.generate-test kimun.cli.generate-orphans-test kimun.cli.golden-test`
  — {:test 20, :pass 234, :fail 0, :error 0, :namespaces 4}
- Prueba manual por CLI: proyecto temporal con (generated (files "docs/*.md") ruta ficha);
  generate creó out/docs/a.md.gen.md; al agregar docs/c.md sin tocar la declaración,
  --check lo reportó :missing (exit 3).

## Alcance
- Macro `generated` con forma (files patrón): registra generated-set en metadata.
- Expansión en ops generation-context tras las readings; receta recibe ask + :member.
- Path-fn que falla o no devuelve string: declare/bad-generated.
- Fuera de alcance (quedan en la nota de tutor_apoe): [clojure.string :as str] en el sci
  de declaraciones, parse-long/Long.parseLong, timeout opaco de recetas con ask completo,
  roundtrip de models no byte a byte.

## Hallazgos secundarios corregidos en el mismo corte
- [clojure.string :as str] ya no es unknown-context: los requires stdlib no son context-requires.
- parse-long y Long/parseLong resuelven en el sci de declaraciones.
- Tests: kimun.declare.declare-test + declare-project-test + generate-sets: 25 tests / 173 pass.
- Quedan: timeout opaco de recetas con ask completo; roundtrip de models no byte a byte.

## Follow-up tutor_apoe (path-fn con lo leído)
- path-fn de dos args recibe (member member-props); el de un arg sigue valiendo (fallback por aridad).
- Respuesta nil = miembro saltado sin error.
- Tests: generate-sets + generate + orphans: 19 tests / 232 pass (incluye caso frontmatter parent).

## Hallazgos (3) y (4) de la nota original
- (3) ask memoizado por corrida (:about/:about-path/:members/:terms); el timeout de una
  receta por miembros nombra :member. Test: kimun.declare.generate-test.
- (4) compare-roundtrip reporta :semantic? (re-lectura del texto renderizado == payload);
  un diff solo de normalización ya no es una pérdida :yaml-or-section-normalization.
  Test: kimun.models.projection-test roundtrip-reports-semantic-equality-separately-from-bytes.
