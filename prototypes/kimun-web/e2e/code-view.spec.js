import { expect, test } from '@playwright/test'

test('shows the Clojure document with syntax, highlights its anchor range and jumps back from a composition', async ({ page }) => {
  await page.goto('/')

  await page.locator('#document-list .nav-document').filter({ hasText: 'Código de Kimun' }).click()
  await expect(page.locator('#document-path')).toHaveText('src/kimun/demo.clj')

  const viewer = page.locator('[data-code-viewer]')
  await expect(viewer).toBeVisible()
  await expect(viewer).toHaveAttribute('data-code-path', 'src/kimun/demo.clj')
  await expect(viewer.locator('.code-line')).toHaveCount(26)
  await expect(viewer.locator('.code-line[data-line="11"] .code-token--symbol').first()).toHaveText('defn')
  await expect(viewer.locator('.code-line[data-line="6"] .code-token--keyword').first()).toHaveText(':guia')
  await expect(viewer.locator('.code-line[data-line="11"] .code-line-number')).toHaveText('11')

  await page.locator('[data-workspace-tab="anchors"]').click()
  const source = page.locator('#anchor-workbench')
  await expect(source.locator('[data-source-path]')).toHaveText('src/kimun/demo.clj')
  await expect(source.locator('.workbench-row[aria-pressed="true"]')).toContainText('Ruta segura')
  await expect(source.locator('.source-line.is-selected')).toHaveCount(6)
  await expect(source.locator('.source-line.is-selected').first()).toContainText('defn ruta-segura?')
  await expect(source.locator('[data-capture] .workbench-code').first()).toContainText(':lines [11 16]')

  await page.locator('[data-workspace-tab="compositions"]').click()
  const recipe = page.locator('#composition-workbench [data-recipe="referencia-de-codigo"]')
  await expect(recipe).toBeVisible()
  await recipe.click()

  const section = page.locator('#composition-workbench .output-section').filter({ hasText: 'Ruta segura en Clojure' })
  await expect(section).toBeVisible()
  await section.getByRole('button', { name: 'Ver anclaje de Ruta segura en Clojure' }).click()

  await expect(page.locator('.shell')).toHaveAttribute('data-workspace-view', 'anchors')
  await expect(page.locator('#anchor-workbench [data-source-path]')).toHaveText('src/kimun/demo.clj')
  await expect(page.locator('#anchor-workbench .source-line.is-selected')).toHaveCount(6)
  await expect(page.locator('#anchor-workbench .source-line.is-selected').first()).toContainText('defn ruta-segura?')
})
