import { mkdirSync } from 'node:fs'
import { expect, test } from '@playwright/test'
import { startBridge, stopBridge } from './support/bridgeProcess.js'
import { createTempKimunProject } from './support/tempProject.js'

// Optional: where to save the screenshots of the graph at depth 1 and 2.
const shotDir = process.env.KIMUN_E2E_SHOTS

test.describe('Graph by focus & Catalog Workspaces', () => {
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

  test('opens the graph start panel and traverses catalog types, plugins and compositions', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    page.on('console', msg => {
      if (msg.type() === 'error') errors.push(msg.text())
    })

    await page.goto(`/?bridge=${encodeURIComponent(bridgeUrl)}`)
    await expect(page.getByText('Escritura activa')).toBeVisible({ timeout: 15000 })

    // The views menu opens the graph by focus with no reference: the start
    // panel, never the whole graph.
    await page.getByRole('button', { name: 'Vistas' }).click()
    await page.getByRole('menuitem', { name: 'Grafo por foco' }).click()
    await expect(page.getByTestId('graph-start')).toBeVisible()
    await expect(page.getByTestId('kimun-graph-canvas')).toHaveCount(0)

    // Tipos, Plugins & Recetas workspace
    await page.getByRole('button', { name: 'Vistas' }).click()
    await page.getByRole('menuitem', { name: 'Tipos, Plugins & Recetas' }).click()

    // Tab 1: Tipos Universales
    await expect(page.getByText('DocGuia').first()).toBeVisible({ timeout: 15000 })
    await expect(page.getByText('FnPura').first()).toBeVisible()
    await expect(page.getByText('Válido').first()).toBeVisible()

    // Tab 2: Plugins & SDK S-Expr
    await page.getByRole('button', { name: /^Plugins & SDK S-Expr/ }).click()
    await expect(page.getByText('decompose-doc').first()).toBeVisible()
    await expect(page.getByText('Plugins registrados')).toBeVisible()
    await expect(page.getByText('declare', { exact: true }).first()).toBeVisible()
    await expect(page.getByText('eval', { exact: true }).first()).toBeVisible()

    // Tab 3: Composiciones -> Ver anclaje jumps to IDE Línea 3
    await page.getByRole('button', { name: /^Composiciones/ }).click()
    await expect(page.getByTestId('composition-preview-text')).toContainText('# Resumen compuesto')
    await expect(page.locator('[data-block-id="cabecera"]')).toContainText('Sin origen')
    const extractBlock = page.locator('[data-block-id="extracto-guia"]')
    await expect(extractBlock).toContainText('docs/guia.md')
    await extractBlock.getByRole('button', { name: 'Ver anclaje' }).click()

    // Back in IDE highlighted on Línea 3
    await expect(page.getByTestId('ide-code-viewer')).toContainText('Primer párrafo de prueba.')
    await expect(page.getByText('Línea 3')).toBeVisible()

    expect(errors).toEqual([])
  })
  test('focuses the graph on a term, widens the depth, inspects and re-focuses by double click', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    page.on('console', msg => {
      if (msg.type() === 'error') errors.push(msg.text())
    })
    await page.setViewportSize({ width: 1600, height: 900 })
    const base = `/?bridge=${encodeURIComponent(bridgeUrl)}`
    await page.goto(`${base}#/graph/app.web`)
    const panel = page.getByTestId('panel-0')
    await expect(panel).toHaveAttribute('data-view', 'graph')
    const canvas = panel.getByTestId('kimun-graph-canvas')
    const node = id => canvas.locator(`[data-node="${id}"]`)

    // Depth 1: the focus and its direct neighbour, grouped under `app`.
    await expect(node('app.web')).toBeVisible({ timeout: 15000 })
    await expect(node('app.api')).toBeVisible()
    await expect(node('app.db')).toHaveCount(0)
    await expect(canvas.locator('[data-group="group:app"]')).toBeVisible()
    await expect(node('app.api')).toBeVisible()
    await expect(panel.getByText('2 nodos · 1 aristas')).toBeVisible()
    await expect(canvas.locator('.kimun-graph-node.is-focus')).toHaveAttribute('data-node', 'app.web')
    await expect(canvas.locator('.react-flow__edge-text').getByText('usa', { exact: true })).toBeVisible()
    // The focus starts selected: the inspector shows it and its outgoing edge.
    const inspector = panel.getByTestId('graph-inspector')
    await expect(inspector.getByTestId('ref-link').first()).toHaveAttribute('data-ref', 'app.web')
    await expect(inspector.getByTestId('graph-edge-item').filter({ hasText: 'app.api' })).toContainText('usa')
    if (shotDir) {
      mkdirSync(shotDir, { recursive: true })
      await page.waitForTimeout(400)
      await page.screenshot({ path: `${shotDir}/graph-focus-depth1.png` })
    }

    // Depth 2 reaches app.db through usa.lectura.
    await panel.getByRole('radiogroup', { name: 'Profundidad' }).getByRole('radio', { name: '2' }).click()
    await expect(node('app.db')).toBeVisible({ timeout: 15000 })
    await expect(panel.getByText('3 nodos · 2 aristas')).toBeVisible()
    await expect(canvas.locator('.react-flow__edge-text').getByText('usa.lectura', { exact: true })).toBeVisible()
    if (shotDir) {
      await page.waitForTimeout(400)
      await page.screenshot({ path: `${shotDir}/graph-focus-depth2.png` })
    }

    // Outgoing only, from app.web: still the chain; incoming only: just the focus.
    await panel.getByRole('radio', { name: 'Entrantes' }).click()
    await expect(panel.getByText('1 nodos · 0 aristas')).toBeVisible({ timeout: 15000 })
    await panel.getByRole('radio', { name: 'Ambas' }).click()
    await expect(node('app.db')).toBeVisible({ timeout: 15000 })

    // Click selects: the inspector follows the node.
    await node('app.api').click()
    await expect(inspector.getByTestId('ref-link').first()).toHaveAttribute('data-ref', 'app.api')
    await expect(inspector.getByTestId('graph-edge-item')).toHaveCount(2)

    // Double click re-focuses: the URL changes and the depth stays.
    await node('app.db').dblclick()
    await expect(page).toHaveURL(/#\/graph\/app\.db$/)
    await expect(canvas.locator('.kimun-graph-node.is-focus')).toHaveAttribute('data-node', 'app.db', { timeout: 15000 })
    await expect(node('app.web')).toBeVisible()
    await page.goBack()
    await expect(page).toHaveURL(/#\/graph\/app\.web$/)
    await expect(canvas.locator('.kimun-graph-node.is-focus')).toHaveAttribute('data-node', 'app.web', { timeout: 15000 })

    // A Datalog query replaces the focus until it is cleared.
    await panel.getByRole('textbox', { name: 'Query Datalog' })
      .fill('[:find ?n :where [?p :prop/a ?e] [?e :term/name ?n]]')
    await panel.getByRole('button', { name: 'Ejecutar query' }).click()
    await expect(node('intro_p1')).toBeVisible({ timeout: 15000 })
    await expect(panel.getByText('query activa')).toBeVisible()
    await panel.getByRole('button', { name: 'Limpiar query' }).click()
    await expect(node('intro_p1')).toHaveCount(0, { timeout: 15000 })
    await expect(node('app.web')).toBeVisible()

    // With no reference: the declared views; one opens in the graph.
    await page.goto(`${base}#/graph`)
    const start = page.getByTestId('graph-start')
    await expect(start).toBeVisible({ timeout: 15000 })
    await start.getByRole('button', { name: 'vecindad-web' }).click()
    await expect(page).toHaveURL(/#\/graph\/view%3Avecindad-web$/)
    await expect(page.getByTestId('panel-0').getByTestId('kimun-graph-canvas').locator('[data-node="app.db"]'))
      .toBeVisible({ timeout: 15000 })
    await expect(page.getByTestId('panel-0').getByText('vista vecindad-web')).toBeVisible()

    expect(errors).toEqual([])
  })

  test('hides the edges between nodes at the same distance until the switch shows them all', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    page.on('console', msg => {
      if (msg.type() === 'error') errors.push(msg.text())
    })
    await page.setViewportSize({ width: 1600, height: 900 })
    await page.goto(`/?bridge=${encodeURIComponent(bridgeUrl)}#/graph/svc.a`)
    const panel = page.getByTestId('panel-0')
    const canvas = panel.getByTestId('kimun-graph-canvas')
    const drawnEdges = canvas.locator('.react-flow__edge')

    await expect(canvas.locator('[data-node="svc.c"]')).toBeVisible({ timeout: 15000 })
    await expect(panel.getByText('3 nodos · 2 aristas')).toBeVisible()
    await expect(panel.getByText('1 aristas ocultas')).toBeVisible()
    await expect(drawnEdges).toHaveCount(2)
    await expect(panel.getByTestId('graph-looked'))
      .toHaveText('Miré: vecindad de svc.a, profundidad 1, ambas direcciones, 2 aristas, 1 ocultas, 0 firmes, 0 movidos, 0 sueltos')
    // Drawn along the ELK route; the focus is selected, so its edges are not dimmed.
    await expect(canvas.locator('.react-flow__edge-routed')).toHaveCount(2)
    await expect(canvas.locator('.react-flow__edge.dimmed')).toHaveCount(0)

    await panel.getByRole('switch', { name: 'Todas las aristas' }).click()
    await expect(panel.getByText('3 nodos · 3 aristas')).toBeVisible({ timeout: 15000 })
    await expect(panel.getByText('aristas ocultas')).toHaveCount(0)
    await expect(drawnEdges).toHaveCount(3)
    // svc.b -> svc.c does not touch the focus: it is dimmed.
    await expect(canvas.locator('.react-flow__edge.dimmed')).toHaveCount(1)

    await panel.getByRole('switch', { name: 'Todas las aristas' }).click()
    await expect(panel.getByText('1 aristas ocultas')).toBeVisible({ timeout: 15000 })
    await expect(drawnEdges).toHaveCount(2)

    expect(errors).toEqual([])
  })
})
