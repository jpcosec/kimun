import { expect, test } from '@playwright/test'

test('opens a document, follows a link, opens a composition and returns to the source anchor', async ({ page }) => {
  await page.goto('/')

  await expect(page.locator('.shell')).toHaveAttribute('data-workspace-view', 'graph')
  await expect(page.locator('#document-path')).toHaveText('mapa.md')

  await page.locator('#document-list .nav-document').filter({ hasText: 'Versiones' }).click()
  await expect(page.locator('#document-path')).toHaveText('decisiones/versiones.md')
  await expect(page.locator('#document-editor')).toContainText('Restauración')

  await page.locator('#document-editor a').filter({ hasText: 'Flujo de trabajo' }).click({ modifiers: ['Control'] })
  await expect(page.locator('#document-path')).toHaveText('decisiones/flujo.md')

  await page.locator('[data-workspace-tab="compositions"]').click()
  await expect(page.locator('.shell')).toHaveAttribute('data-workspace-view', 'compositions')
  await expect(page.locator('#composition-workbench')).toBeVisible()

  const recipe = page.locator('#composition-workbench [data-recipe="guia-de-trabajo"]')
  await expect(recipe).toBeVisible()
  await recipe.click()

  const section = page.locator('#composition-workbench .output-section').filter({ hasText: 'Cómo restaurar una versión' })
  await expect(section).toBeVisible()
  await section.getByRole('button', { name: 'Ver anclaje de Cómo restaurar una versión' }).click()

  await expect(page.locator('.shell')).toHaveAttribute('data-workspace-view', 'anchors')
  await expect(page.locator('#anchor-workbench')).toBeVisible()
  await expect(page.locator('#anchor-workbench [data-source-path]')).toHaveText('decisiones/versiones.md')
  await expect(page.locator('#anchor-workbench .workbench-row[aria-pressed="true"]')).toContainText('Restauración')
  await expect(page.locator('#anchor-workbench .source-line.is-selected')).toContainText('Cargar una versión anterior')
})

test('keeps drafts and versions under the legacy kimun:demo:2 keys across a reload', async ({ page }) => {
  await page.goto('/#versiones')
  await expect(page.locator('#document-path')).toHaveText('decisiones/versiones.md')

  await page.locator('#tab-markdown').click()
  const source = page.locator('#markdown-editor')
  const original = await source.inputValue()
  const edited = original + '\n\nNota de la prueba Playwright.\n'
  await source.fill(edited)

  await expect.poll(() => page.evaluate(() => localStorage.getItem('kimun:demo:2:versiones:draft')))
    .toContain('Nota de la prueba Playwright.')

  await page.reload()
  await expect(page.locator('#document-path')).toHaveText('decisiones/versiones.md')
  await page.locator('#tab-markdown').click()
  await expect(page.locator('#markdown-editor')).toHaveValue(edited)

  await page.locator('#save-version').click()
  await expect.poll(() => page.evaluate(() =>
    JSON.parse(localStorage.getItem('kimun:demo:2:versiones:versions'))?.[0]?.markdown))
    .toContain('Nota de la prueba Playwright.')

  await page.reload()
  await page.locator('#tab-history').click()
  await expect(page.locator('#panel-history .version-row').first()).toContainText('Actual')
  await expect(page.locator('#panel-history .version-preview pre')).toContainText('Nota de la prueba Playwright.')
})
