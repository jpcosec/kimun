import { execFileSync } from 'node:child_process'
import { mkdtempSync, mkdirSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

function git(cwd, ...args) {
  execFileSync('git', args, { cwd, stdio: 'pipe' })
}

export function createTempKimunProject() {
  const root = mkdtempSync(join(tmpdir(), 'kimun-web-e2e-'))
  mkdirSync(join(root, 'docs'), { recursive: true })
  mkdirSync(join(root, 'src'), { recursive: true })
  mkdirSync(join(root, 'kimun'), { recursive: true })

  writeFileSync(
    join(root, 'docs', 'guia.md'),
    '# Guía\n\nPrimer párrafo de prueba.\n\n## Detalles\n\nCuerpo de detalles.\n',
    'utf8',
  )

  writeFileSync(
    join(root, 'src', 'app.clj'),
    '(ns sample.app\n  "Namespace de ejemplo.")\n\n(defn saludar\n  "Saluda a x."\n  [x]\n  (str "hola " x))\n',
    'utf8',
  )

  writeFileSync(
    join(root, 'kimun', 'rules.clj'),
    [
      '(ns sample.rules)',
      '(relation anchors "A está anclado en B.")',
      '(def-type DocGuia {:kind :document :sections ["Detalles"]})',
      '(def-type FnPura {:kind :defn :has-docstring? true})',
      '(type-of (at "docs/guia.md") DocGuia)',
      '(type-of (at "src/app.clj" {:defn "saludar"}) FnPura)',
      '(anchors intro_p1 (at "docs/guia.md" ["Guía"] {:type :paragraph :n 1}))',
      '(anchors fn_saludar (at "src/app.clj" {:defn "saludar"}))',
      '(anchors bloque_faltante (at "docs/guia.md" ["Guía"] {:type :paragraph :n 9}))',
      // A chain of terms for the focus graph: app.web -> app.api -> app.db,
      // so depth 1 and depth 2 around app.web differ; dotted names give the
      // groups and a dotted relation gives a root relation.
      '(relation usa "A usa B.")',
      '(relation usa.lectura "A lee de B.")',
      '(usa app.web app.api)',
      '(usa.lectura app.api app.db)',
      '(def-view vecindad-web "La vecindad de app.web." {:focus "app.web" :depth 2})',
      // A triangle for the edge switch: around svc.a, svc.b and svc.c sit at
      // distance 1, so svc.b -> svc.c is not a traversal edge.
      '(usa svc.a svc.b)',
      '(usa svc.a svc.c)',
      '(usa svc.b svc.c)',
      // A small state machine for the statechart notation: Vigente contains
      // Revision and Publicado; transitions_to links the states.
      '(relation transitions_to "A transita a B.")',
      '(relation contains "A contiene a B.")',
      '(contains Vigente Revision)',
      '(contains Vigente Publicado)',
      '(transitions_to Borrador Revision)',
      '(transitions_to Revision Publicado)',
      '(transitions_to Publicado Archivado)',
      // The dotted hierarchy under "app", for the hierarchy notation.
      '(def-view arbol-app "La jerarquía de app." {:hierarchy "app"})',
      '(generated "out/resumen.md"',
      '  (fn [ask]',
      '    [{:id "cabecera" :text "# Resumen compuesto"}',
      '     {:id "extracto-guia"',
      '      :text (or ((:text ask) (at "docs/guia.md" ["Guía"] {:type :paragraph :n 1})) "")',
      '      :anchor (at "docs/guia.md" ["Guía"] {:type :paragraph :n 1})}]))',
      '',
    ].join('\n'),
    'utf8',
  )

  git(root, 'init', '-q')
  git(root, 'config', 'user.email', 'test@example.com')
  git(root, 'config', 'user.name', 'Test')
  git(root, 'add', 'docs/guia.md', 'src/app.clj', 'kimun/rules.clj')
  git(root, 'commit', '-qm', 'base')

  return {
    root,
    cleanup() {
      rmSync(root, { recursive: true, force: true })
    },
  }
}
