import { readFileSync, writeFileSync } from 'node:fs'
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
    // The side nav became the views menu (task-web-navegacion-por-referencias).
    await page.getByRole('button', { name: 'Vistas' }).click()
    await page.getByRole('menuitem', { name: 'IDE & S-Expr' }).click()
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

  test('saves twice in a row, keeps a change made elsewhere on disk and shows a clash on the same paragraph', async ({ page }) => {
    const guia = join(fixture.root, 'docs', 'guia.md')
    await page.goto(`/?bridge=${encodeURIComponent(bridgeUrl)}`)
    await expect(page.getByText('Escritura activa')).toBeVisible({ timeout: 15000 })
    await page.getByPlaceholder('Filtrar ruta…').fill('guia.md')
    await page.getByText('guia.md', { exact: true }).click()
    await expect(page.getByTestId('ide-code-viewer')).toContainText('Primer párrafo de prueba.')
    await page.getByRole('button', { name: 'Abrir en Autoría' }).click()

    await page.getByRole('button', { name: /paragraph #1.*L3/ }).click()
    await page.getByText('Markdown', { exact: true }).click()
    const editor = page.getByTestId('block-editor-textarea')
    await expect(editor).toHaveValue('Primer párrafo de prueba.')

    // Two saves in a row: the second uses the hash returned by the first.
    await editor.fill('Primera edición.')
    await page.getByRole('button', { name: 'Guardar cambios' }).click()
    await expect.poll(() => readFileSync(guia, 'utf8'), { timeout: 10000 }).toContain('Primera edición.')
    await expect(page.getByText('Sin guardar')).toHaveCount(0, { timeout: 10000 })
    await editor.fill('Segunda edición.')
    await page.getByRole('button', { name: 'Guardar cambios' }).click()
    await expect.poll(() => readFileSync(guia, 'utf8'), { timeout: 10000 }).toContain('Segunda edición.')
    await expect(page.getByText('Sin guardar')).toHaveCount(0, { timeout: 10000 })
    await expect(page.getByTestId('save-conflict')).toHaveCount(0)
    await expect(page.getByTestId('save-merged')).toHaveCount(0)

    // (a) Another writer changes a different paragraph between loading and
    // saving: the save keeps both changes and says so.
    writeFileSync(guia, '# Guía\n\nSegunda edición.\n\n## Detalles\n\nCuerpo cambiado fuera.\n', 'utf8')
    await editor.fill('Tercera edición.')
    await page.getByRole('button', { name: 'Guardar cambios' }).click()
    await expect(page.getByTestId('save-merged')).toContainText('Se conservaron cambios hechos fuera de este editor', { timeout: 10000 })
    expect(readFileSync(guia, 'utf8')).toBe('# Guía\n\nTercera edición.\n\n## Detalles\n\nCuerpo cambiado fuera.\n')
    await expect(page.getByTestId('save-conflict')).toHaveCount(0)
    await expect(page.getByText('Sin guardar')).toHaveCount(0, { timeout: 10000 })

    // (b) The other writer changes the same paragraph: nothing is written and
    // the clash shows both versions; Recargar brings the disk version.
    const external = '# Guía\n\nCambiado por otra sesión.\n\n## Detalles\n\nCuerpo cambiado fuera.\n'
    writeFileSync(guia, external, 'utf8')
    await editor.fill('Mi borrador sin guardar.')
    await page.getByRole('button', { name: 'Guardar cambios' }).click()

    const notice = page.getByTestId('save-conflict')
    await expect(notice).toContainText('tocan las mismas líneas', { timeout: 10000 })
    const item = notice.getByTestId('save-conflict-item')
    await expect(item).toHaveCount(1)
    await expect(item).toContainText('Línea 3 de la versión que abriste')
    await expect(item).toContainText('Tu versión')
    await expect(item).toContainText('Mi borrador sin guardar.')
    await expect(item).toContainText('En el disco')
    await expect(item).toContainText('Cambiado por otra sesión.')
    await expect(page.getByTestId('save-merged')).toHaveCount(0)
    await expect(editor).toHaveValue('Mi borrador sin guardar.')
    expect(readFileSync(guia, 'utf8')).toBe(external)

    page.once('dialog', dialog => dialog.accept())
    await notice.getByRole('button', { name: 'Recargar' }).click()
    await expect(editor).toHaveValue('Cambiado por otra sesión.', { timeout: 10000 })
    // The clash's Recargar goes with it (the toolbar keeps its own).
    await expect(page.getByTestId('save-conflict')).toHaveCount(0)
    await expect(page.getByRole('button', { name: 'Recargar' })).toHaveCount(1)
  })
})
