import { expect, test } from '@playwright/test'

function viewportTransform(page) {
  return page.locator('.react-flow__viewport').evaluate(element => element.style.transform)
}

test('renders every document and edge and opens a document from a graph node', async ({ page }) => {
  await page.goto('/')

  await expect(page.locator('.react-flow__node')).toHaveCount(9)
  await expect(page.locator('.react-flow__edge')).toHaveCount(12)
  await expect(page.locator('#graph-count')).toHaveText('9 nodos · 12 enlaces')

  await expect(page.locator('.react-flow__node[data-id="codigo"]')).toBeVisible()

  const versions = page.locator('.react-flow__node[data-id="versiones"] .graph-node')
  await expect(versions).toBeVisible()
  await versions.click()

  await expect(page.locator('#document-path')).toHaveText('decisiones/versiones.md')
  await expect(versions).toHaveAttribute('aria-current', 'true')
  await expect(page.locator('#connections-list .connection-chip')).toHaveCount(3)
  await expect(page.locator('#connections-list')).toContainText('Documentos')
  await expect(page.locator('#connections-list')).toContainText('Flujo de trabajo')
})

test('zooms, pans and fits the graph with the canvas controls', async ({ page }) => {
  await page.goto('/')

  const initial = await viewportTransform(page)
  await page.locator('#zoom-in').click()
  await expect.poll(() => viewportTransform(page)).not.toBe(initial)
  await page.waitForTimeout(300)

  const beforePan = await viewportTransform(page)
  const pane = page.locator('.react-flow__pane')
  const box = await pane.boundingBox()
  await page.mouse.move(box.x + box.width * 0.22, box.y + box.height * 0.86)
  await page.mouse.down()
  await page.mouse.move(box.x + box.width * 0.44, box.y + box.height * 0.70, { steps: 8 })
  await page.mouse.up()
  await expect.poll(() => viewportTransform(page)).not.toBe(beforePan)

  const beforeFit = await viewportTransform(page)
  await page.locator('#fit-graph').click()
  await expect.poll(() => viewportTransform(page)).not.toBe(beforeFit)
})

test('opens a related document and filters the graph to its neighborhood', async ({ page }) => {
  await page.goto('/#mapa')

  await expect(page.locator('.react-flow__node')).toHaveCount(9)
  const related = page.locator('#connections-list .connection-chip[title="Enlace saliente a Grafo de conocimiento"]')
  await expect(related).toBeVisible()
  await related.click()
  await expect(page.locator('#document-path')).toHaveText('conceptos/grafo.md')

  await page.locator('#neighborhood').click()
  await expect(page.locator('#neighborhood')).toHaveAttribute('aria-pressed', 'true')
  await expect(page.locator('.react-flow__node')).toHaveCount(3)
  await expect(page.locator('.react-flow__edge')).toHaveCount(3)
  await expect(page.locator('#graph-count')).toHaveText('3 nodos · 3 enlaces')

  await page.locator('#neighborhood').click()
  await expect(page.locator('.react-flow__node')).toHaveCount(9)
})

test('keeps the graph usable on a narrow viewport', async ({ page }) => {
  await page.setViewportSize({ width: 640, height: 720 })
  await page.goto('/')

  await expect(page.locator('.shell')).toHaveAttribute('data-mobile-view', 'graph')
  await expect(page.locator('.graph-pane')).toBeVisible()
  await expect(page.locator('.react-flow__node')).toHaveCount(9)
  await expect(page.locator('.react-flow__edge')).toHaveCount(12)

  await page.locator('.react-flow__node[data-id="versiones"] .graph-node').click()
  await expect(page.locator('.shell')).toHaveAttribute('data-mobile-view', 'document')
  await expect(page.locator('.document-pane')).toBeVisible()
  await expect(page.locator('#document-path')).toHaveText('decisiones/versiones.md')

  await page.locator('#mobile-graph').click()
  await expect(page.locator('.shell')).toHaveAttribute('data-mobile-view', 'graph')
  await expect(page.locator('.graph-pane')).toBeVisible()
})
