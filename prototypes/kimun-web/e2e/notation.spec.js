import { mkdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { expect, test } from '@playwright/test'
import { startBridge, stopBridge } from './support/bridgeProcess.js'
import { createTempKimunProject } from './support/tempProject.js'

// Optional: where to save the screenshots of both notations.
const shotDir = process.env.KIMUN_E2E_SHOTS

// The text of every <text> of the drawn SVG.
async function svgLabels(panel) {
  return panel.getByTestId('notation-canvas').locator('svg text').allTextContents()
}

test.describe('Notation view (drawing migrated from graph_ui)', () => {
  let fixture
  let bridgeProcess
  let bridgeUrl

  test.beforeEach(async () => {
    fixture = createTempKimunProject()
    const started = startBridge(fixture.root)
    bridgeProcess = started.process
    bridgeUrl = await started.ready
  })

  test.afterEach(async () => {
    await stopBridge(bridgeProcess)
    fixture?.cleanup()
  })

  test('draws a state machine as a statechart, opens a state at the side and downloads its spec YAML', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    await page.setViewportSize({ width: 1600, height: 900 })
    await page.goto(`/?bridge=${encodeURIComponent(bridgeUrl)}#/graph/Vigente`)
    await expect(page.getByTestId('panel-0')).toHaveAttribute('data-view', 'graph')
    await expect(page.getByTestId('panel-0').getByTestId('kimun-graph-canvas')).toBeVisible({ timeout: 15000 })

    // From the graph: the same reference, drawn with a notation at the side.
    await page.getByTestId('panel-0').getByRole('button', { name: 'Ver como notación' }).click()
    const panel = page.getByTestId('panel-1')
    await expect(panel).toHaveAttribute('data-view', 'notation')
    await expect(panel.getByTestId('notation-canvas').locator('svg')).toHaveAttribute('data-diagram', 'component', { timeout: 15000 })

    await panel.getByRole('radio', { name: '2' }).click()
    await panel.getByRole('combobox', { name: 'Notación' }).click()
    await page.getByRole('option', { name: 'Statechart' }).click()
    const svg = panel.getByTestId('notation-canvas').locator('svg')
    await expect(svg).toHaveAttribute('data-diagram', 'state', { timeout: 15000 })
    await expect.poll(() => svgLabels(panel)).toEqual(expect.arrayContaining(['Vigente', 'Borrador', 'Revision', 'Publicado', 'Archivado']))
    // Vigente contains Revision and Publicado: a container, not a box with lines.
    await expect(svg.locator('g.nv-node.is-container[data-id="Vigente"]')).toHaveCount(1)
    await expect(svg.locator('g.nv-edge')).toHaveCount(3)
    // The drawing says its rules, what it keeps and the links it left out.
    await expect(panel.getByTestId('notation-projection'))
      .toHaveText(/^Reglas: notation-contract §4-§6 con la notación statechart · conserva una parte · \d+ links? sin dibujar$/)
    // And what the view looked at, from the :looked of render-view.
    await expect(panel.getByTestId('notation-looked')).toHaveText(/^Miré: vecindad de \S+, profundidad 2, ambas direcciones, \d+ aristas?/)
    if (shotDir) {
      mkdirSync(shotDir, { recursive: true })
      await page.screenshot({ path: join(shotDir, 'notation-statechart.png') })
    }

    const [download] = await Promise.all([
      page.waitForEvent('download'),
      panel.getByRole('button', { name: 'Descargar spec YAML' }).click(),
    ])
    const yaml = readFileSync(await download.path(), 'utf8')
    // export-spec quotes every key and string (`"type": "state"`), so the
    // `type:` key is matched with or without its quotes.
    expect(yaml).toMatch(/^"?type"?:\s*"?state"?\s*$/m)
    expect(yaml).toContain('Borrador')
    // The way back: the YAML read again lost nothing of the states and transitions.
    await expect(panel.getByTestId('notation-export-lost')).toHaveText('Al volver no se perdió nada')

    // A click on a state opens its reference at the side, in its natural view.
    await svg.locator('g.nv-node[data-id="Borrador"]').click()
    await expect(page.getByTestId('panel-2')).toHaveAttribute('data-view', 'graph')
    expect(decodeURIComponent(page.url())).toContain('graph/Borrador')
    expect(errors).toEqual([])
  })

  test('draws a declared hierarchy with the hierarchy notation, which has no spec YAML', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    await page.setViewportSize({ width: 1400, height: 900 })
    await page.goto(`/?bridge=${encodeURIComponent(bridgeUrl)}#/notation/${encodeURIComponent('view:arbol-app')}`)
    const panel = page.getByTestId('panel-0')
    await expect(panel).toHaveAttribute('data-view', 'notation')
    const svg = panel.getByTestId('notation-canvas').locator('svg')
    await expect(svg).toHaveAttribute('data-diagram', 'hierarchy', { timeout: 15000 })
    await expect(panel.getByRole('combobox', { name: 'Notación' })).toContainText('Hierarchy')
    await expect.poll(() => svgLabels(panel)).toEqual(expect.arrayContaining(['app', 'app.web', 'app.api', 'app.db']))
    // The group "app" holds the three nodes.
    await expect(svg.locator('g.nv-node.is-container[data-id="group:app"]')).toHaveCount(1)
    await expect(panel.getByRole('button', { name: 'Descargar spec YAML' })).toBeDisabled()
    await expect(panel.getByRole('button', { name: 'Descargar SVG' })).toBeEnabled()
    if (shotDir) {
      mkdirSync(shotDir, { recursive: true })
      await page.screenshot({ path: join(shotDir, 'notation-hierarchy.png') })
    }

    // A view the bridge refuses shows its error envelope inside the view.
    await page.goto(`/?bridge=${encodeURIComponent(bridgeUrl)}#/notation/NoExiste`)
    await expect(page.getByTestId('panel-0').getByText('No se pudo dibujar la vista con esta notación')).toBeVisible({ timeout: 15000 })
    await expect(page.getByTestId('panel-0').getByTestId('notation-canvas')).toHaveCount(0)
    expect(errors).toEqual([])
  })
})
