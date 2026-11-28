import { mkdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { expect, test } from '@playwright/test'
import { startBridge, stopBridge } from './support/bridgeProcess.js'
import { createTempKimunProject } from './support/tempProject.js'

// Optional: where to save the screenshot of a document with its graph beside.
const shotDir = process.env.KIMUN_E2E_SHOTS

test.describe('Document view', () => {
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

  test('browses to a document, reads its marking highlighted and opens the nodes of the marking beside', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    page.on('console', msg => {
      if (msg.type() === 'error') errors.push(msg.text())
    })
    await page.setViewportSize({ width: 1600, height: 900 })
    const base = `/?bridge=${encodeURIComponent(bridgeUrl)}`
    await page.goto(`${base}#/document`)

    // The browser: grouped by folder, filtered by kind and path.
    const first = page.getByTestId('panel-0')
    const browser = first.getByTestId('document-browser')
    await expect(browser.locator('[data-folder="docs"]')).toContainText('guia.md', { timeout: 15000 })
    await expect(browser.locator('[data-folder="kimun"]')).toContainText('rules.clj')
    await browser.getByRole('radio', { name: 'Markdown' }).click()
    await expect(browser.locator('[data-folder="kimun"]')).toHaveCount(0)
    await browser.getByRole('textbox', { name: 'Filtrar por ruta' }).fill('guia')
    await browser.getByTestId('ref-link').filter({ hasText: 'guia.md' }).getByRole('button', { name: 'guia.md' }).click()
    await expect(page).toHaveURL(/#\/document\/doc%3Adocs%2Fguia\.md$/)

    // The reader: the anchored paragraph is highlighted as vigente; hovering
    // it shows the proposition that comes out of it; the broken anchor is
    // listed as roto.
    const reader = first.getByTestId('document-reader')
    const marked = reader.locator('[data-testid="doc-block"].is-anchored')
    await expect(marked).toHaveCount(1, { timeout: 15000 })
    await expect(marked).toHaveAttribute('data-status', 'resolved')
    await expect(marked).toContainText('Primer párrafo de prueba.')
    await expect(reader.getByTestId('document-markdown').locator('h1')).toHaveText('Guía')
    const broken = reader.getByTestId('document-marking').locator('.kimun-doc-mark[data-status="missing"]')
    await expect(broken).toContainText('bloque_faltante')
    await marked.hover()
    const card = page.getByRole('dialog', { name: 'Proposiciones de este tramo' })
    await expect(card.getByTestId('anchor-propositions')).toContainText('intro_p1')
    await expect(card.getByTestId('ref-link').filter({ hasText: 'intro_p1' })).toHaveAttribute('data-ref', 'intro_p1')
    // Who said it (principle 6): the fixture declares the anchor without an author.
    await expect(card.getByTestId('anchor-provenance')).toHaveText('declarada (sin autor)')
    await page.mouse.move(5, 5)

    // «Nodos del marcado»: a second panel with the graph of the anchored nodes.
    await reader.getByRole('button', { name: 'Nodos del marcado' }).click()
    await expect(page).toHaveURL(/#\/document\/doc%3Adocs%2Fguia\.md\|graph\/doc%3Adocs%2Fguia\.md\?a=1$/)
    const second = page.getByTestId('panel-1')
    await expect(second).toHaveAttribute('data-view', 'graph')
    const canvas = second.getByTestId('kimun-graph-canvas')
    const paragraph = 'at:docs/guia.md#[["Guía"] {:type :paragraph, :n 1}]'
    await expect(canvas.locator(`[data-node='${paragraph}']`)).toBeVisible({ timeout: 15000 })
    await expect(canvas.locator('[data-node="intro_p1"]')).toBeVisible()
    await expect(canvas.locator('[data-node="bloque_faltante"]')).toBeVisible()
    // The anchors of the document are the focus; the other file is not there.
    await expect(canvas.locator(`[data-node='${paragraph}']`)).toHaveClass(/is-focus/)
    await expect(canvas.locator('[data-node="intro_p1"]')).not.toHaveClass(/is-focus/)
    await expect(canvas.locator('[data-node="fn_saludar"]')).toHaveCount(0)

    if (shotDir) {
      mkdirSync(shotDir, { recursive: true })
      await page.waitForTimeout(500)
      await page.screenshot({ path: `${shotDir}/document-with-graph.png` })
    }

    // A generated file says what generated it: the recipe and the origin of
    // each block, at the side.
    mkdirSync(join(fixture.root, 'out'), { recursive: true })
    writeFileSync(join(fixture.root, 'out', 'resumen.md'), '# Resumen compuesto\n\nPrimer párrafo de prueba.\n', 'utf8')
    await page.goto(`${base}#/document/${encodeURIComponent('doc:out/resumen.md')}`)
    const out = page.getByTestId('panel-0').getByTestId('document-reader')
    await expect(out.getByTestId('document-markdown')).toContainText('Resumen compuesto', { timeout: 15000 })
    await out.getByRole('button', { name: 'Qué lo generó' }).click()
    await expect(page).toHaveURL(/\|document\/generated%3Aout%2Fresumen\.md\?a=1$/)
    const generated = page.getByTestId('panel-1').getByTestId('document-generated')
    const extract = generated.locator('[data-block-id="extracto-guia"]')
    await expect(extract).toContainText('docs/guia.md', { timeout: 15000 })
    await expect(extract.getByTestId('ref-link')).toHaveAttribute('data-ref', paragraph)
    await expect(generated.locator('[data-block-id="cabecera"]')).toContainText('Sin origen')

    expect(errors).toEqual([])
  })

  test('says whether a document has no marking or does not exist, in the reader and in the graph', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    await page.setViewportSize({ width: 1600, height: 900 })
    const base = `/?bridge=${encodeURIComponent(bridgeUrl)}`
    writeFileSync(join(fixture.root, 'docs', 'vacio.md'), '# Vacío\n\nNada anclado aquí.\n', 'utf8')

    await page.goto(`${base}#/document/${encodeURIComponent('doc:docs/vacio.md')}`)
    const reader = page.getByTestId('panel-0').getByTestId('document-reader')
    await expect(reader.getByTestId('document-markdown')).toContainText('Nada anclado aquí.', { timeout: 15000 })
    await expect(reader.getByText('Este documento no tiene marcado')).toBeVisible()
    await reader.getByRole('button', { name: 'Nodos del marcado' }).click()
    const graph = page.getByTestId('panel-1')
    await expect(graph.getByText('Este documento no tiene marcado')).toBeVisible({ timeout: 15000 })
    await expect(graph.getByTestId('graph-looked')).toHaveText('Miré: vecindad de doc:docs/vacio.md, profundidad 1, ambas direcciones, 0 aristas, 0 firmes, 0 movidos, 0 sueltos')

    await page.goto(`${base}#/document/${encodeURIComponent('doc:docs/no-esta.md')}`)
    await expect(page.getByTestId('panel-0').getByText('El archivo no existe')).toBeVisible({ timeout: 15000 })
    await expect(page.getByTestId('panel-0').getByText('No se pudo leer el documento')).toHaveCount(0)
    await page.goto(`${base}#/graph/${encodeURIComponent('doc:docs/no-esta.md')}`)
    await expect(page.getByTestId('panel-0').getByText('El archivo no existe')).toBeVisible({ timeout: 15000 })

    expect(errors).toEqual([])
  })
})
