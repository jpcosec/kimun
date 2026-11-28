import { execFileSync } from 'node:child_process'
import { readFileSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { expect, test } from '@playwright/test'
import { startBridge, stopBridge } from './support/bridgeProcess.js'
import { createTempKimunProject } from './support/tempProject.js'

// Sostén (docs/v2/principios.md, principle 7): a node that stands on a
// paragraph; the paragraph is edited on disk and the node is loose in the
// graph, with its consequence; re-anchoring it from the document with a reason
// writes the reason in the declaration, shows it pending until the new text is
// marked as seen (a commit here) and then firm.

function git(cwd, ...args) {
  execFileSync('git', args, { cwd, stdio: 'pipe' })
}
test.describe('Sostén: certainty and re-anchoring', () => {
  let fixture
  let bridgeProcess
  let bridgeUrl

  test.beforeEach(async () => {
    fixture = createTempKimunProject()
    writeFileSync(
      join(fixture.root, 'kimun', 'sosten.clj'),
      [
        '(ns sample.sosten)',
        '(relation apoya "A apoya B.")',
        '(relation sigue "A sigue a B.")',
        '(apoya (at "docs/guia.md" ["Guía" "Detalles"] {:type :paragraph :n 1}) decision.alcance)',
        '(sigue tarea.informe decision.alcance)',
        '',
      ].join('\n'),
      'utf8',
    )
    const started = startBridge(fixture.root, { author: 'Ana E2E' })
    bridgeProcess = started.process
    bridgeUrl = await started.ready
  })

  test.afterEach(async () => {
    await stopBridge(bridgeProcess)
    fixture?.cleanup()
  })

  test('an edited anchor leaves the node loose; re-anchored it is pending until committed, then firm', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    page.on('console', msg => {
      if (msg.type() === 'error') errors.push(msg.text())
    })
    await page.setViewportSize({ width: 1600, height: 900 })
    const base = `/?bridge=${encodeURIComponent(bridgeUrl)}`
    const sosten = join(fixture.root, 'kimun', 'sosten.clj')
    const graphUrl = `${base}#/graph/${encodeURIComponent('decision.alcance')}`

    // The anchored paragraph is edited on disk: it is still found, but it is
    // not what HEAD keeps (no store here, so HEAD is the stored fingerprint).
    writeFileSync(join(fixture.root, 'docs', 'guia.md'),
      '# Guía\n\nPrimer párrafo de prueba.\n\n## Detalles\n\nCuerpo de detalles, ahora con otro alcance.\n', 'utf8')

    await page.goto(graphUrl)
    const panel = page.getByTestId('panel-0')
    const canvas = panel.getByTestId('kimun-graph-canvas')
    const node = canvas.locator('[data-node="decision.alcance"]')
    await expect(node).toHaveAttribute('data-certainty', 'loose', { timeout: 15000 })
    await expect(panel.getByTestId('graph-looked')).toContainText('0 firmes, 0 movidos, 1 suelto')
    const support = panel.getByTestId('graph-support')
    await expect(support).toHaveAttribute('data-state', 'loose')
    await expect(support.getByTestId('graph-support-item')).toHaveAttribute('data-status', 'changed')
    await expect(support.getByTestId('graph-support-pending')).toHaveCount(0)
    await expect(support.getByTestId('graph-consequences')).toContainText('tarea.informe')

    // Re-anchor it from the document: the edited block offers it; the new
    // anchor is the whole section «Detalles», whose text is not the commit's.
    await page.goto(`${base}#/document/${encodeURIComponent('doc:docs/guia.md')}`)
    await expect(page.getByText('Escritura activa')).toBeVisible({ timeout: 15000 })
    const reader = page.getByTestId('panel-0').getByTestId('document-reader')
    const block = reader.locator('[data-testid="doc-block"]').filter({ hasText: 'otro alcance' })
    await expect(block).toHaveAttribute('data-status', 'changed', { timeout: 15000 })
    await block.getByRole('button', { name: 'Anclar de nuevo' }).click()
    const dialog = page.getByTestId('reanchor-dialog')
    await expect(dialog).toBeVisible()
    await expect(dialog.getByRole('button', { name: 'Anclar' })).toBeDisabled()
    await dialog.getByTestId('reanchor-target').selectOption({ label: 'Detalles: ## Detalles' })
    await expect(dialog.getByRole('button', { name: 'Anclar' })).toBeDisabled()
    await dialog.getByRole('textbox', { name: 'Motivo' }).fill('El alcance ahora es toda la sección.')
    await dialog.getByRole('button', { name: 'Anclar' }).click()
    await expect(dialog).toHaveCount(0, { timeout: 15000 })

    // The old declaration stays; the new one says who, when, why and what it replaces.
    const text = readFileSync(sosten, 'utf8')
    expect(text).toContain('(apoya (at "docs/guia.md" ["Guía" "Detalles"] {:type :paragraph :n 1}) decision.alcance)')
    expect(text).toMatch(/\^\{:by "Ana E2E" :at "[^"]+" :reason "El alcance ahora es toda la sección\." :replaces "[0-9a-f]+"\} \(apoya \(at "docs\/guia\.md" \["Guía" "Detalles"\]\) decision\.alcance\)\n$/)
    // The re-anchored row is reviewed; the new anchor waits to be marked as seen.
    await expect(block.getByRole('button', { name: 'Anclar de nuevo' })).toHaveCount(0, { timeout: 15000 })
    const heading = reader.locator('[data-testid="doc-block"]').filter({ has: page.locator('h2', { hasText: 'Detalles' }) })
    await expect(heading.getByTestId('doc-pending')).toHaveText('pendiente de marcar como visto')

    // Its only support is now the section, changed against HEAD: still loose, but pending.
    await page.goto(graphUrl)
    await expect(support.getByTestId('graph-support-item')).toHaveAttribute('data-status', 'changed', { timeout: 15000 })
    await expect(node).toHaveAttribute('data-certainty', 'loose')
    await expect(support.getByTestId('graph-support-pending')).toHaveText('pendiente de marcar como visto')

    // Marking it as seen: here a commit (HEAD is the fingerprint without a store).
    git(fixture.root, 'add', '-A')
    git(fixture.root, 'commit', '-qm', 'el alcance cambió')
    await page.reload()
    await expect(node).toHaveAttribute('data-certainty', 'firm', { timeout: 15000 })
    await expect(support).toHaveAttribute('data-state', 'firm')
    await expect(support.getByTestId('graph-support-pending')).toHaveCount(0)
    expect(errors).toEqual([])
  })
})
