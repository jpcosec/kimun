import { execFile, execFileSync } from 'node:child_process'
import { mkdtemp, mkdir, readFile, rm, writeFile } from 'node:fs/promises'
import { homedir, tmpdir } from 'node:os'
import { join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { promisify } from 'node:util'
import { expect, test } from '@playwright/test'
import { startBridge, stopBridge } from './support/bridgeProcess.js'

const repo = fileURLToPath(new URL('../../../', import.meta.url))
const cli = join(repo, 'bin/kimun')
const output = 'out/compuesta.md'
const run = promisify(execFile)
let root
let bridge
let bridgeUrl

test.beforeAll(async ({}, testInfo) => {
  testInfo.setTimeout(60_000)
  root = await mkdtemp(join(tmpdir(), 'kimun-web-compositions-'))
  await mkdir(join(root, 'kimun'))
  await writeFile(join(root, 'source.md'), '# Fuente\n\nPrimer párrafo.\n\n## Detalle\n\nSegundo párrafo.\n')
  await writeFile(join(root, 'kimun', 'recipe.clj'), [
    '(ns bridge.recipe)',
    '(relation anchors "A is in B.")',
    '(anchors first (at "source.md" ["Fuente"] {:type :paragraph :n 1}))',
    '(anchors second (at "source.md" ["Fuente" "Detalle"] {:type :paragraph :n 1}))',
    '(generated "out/compuesta.md"',
    '  (fn [ask]',
    '    (let [a (at "source.md" ["Fuente"] {:type :paragraph :n 1})',
    '          b (at "source.md" ["Fuente" "Detalle"] {:type :paragraph :n 1})]',
    '      [{:id "primero" :text ((:text ask) a) :anchor a}',
    '       {:id "segundo" :text ((:text ask) b) :anchor b}',
    '       {:id "repetido" :text (str "Copia: " ((:text ask) b)) :anchor b}',
    '       {:id "sintetico" :text "Síntesis sin cita."}])))',
    '(generated "out/simple.md" (fn [_] "Texto sin bloques."))',
    '',
  ].join('\n'))
  execFileSync('git', ['init', '-q'], { cwd: root })
  execFileSync('git', ['add', 'source.md', 'kimun/recipe.clj'], { cwd: root })
  execFileSync('git', [
    '-c', 'user.name=Bridge fixture', '-c', 'user.email=fixture@example.test',
    'commit', '-qm', 'Bridge fixture',
  ], { cwd: root })
  bridge = startBridge(root)
  bridgeUrl = await bridge.ready
})

test.afterAll(async () => {
  try {
    await stopBridge(bridge?.process)
  } finally {
    if (root) await rm(root, { recursive: true, force: true })
  }
})

test('keeps block identity and jumps to exact origins from a real preview', async ({ page }) => {
  test.setTimeout(65_000)
  const response = await page.request.get(bridgeUrl + '/api/preview')
  expect(response.ok()).toBe(true)
  const { data } = await response.json()
  const preview = data.files.find(file => file.path === output)
  expect(preview.blocks.map(block => block.id)).toEqual(['primero', 'segundo', 'repetido', 'sintetico'])
  expect(preview.blocks.map(block => block.origin?.lines)).toEqual([[2, 3], [6, 7], [6, 7], undefined])
  await expect(readFile(join(root, output))).rejects.toMatchObject({ code: 'ENOENT' })

  await page.goto('/?bridge=' + encodeURIComponent(bridgeUrl))
  const compositions = page.getByRole('button', { name: 'Composiciones', exact: true })
  await compositions.click()
  await page.getByRole('button', { name: 'out/simple.md', exact: true }).click()
  await expect(page.getByLabel('Texto generado')).toHaveText('Texto sin bloques.')
  await expect(page.locator('[data-block-id]')).toHaveCount(0)

  await page.getByRole('button', { name: output, exact: true }).click()
  expect(await page.getByLabel('Texto generado').textContent()).toBe(preview.text)
  const synthetic = page.locator('[data-block-id="sintetico"]')
  await synthetic.getByRole('button', { name: 'sintetico' }).click()
  await expect(synthetic.getByRole('button', { name: 'sintetico' })).toHaveAttribute('aria-pressed', 'true')
  await expect(synthetic.getByText('Sin origen')).toBeVisible()
  await expect(synthetic.getByRole('button', { name: 'Ver anclaje' })).toHaveCount(0)

  for (const [id, line] of [['primero', '3'], ['segundo', '7'], ['repetido', '7']]) {
    const card = page.locator(`[data-block-id="${id}"]`)
    await card.getByRole('button', { name: id, exact: true }).click()
    await expect(card.getByRole('button', { name: id, exact: true })).toHaveAttribute('aria-pressed', 'true')
    await card.getByRole('button', { name: 'Ver anclaje' }).click()
    await expect(page.getByRole('heading', { name: 'Anchorings' })).toBeVisible()
    await expect(page.getByText('source.md', { exact: true }).last()).toBeVisible()
    const highlighted = page.locator('[data-highlighted="true"]')
    await expect(highlighted).toHaveCount(1)
    await expect(highlighted).toHaveAttribute('data-line', line)
    await expect(page.locator('.workbench-rows button[aria-pressed="true"]')).toContainText('anchors')
    await compositions.click()
    await page.getByRole('button', { name: output, exact: true }).click()
  }

  await stopBridge(bridge.process)
  const commonDir = execFileSync('git', ['rev-parse', '--git-common-dir'], { cwd: repo, encoding: 'utf8' }).trim()
  const pod = resolve(repo, commonDir, '..', 'pods/treesitter/target/release/pod-kimun-treesitter')
  await run('flock', ['/tmp/kimun-bb.lock', join(homedir(), 'bin/memcap'), '3', cli, 'declare', 'generate'], {
    cwd: root,
    env: { ...process.env, KIMUN_POD: process.env.KIMUN_POD || pod },
    timeout: 45_000,
  })
  expect(await readFile(join(root, output))).toEqual(Buffer.from(preview.text, 'utf8'))
})
