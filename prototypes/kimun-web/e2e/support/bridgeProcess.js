import { spawn } from 'node:child_process'
import { once } from 'node:events'
import { homedir } from 'node:os'
import { join } from 'node:path'
import { fileURLToPath } from 'node:url'

const script = fileURLToPath(new URL('../../bridge/server.py', import.meta.url))
export function startBridge(root, options = {}) {
  // Port zero lets the OS bind a free port atomically. The lock covers the
  // lifetime of the bridge's persistent Babashka child.
  const args = [
    '--no-fork', '/tmp/kimun-bb.lock', join(homedir(), 'bin/memcap'), '3',
    'python3', script, '--root', root, '--port', '0',
    ...(options.readOnly ? ['--read-only'] : []),
  ]
  // `options.author` is the KIMUN_AUTHOR the bridge signs its writes with.
  const env = options.author ? { ...globalThis.process.env, KIMUN_AUTHOR: options.author } : globalThis.process.env
  const process = spawn('flock', args, { stdio: ['ignore', 'pipe', 'pipe'], env })
  const ready = new Promise((resolve, reject) => {
    let output = ''
    const timer = setTimeout(() => fail(new Error('Bridge did not start: ' + output)), 55_000)
    function fail(error) {
      clearTimeout(timer)
      reject(error)
    }
    process.once('error', fail)
    process.once('exit', code => fail(new Error('Bridge exited (' + code + '): ' + output)))
    process.stderr.on('data', chunk => { output += chunk })
    process.stdout.on('data', chunk => {
      output += chunk
      const match = output.match(/bridge (?:\([^)]+\) )?listening on (http:\/\/127\.0\.0\.1:\d+)/)
      if (match) {
        clearTimeout(timer)
        resolve(match[1])
      }
    })
  })
  return { process, ready }
}

export async function stopBridge(process) {
  if (!process?.pid || process.exitCode !== null || process.signalCode !== null) return
  const exited = once(process, 'exit')
  const killTimer = setTimeout(() => process.kill('SIGKILL'), 5_000)
  process.kill('SIGINT')
  try {
    await exited
  } finally {
    clearTimeout(killTimer)
  }
}
