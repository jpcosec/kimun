import { mkdirSync } from 'node:fs'
import { expect, test } from '@playwright/test'
import { startBridge, stopBridge } from './support/bridgeProcess.js'
import { createTempKimunProject } from './support/tempProject.js'

// Optional: where to save the screenshot of the shell with two panels.
const shotDir = process.env.KIMUN_E2E_SHOTS

test.describe('Navigation by references', () => {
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

  test('opens a file from the palette, opens it beside in another view, goes back and restores panels from the URL', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    page.on('console', msg => {
      if (msg.type() === 'error') errors.push(msg.text())
    })
    await page.setViewportSize({ width: 1600, height: 900 })
    const base = `/?bridge=${encodeURIComponent(bridgeUrl)}`
    await page.goto(base)
    await expect(page.getByText('Escritura activa')).toBeVisible({ timeout: 15000 })
    await expect(page.getByTestId('panel-0')).toHaveAttribute('data-view', 'ide')

    // Palette: Ctrl+K, type, ArrowDown + Enter opens the file here.
    await page.keyboard.press('Control+k')
    const query = page.getByRole('combobox', { name: 'Buscar archivos y términos' })
    await expect(query).toBeFocused()
    await query.fill('guia')
    await expect(page.getByRole('option', { name: /docs\/guia\.md/ })).toBeVisible()
    await query.press('ArrowDown')
    await query.press('Enter')
    // A document opens in its natural view, the document reader.
    await expect(page).toHaveURL(/#\/document\/doc%3Adocs%2Fguia\.md$/)
    const first = page.getByTestId('panel-0')
    await expect(first.getByTestId('document-markdown')).toContainText('Primer párrafo de prueba.')
    // The panel header shows the reference with its origin.
    await expect(first.locator('.kimun-panel-header').getByText('fuente')).toBeVisible()

    // A term from the palette with Shift+Enter opens beside, in the graph.
    await page.keyboard.press('Control+k')
    await query.fill('docg')
    await expect(page.getByRole('option', { name: /DocGuia/ })).toBeVisible()
    await query.press('Shift+Enter')
    await expect(page).toHaveURL(/#\/document\/doc%3Adocs%2Fguia\.md\|graph\/DocGuia\?a=1$/)
    const second = page.getByTestId('panel-1')
    await expect(second).toHaveAttribute('data-view', 'graph')
    await expect(second.getByTestId('kimun-graph-canvas')).toBeVisible()

    // The file's RefLink in the reader's toolbar opens it beside in its
    // natural view, then the views menu turns that new panel into Autoría.
    await first.getByTestId('document-reader').getByTestId('ref-link').first()
      .getByRole('button', { name: 'Abrir al lado' }).click()
    await expect(page.getByTestId('panel-2')).toHaveAttribute('data-view', 'graph')
    await expect(page).toHaveURL(/#\/document\/doc%3Adocs%2Fguia\.md\|document\/doc%3Adocs%2Fguia\.md\|graph\/DocGuia\?a=1$/)
    await page.getByRole('button', { name: 'Vistas' }).click()
    await page.getByRole('menuitem', { name: 'Autoría & Bloques' }).click()
    await expect(page).toHaveURL(/#\/document\/doc%3Adocs%2Fguia\.md\|author\/doc%3Adocs%2Fguia\.md\|graph\/DocGuia\?a=1$/)
    await expect(page.getByTestId('panel-1').getByRole('button', { name: /paragraph #1.*L3/ })).toBeVisible({ timeout: 15000 })
    await expect(page.getByTestId('panel-2')).toHaveAttribute('data-view', 'graph')

    if (shotDir) {
      mkdirSync(shotDir, { recursive: true })
      // Close the author panel first so the shot shows exactly two panels.
      await page.getByRole('button', { name: 'Cerrar panel 2' }).click()
      await expect(page.getByTestId('panel-2')).toHaveCount(0)
      await page.screenshot({ path: `${shotDir}/shell-two-panels.png` })
      await page.goBack()
      await expect(page.getByTestId('panel-2')).toHaveAttribute('data-view', 'graph')
    }

    // Browser back: Autoría -> document -> the two panels before the side opening.
    await page.goBack()
    await expect(page.getByTestId('panel-1')).toHaveAttribute('data-view', 'document')
    await page.goBack()
    await expect(page.getByTestId('panel-2')).toHaveCount(0)
    await expect(page.getByTestId('panel-1')).toHaveAttribute('data-view', 'graph')
    await page.goBack()
    await expect(page.getByTestId('panel-1')).toHaveCount(0)
    await expect(page.getByTestId('panel-0').getByTestId('document-markdown')).toContainText('Primer párrafo de prueba.')
    await page.goForward()
    await expect(page.getByTestId('panel-1')).toHaveAttribute('data-view', 'graph')

    // A fresh load of a URL restores the panels, the anchor focus and the active panel.
    const anchor = encodeURIComponent('at:docs/guia.md#[["Guía"] {:type :paragraph, :n 1}]')
    await page.goto(`${base}#/graph/DocGuia|ide/${anchor}?a=1`)
    await expect(page.getByTestId('panel-0')).toHaveAttribute('data-view', 'graph')
    await expect(page.getByTestId('panel-1')).toHaveAttribute('data-view', 'ide')
    await expect(page.getByTestId('panel-1')).toHaveAttribute('data-active', 'true')
    await expect(page.getByTestId('panel-1').getByText('Línea 3')).toBeVisible({ timeout: 15000 })
    await expect(page.getByTestId('panel-1').locator('.kimun-panel-header').getByText('vigente')).toBeVisible()

    // Modal: the graph inspector's link opens the term in a modal; Esc closes
    // it and the address does not change.
    await page.getByTestId('panel-0').getByRole('button', { name: 'Abrir en modal' }).first().click()
    await expect(page.getByTestId('kimun-modal')).toBeVisible()
    await page.keyboard.press('Escape')
    await expect(page.getByTestId('kimun-modal')).toHaveCount(0)
    // Clicking in the graph panel made it active; the modal left no trace.
    await expect(page).toHaveURL(new RegExp(`#/graph/DocGuia\\|ide/${anchor.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}$`))

    expect(errors).toEqual([])
  })
})
