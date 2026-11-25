import { execFileSync, spawn } from 'node:child_process'
import { once } from 'node:events'
import { mkdtemp, mkdir, rm, writeFile } from 'node:fs/promises'
import { homedir, tmpdir } from 'node:os'
import { join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { expect, test } from '@playwright/test'

const script = fileURLToPath(new URL('../bridge/server.py', import.meta.url))
let root
let bridge
let bridgeUrl

async function startBridge() {
  // Port zero lets the OS bind a free port atomically. The lock covers the
  // lifetime of the bridge's persistent Babashka child.
  bridge = spawn('flock', [
    '--no-fork', '/tmp/kimun-bb.lock', join(homedir(), 'bin/memcap'), '3',
    'python3', script, '--root', root, '--port', '0',
  ], { stdio: ['ignore', 'pipe', 'pipe'] })
  return new Promise((resolve, reject) => {
    let output = ''
    const timer = setTimeout(() => fail(new Error('Bridge did not start: ' + output)), 55_000)
    function fail(error) {
      clearTimeout(timer)
      reject(error)
    }
    bridge.once('error', fail)
    bridge.once('exit', code => fail(new Error('Bridge exited (' + code + '): ' + output)))
    bridge.stderr.on('data', chunk => { output += chunk })
    bridge.stdout.on('data', chunk => {
      output += chunk
      const match = output.match(/bridge listening on (http:\/\/127\.0\.0\.1:\d+)/)
      if (match) {
        clearTimeout(timer)
        resolve(match[1])
      }
    })
  })
}

test.beforeAll(async ({}, testInfo) => {
  testInfo.setTimeout(60_000)
  root = await mkdtemp(join(tmpdir(), 'kimun-web-bridge-'))
  await mkdir(join(root, 'kimun'))
  await writeFile(join(root, 'guide.md'), '# Guía real\n\nAntes del rango.\n\n## Captura real\n\nTexto capturado.\n')
  await writeFile(join(root, 'example.clj'), '(ns example)\n(defn greet [] "hola")\n')
  await writeFile(join(root, 'shared.cljc'), '(ns shared)\n(def answer 42)\n')
  await writeFile(join(root, 'kimun', 'demo.clj'), [
    '(ns bridge.demo)',
    '(relation anchors "A is in B.")',
    '(anchors found (at "guide.md" ["Guía real" "Captura real"]))',
    '(anchors absent (at "guide.md" ["Guía real" "Sección ausente"]))',
    '(anchors code (at "example.clj"))',
    '',
  ].join('\n'))
  execFileSync('git', ['init', '-q'], { cwd: root })
  execFileSync('git', ['add', 'guide.md', 'example.clj', 'shared.cljc', 'kimun/demo.clj'], { cwd: root })
  execFileSync('git', [
    '-c', 'user.name=Bridge fixture', '-c', 'user.email=fixture@example.test',
    'commit', '-qm', 'Bridge fixture',
  ], { cwd: root })
  bridgeUrl = await startBridge()
})

test.afterAll(async () => {
  try {
    if (bridge?.pid && bridge.exitCode === null && bridge.signalCode === null) {
      const exited = once(bridge, 'exit')
      const killTimer = setTimeout(() => bridge.kill('SIGKILL'), 5_000)
      bridge.kill('SIGINT')
      try {
        await exited
      } finally {
        clearTimeout(killTimer)
      }
    }
  } finally {
    if (root) await rm(root, { recursive: true, force: true })
  }
})

test('opens real Markdown and Clojure, resolves ranges and reports a missing anchor', async ({ page }) => {
  const anchorsResponse = await page.request.get(bridgeUrl + '/api/anchors?path=guide.md')
  expect(anchorsResponse.ok()).toBe(true)
  const { data } = await anchorsResponse.json()
  const resolved = data.anchors.find(anchor => anchor.status === 'resolved')
  expect(resolved.lines).toEqual([4, 7])
  expect(data.anchors.some(anchor => anchor.status === 'unresolved')).toBe(true)
  await page.goto('/?bridge=' + encodeURIComponent(bridgeUrl))

  await page.getByRole('button', { name: 'guide.md', exact: true }).click()
  await expect(page.getByText('Guía real', { exact: true })).toBeVisible()
  await page.getByRole('button', { name: 'Anchorings', exact: true }).click()
  await expect(page.locator('[data-highlighted="true"]').first()).toBeVisible()
  await expect(page.locator('[data-highlighted="true"]').first()).toContainText('Captura real')
  await expect(page.locator('[data-highlighted="true"]')).toHaveCount(3)
  await page.getByRole('button', { name: /Sin coincidencia/ }).click()
  await expect(page.locator('.anchor-status[data-status="missing"]')).toHaveText('Sin coincidencia')
  await expect(page.getByText(/Sección ausente/).first()).toBeVisible()
  await expect(page.locator('[data-highlighted="true"]')).toHaveCount(0)

  await page.getByRole('button', { name: 'example.clj', exact: true }).click()
  await page.getByRole('button', { name: 'Documento', exact: true }).click()
  const code = page.locator('[data-code-path="example.clj"]')
  await expect(code.locator('[data-line="2"] .code-line-number')).toHaveText('2')
  await expect(code.locator('.code-token--string')).toHaveText('"hola"')
  await page.getByRole('button', { name: 'Anchorings', exact: true }).click()
  await expect(page.locator('[data-code-path="example.clj"] [data-highlighted="true"]')).toHaveCount(2)

  await page.getByRole('button', { name: 'shared.cljc', exact: true }).click()
  await page.getByRole('button', { name: 'Documento', exact: true }).click()
  await expect(page.locator('[data-code-path="shared.cljc"] .code-token--number')).toHaveText('42')

  const status = await page.evaluate(async url => {
    const response = await fetch(url + '/api/file?path=../escape')
    return response.status
  }, bridgeUrl)
  expect(status).toBe(403)
})
