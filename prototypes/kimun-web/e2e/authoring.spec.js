import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { expect, test } from '@playwright/test'
import { startBridge, stopBridge } from './support/bridgeProcess.js'
import { createTempKimunProject } from './support/tempProject.js'

test.describe('Authoring Workspace (Blocks, Markdown & Type Declarations)', () => {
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

  test('edits a Markdown block and declares a docstring type persisted to disk', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    page.on('console', msg => {
      if (msg.type() === 'error') errors.push(msg.text())
    })

    await page.goto(`/?bridge=${encodeURIComponent(bridgeUrl)}`)
    await expect(page.getByText('Escritura activa')).toBeVisible({ timeout: 15000 })

    // Open docs/guia.md in IDE then jump to Autoría & Bloques
    await page.getByPlaceholder('Filtrar ruta…').fill('guia.md')
    await page.getByText('guia.md', { exact: true }).click()
    await expect(page.getByTestId('ide-code-viewer')).toContainText('Primer párrafo de prueba.')
    await page.getByRole('button', { name: 'Abrir en Autoría' }).click()

    // Select paragraph #1 in Bloques list: RichText mounts cleanly, then edit via Markdown mode
    await page.getByRole('button', { name: /paragraph #1.*L3/ }).click()
    await expect(page.locator('[contenteditable="true"]')).toContainText('Primer párrafo de prueba.')
    await page.getByText('Markdown', { exact: true }).click()
    const editor = page.getByTestId('block-editor-textarea')
    await expect(editor).toHaveValue('Primer párrafo de prueba.')
    await editor.fill('Primer párrafo editado desde Astryx.')
    await page.getByRole('button', { name: 'Guardar cambios' }).click()

    await expect(page.getByText(/Guardado docs\/guia\.md/).first()).toBeVisible({ timeout: 10000 })
    const savedMd = readFileSync(join(fixture.root, 'docs', 'guia.md'), 'utf8')
    expect(savedMd).toContain('Primer párrafo editado desde Astryx.')

    // Open src/app.clj via IDE -> Abrir en Autoría and declare type on defn saludar docstring
    await page.getByRole('button', { name: 'IDE & S-Expr' }).click()
    await page.getByPlaceholder('Filtrar ruta…').fill('app.clj')
    await page.getByText('app.clj', { exact: true }).click()
    await expect(page.getByTestId('ide-code-viewer')).toContainText('(defn saludar', { timeout: 15000 })
    await page.getByRole('button', { name: 'Abrir en Autoría' }).click()

    await page.getByRole('button', { name: /^saludar/ }).click()
    await page.getByRole('button', { name: 'Propiedades & Tipos' }).click()
    await page.getByLabel('Tipar su docstring (:docstring / :ns-docstring)').click()
    await page.getByLabel('Nombre del tipo (def-type)').fill('DocSaludo')
    await page.getByLabel('Archivo destino (kimun/*.clj)').fill('kimun/rules.clj')
    await page.getByRole('button', { name: 'Declarar tipo' }).click()

    await expect(page.getByText(/Declaración agregada en kimun\/rules\.clj/).first()).toBeVisible({ timeout: 10000 })
    const rulesText = readFileSync(join(fixture.root, 'kimun', 'rules.clj'), 'utf8')
    expect(rulesText).toContain('(type-of (at "src/app.clj" {:docstring "saludar"}) DocSaludo)')

    expect(errors).toEqual([])
  })
})
