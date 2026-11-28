import { appendFileSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { expect, test } from '@playwright/test'
import { startBridge, stopBridge } from './support/bridgeProcess.js'
import { createTempKimunProject } from './support/tempProject.js'

// Drags from the source dot of node `from` to the node `to` (React Flow onConnect).
async function connect(page, canvas, from, to) {
  const fromNode = canvas.locator(`.react-flow__node:has(> [data-node="${from}"])`)
  await fromNode.hover()
  const handle = fromNode.locator('.react-flow__handle.source')
  const a = await handle.boundingBox()
  const b = await canvas.locator(`[data-node="${to}"]`).boundingBox()
  await page.mouse.move(a.x + a.width / 2, a.y + a.height / 2)
  await page.mouse.down()
  await page.mouse.move(b.x + b.width / 2, b.y + b.height / 2, { steps: 12 })
  await page.mouse.up()
}

test.describe('Creating a relation from the graph', () => {
  let fixture
  let bridgeProcess
  let bridgeUrl

  test.beforeEach(async () => {
    fixture = createTempKimunProject()
    const started = startBridge(fixture.root, { author: 'Ana E2E' })
    bridgeProcess = started.process
    bridgeUrl = await started.ready
  })

  test.afterEach(async () => {
    await stopBridge(bridgeProcess)
    fixture?.cleanup()
  })

  test('connects two terms with a new relation into kimun/notas.clj, signed by its author, then survives a conflict', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    page.on('console', msg => {
      if (msg.type() === 'error') errors.push(msg.text())
    })
    await page.setViewportSize({ width: 1600, height: 900 })
    await page.goto(`/?bridge=${encodeURIComponent(bridgeUrl)}#/graph/app.web`)
    await expect(page.getByText('Escritura activa')).toBeVisible({ timeout: 15000 })
    const panel = page.getByTestId('panel-0')
    const canvas = panel.getByTestId('kimun-graph-canvas')
    await expect(canvas.locator('[data-node="app.api"]')).toBeVisible({ timeout: 15000 })
    await expect(panel.getByText('2 nodos · 1 aristas')).toBeVisible()
    const notas = join(fixture.root, 'kimun', 'notas.clj')

    // A new relation: it asks for its docstring; the file does not exist yet.
    await connect(page, canvas, 'app.api', 'app.web')
    const dialog = page.getByTestId('relation-dialog')
    await expect(dialog).toBeVisible()
    await expect(dialog.getByRole('textbox', { name: 'Archivo destino' })).toHaveValue('kimun/notas.clj')
    await expect(dialog.getByText('No existe: se crea con su (ns …).')).toBeVisible()
    await dialog.getByRole('textbox', { name: 'Relación' }).fill('explica')
    await expect(dialog.getByText('Relación nueva: se declara primero con (relation …).')).toBeVisible()
    await expect(dialog.getByRole('button', { name: 'Declarar' })).toBeDisabled()
    await dialog.getByRole('textbox', { name: 'Qué significa (docstring)' }).fill('A explica B.')
    await dialog.getByRole('button', { name: 'Declarar' }).click()
    await expect(dialog).toHaveCount(0, { timeout: 15000 })

    // Principle 6: what the bridge writes carries its author (KIMUN_AUTHOR) and when.
    const signed = '\\^\\{:by "Ana E2E" :at "\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\dZ"\\} '
    expect(readFileSync(notas, 'utf8')).toMatch(new RegExp(
      '^\\(ns kimun\\.notas\\)\\n' + signed + '\\(relation explica "A explica B\\."\\)\\n'
      + signed + '\\(explica app\\.api app\\.web\\)\\n$'))
    await expect(panel.getByText('2 nodos · 2 aristas')).toBeVisible({ timeout: 15000 })
    await expect(canvas.locator('.react-flow__edge-text').getByText('explica', { exact: true })).toBeVisible()

    // The inspector of the focus (app.web, selected) says who declared each of its relations.
    const inspector = panel.getByTestId('graph-inspector')
    await expect(inspector.getByTestId('graph-edge-provenance').getByText('declarada por Ana E2E', { exact: true })).toBeVisible()
    await expect(inspector.getByTestId('graph-edge-provenance').getByText('declarada (sin autor)', { exact: true })).toBeVisible()

    // Now it exists (completed from a prefix); the file changes on disk after
    // the dialog read its hash: 409, nothing written, Recargar, retry.
    await connect(page, canvas, 'app.web', 'app.api')
    await expect(dialog).toBeVisible()
    await dialog.getByRole('textbox', { name: 'Relación' }).fill('expl')
    await dialog.getByTestId('relation-suggestions').getByRole('button', { name: 'explica' }).click()
    await expect(dialog.getByText(/^Existente en kimun\.notas/)).toBeVisible()
    await expect(dialog.getByRole('textbox', { name: 'Qué significa (docstring)' })).toHaveCount(0)
    await expect(dialog.getByRole('button', { name: 'Declarar' })).toBeEnabled()
    appendFileSync(notas, ';; otra sesión\n')
    const external = readFileSync(notas, 'utf8')
    await dialog.getByRole('button', { name: 'Declarar' }).click()
    const conflict = dialog.getByTestId('relation-conflict')
    await expect(conflict).toContainText('El archivo destino cambió en disco')
    expect(readFileSync(notas, 'utf8')).toBe(external)
    await expect(dialog.getByRole('button', { name: 'Declarar' })).toBeDisabled()
    await conflict.getByRole('button', { name: 'Recargar' }).click()
    await expect(conflict).toHaveCount(0)
    await dialog.getByRole('button', { name: 'Declarar' }).click()
    await expect(dialog).toHaveCount(0, { timeout: 15000 })
    expect(readFileSync(notas, 'utf8').slice(external.length)).toMatch(new RegExp('^' + signed + '\\(explica app\\.web app\\.api\\)\\n$'))
    expect(readFileSync(notas, 'utf8').startsWith(external)).toBe(true)
    await expect(panel.getByText('2 nodos · 3 aristas')).toBeVisible({ timeout: 15000 })

    // The browser logs the two expected answers: the missing destination
    // (404 on its hash) and the conflict (409); nothing else.
    expect(errors).toEqual([
      'Failed to load resource: the server responded with a status of 404 (Not Found)',
      'Failed to load resource: the server responded with a status of 409 (Conflict)',
    ])
  })
})
