import { expect, test } from '@playwright/test'
import { startBridge, stopBridge } from './support/bridgeProcess.js'
import { createTempKimunProject } from './support/tempProject.js'

test.describe('Kernel DB Graph & Catalog Workspaces', () => {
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

  test('renders real proposition graph and traverses catalog types, plugins and compositions', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    page.on('console', msg => {
      if (msg.type() === 'error') errors.push(msg.text())
    })

    await page.goto(`/?bridge=${encodeURIComponent(bridgeUrl)}`)
    await expect(page.getByText('Escritura activa')).toBeVisible({ timeout: 15000 })

    // Grafo BD workspace
    // The side nav became the views menu (task-web-navegacion-por-referencias).
    await page.getByRole('button', { name: 'Vistas' }).click()
    await page.getByRole('menuitem', { name: 'Grafo BD' }).click()
    const canvas = page.getByTestId('kimun-graph-canvas')
    await expect(canvas).toBeVisible()
    const graphNodes = canvas.locator('.kimun-graph-node')
    await expect(graphNodes.first()).toBeVisible({ timeout: 15000 })
    expect(await graphNodes.count()).toBeGreaterThan(2)

    await expect(page.getByText(/\d+ nodos · \d+ aristas/)).toBeVisible()
    await page.getByRole('button', { name: 'Vecindad' }).click()
    await expect(page.getByText('Nodo del Kernel DB')).toBeVisible()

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
})
