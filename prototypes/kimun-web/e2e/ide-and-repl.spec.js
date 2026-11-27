import { expect, test } from '@playwright/test'
import { startBridge, stopBridge } from './support/bridgeProcess.js'
import { createTempKimunProject } from './support/tempProject.js'

test.describe('IDE, Anchorings & stateful S-expr REPL', () => {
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

  test('renders files, highlights resolved anchorings, runs stateful REPL, and blocks traversal', async ({ page }) => {
    const errors = []
    page.on('pageerror', err => errors.push(err.message))
    page.on('console', msg => {
      if (msg.type() === 'error') errors.push(msg.text())
    })

    await page.goto(`/?bridge=${encodeURIComponent(bridgeUrl)}`)

    // TopNav badges + Astryx theme/color mode switches
    await expect(page.getByText('Escritura activa')).toBeVisible({ timeout: 15000 })
    await expect(page.getByText(/\d+ props · \d+ tipos · \d+ plugins/)).toBeVisible()

    const themeBtn = page.getByRole('button', { name: 'Tema: Neutral' })
    await themeBtn.click()
    await expect(page.getByRole('button', { name: 'Tema: Stone' })).toBeVisible()

    await page.getByRole('button', { name: 'Modo oscuro' }).click()
    await expect(page.getByRole('button', { name: 'Modo claro' })).toBeVisible()

    // Select src/app.clj and docs/guia.md in explorer
    const filter = page.getByPlaceholder('Filtrar ruta…')
    await filter.fill('app.clj')
    await page.getByText('app.clj', { exact: true }).click()
    await expect(page.getByTestId('ide-code-viewer')).toContainText('(defn saludar')
    await expect(page.getByTestId('ide-code-viewer').locator('[data-line="1"]')).toBeVisible()
    await expect(page.getByText('AST Compactado')).toBeVisible({ timeout: 15000 })

    await filter.fill('guia.md')
    await page.getByText('guia.md', { exact: true }).click()
    await expect(page.getByTestId('ide-code-viewer')).toContainText('Primer párrafo de prueba.')

    // Anchorings tab: click resolved intro_p1 -> Línea 3 + unresolved missing state
    await page.getByRole('button', { name: /^Anchorings/ }).click()
    await expect(page.getByText('Resuelto').first()).toBeVisible()
    await expect(page.getByText('Sin coincidencia')).toBeVisible()
    await page.getByRole('button', { name: /intro_p1/ }).click()
    await expect(page.getByText('Línea 3')).toBeVisible()

    // Stateful REPL: (def base 40) then (+ base 2) -> 42
    const replConsole = page.getByTestId('repl-console')
    const replInput = page.getByTestId('repl-input')
    await replInput.fill('(def base 40)')
    await replConsole.getByRole('button', { name: 'Evaluar' }).click()
    await expect(replConsole).toContainText('40')

    await replInput.fill('(+ base 2)')
    await replConsole.getByRole('button', { name: 'Evaluar' }).click()
    await expect(replConsole).toContainText('42')

    expect(errors).toEqual([])

    // Bridge confinement rejects path traversal with 403
    const escapeRes = await page.request.get(`${bridgeUrl}/api/file?path=../secret`)
    expect(escapeRes.status()).toBe(403)
  })
})
