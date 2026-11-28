import { describe, expect, it } from 'vitest'
import { createKimunClient } from '../kimunClient.js'

function fakeFetch(status, payload, calls) {
  return async (url, init) => {
    calls.push({ url, init })
    return { ok: status < 400, status, json: async () => payload }
  }
}

describe('kimunClient authoring writes', () => {
  it('sends the read hash as expected_hash when saving', async () => {
    const calls = []
    const saved = { path: 'docs/a.md', written: true, document: { path: 'docs/a.md', 'content-hash': 'h2' } }
    const client = createKimunClient('', fakeFetch(200, { ok: true, data: { value: saved } }, calls))
    const res = await client.saveAuthorDocument('docs/a.md', { content: 'x', expectedHash: 'h1' })
    expect(JSON.parse(calls[0].init.body)).toEqual({ path: 'docs/a.md', content: 'x', expected_hash: 'h1' })
    expect(res['content-hash']).toBe('h2')
  })

  it('sends the read text as base and reports a merged save', async () => {
    const calls = []
    const saved = { path: 'docs/a.md', merged: true, written: true, document: { path: 'docs/a.md', 'content-hash': 'h3' } }
    const client = createKimunClient('', fakeFetch(200, { ok: true, data: { value: saved } }, calls))
    const res = await client.saveAuthorDocument('docs/a.md', { content: 'x', expectedHash: 'h1', base: '' })
    expect(JSON.parse(calls[0].init.body)).toEqual({ path: 'docs/a.md', content: 'x', expected_hash: 'h1', base: '' })
    expect(res.merged).toBe(true)
    expect(res['content-hash']).toBe('h3')
  })

  it('exposes a 409 conflict with its type and data', async () => {
    const calls = []
    const payload = {
      ok: false,
      error: { type: 'authoring/conflict', message: 'changed', data: { path: 'docs/a.md', expected: 'h1', actual: 'h9' } },
    }
    const client = createKimunClient('', fakeFetch(409, payload, calls))
    const err = await client.saveAuthorDocument('docs/a.md', { blocks: [], expectedHash: 'h1' }).catch(e => e)
    expect(err.status).toBe(409)
    expect(err.code).toBe('authoring/conflict')
    expect(err.data).toEqual({ path: 'docs/a.md', expected: 'h1', actual: 'h9' })
  })
})

describe('kimunClient resolveRef', () => {
  it('asks /api/resolve with the encoded ref and returns the resolved value', async () => {
    const calls = []
    const value = { ref: 'at:src/a.clj#[{:defn "f"}]', kind: 'anchor', status: 'resolved' }
    const client = createKimunClient('http://127.0.0.1:1', fakeFetch(200, { ok: true, data: { value } }, calls))
    const res = await client.resolveRef('at:src/a.clj#[{:defn "f"}]')
    expect(calls[0].url).toBe('http://127.0.0.1:1/api/resolve?ref=at%3Asrc%2Fa.clj%23%5B%7B%3Adefn+%22f%22%7D%5D')
    expect(calls[0].init.method).toBe('GET')
    expect(res).toEqual(value)
  })

  it('surfaces ref/unknown as a 404 error', async () => {
    const payload = { ok: false, error: { type: 'ref/unknown', message: 'names nothing', data: { ref: 'X' } } }
    const client = createKimunClient('', fakeFetch(404, payload, []))
    const err = await client.resolveRef('X').catch(e => e)
    expect(err.status).toBe(404)
    expect(err.code).toBe('ref/unknown')
  })
})

describe('kimunClient views', () => {
  it('posts a spec or a declared view name to /api/view and lists views', async () => {
    const calls = []
    const value = { nodes: [{ id: 'A', parent: null }], edges: [], groups: [], truncated: false }
    const client = createKimunClient('', fakeFetch(200, { ok: true, data: { value } }, calls))
    expect(await client.viewData({ focus: 'A', depth: 2, direction: 'out' })).toEqual(value)
    await client.viewData('deps')
    await client.listViews()
    expect(calls.map(c => [c.init.method, c.url])).toEqual([['POST', '/api/view'], ['POST', '/api/view'], ['GET', '/api/views']])
    expect(JSON.parse(calls[0].init.body)).toEqual({ spec: { focus: 'A', depth: 2, direction: 'out' } })
    expect(JSON.parse(calls[1].init.body)).toEqual({ view: 'deps' })
  })

  it('surfaces view/invalid as a 400 error', async () => {
    const payload = { ok: false, error: { type: 'view/invalid', message: 'invalid view spec', data: {} } }
    const err = await createKimunClient('', fakeFetch(400, payload, [])).viewData({}).catch(e => e)
    expect(err.status).toBe(400)
    expect(err.code).toBe('view/invalid')
  })

  it('lists notations and draws a view with one', async () => {
    const calls = []
    const value = { notation: 'mindmap', nodes: [{ id: 'A', glyph: 'mindmap.root' }], links: [], skipped: [] }
    const client = createKimunClient('', fakeFetch(200, { ok: true, data: { value } }, calls))
    expect(await client.renderView({ focus: 'A' }, 'mindmap')).toEqual(value)
    await client.renderView('deps', 'statechart')
    await client.renderView('deps')
    await client.notations()
    expect(calls.map(c => [c.init.method, c.url])).toEqual(
      [['POST', '/api/view'], ['POST', '/api/view'], ['POST', '/api/view'], ['GET', '/api/notations']])
    expect(JSON.parse(calls[0].init.body)).toEqual({ spec: { focus: 'A' }, notation: 'mindmap' })
    expect(JSON.parse(calls[1].init.body)).toEqual({ view: 'deps', notation: 'statechart' })
    expect(JSON.parse(calls[2].init.body)).toEqual({ view: 'deps' })
  })

  it('surfaces notation/no-glyph as a 422 error', async () => {
    const payload = { ok: false, error: { type: 'notation/no-glyph', message: 'no glyph', data: {} } }
    const err = await createKimunClient('', fakeFetch(422, payload, [])).renderView({ focus: 'A' }, 'x').catch(e => e)
    expect(err.status).toBe(422)
    expect(err.code).toBe('notation/no-glyph')
  })
  it('exports a view as the spec YAML text, and surfaces export/unsupported', async () => {
    const calls = []
    const fetchText = async (url, init) => {
      calls.push({ url, init })
      return { ok: true, status: 200, headers: new Headers({ 'X-Kimun-Lost': '0,2' }), text: async () => '"id": "door"\n' }
    }
    expect(await createKimunClient('', fetchText).exportSpec('door', 'statechart'))
      .toEqual({ yaml: '"id": "door"\n', lost: { nodes: 0, edges: 2 } })
    await createKimunClient('', fetchText).exportSpec({ focus: 'A' }, 'component')
    expect(calls.map(c => [c.init.method, c.url])).toEqual([['POST', '/api/view/export'], ['POST', '/api/view/export']])
    expect(JSON.parse(calls[0].init.body)).toEqual({ view: 'door', notation: 'statechart' })
    expect(JSON.parse(calls[1].init.body)).toEqual({ spec: { focus: 'A' }, notation: 'component' })
    const payload = { ok: false, error: { type: 'export/unsupported', message: 'no spec type', data: { notation: 'mindmap' } } }
    const err = await createKimunClient('', fakeFetch(422, payload, [])).exportSpec('door', 'mindmap').catch(e => e)
    expect(err.status).toBe(422)
    expect(err.code).toBe('export/unsupported')
  })
})

describe('kimunClient resolved-reference cache', () => {
  function countingFetch(calls) {
    return async (url, init) => {
      calls.push({ url, init })
      if (url.includes('/api/resolve')) {
        return { ok: true, status: 200, json: async () => ({ ok: true, data: { value: { ref: 'T', n: calls.length } } }) }
      }
      return { ok: true, status: 200, json: async () => ({ ok: true, data: { value: {} } }) }
    }
  }

  it('resolves a reference once until a save, which also notifies listeners', async () => {
    const calls = []
    const client = createKimunClient('', countingFetch(calls))
    const saved = []
    client.onSaved(() => saved.push('saved'))
    await client.resolveRefCached('T')
    await client.resolveRefCached('T')
    expect(calls.filter(c => c.url.includes('/api/resolve'))).toHaveLength(1)
    await client.saveAuthorDocument('docs/a.md', { content: 'x' })
    expect(saved).toEqual(['saved'])
    await client.resolveRefCached('T')
    expect(calls.filter(c => c.url.includes('/api/resolve'))).toHaveLength(2)
  })

  it('does not keep a failed resolution and clears on a declaration or a write eval', async () => {
    const calls = []
    let fail = true
    const client = createKimunClient('', async (url, init) => {
      calls.push(url)
      if (url.includes('/api/resolve') && fail) {
        return { ok: false, status: 404, json: async () => ({ ok: false, error: { type: 'ref/unknown', message: 'no' } }) }
      }
      return { ok: true, status: 200, json: async () => ({ ok: true, data: { value: { ref: 'T' } } }) }
    })
    await expect(client.resolveRefCached('T')).rejects.toThrow('no')
    fail = false
    await client.resolveRefCached('T')
    await client.addDeclaration({ to: 'kimun/a.clj', form: '(x)' })
    await client.resolveRefCached('T')
    await client.evalSexpr('(summary)')
    await client.resolveRefCached('T')
    await client.evalSexpr('(reload!)', { write: true })
    await client.resolveRefCached('T')
    expect(calls.filter(u => u.includes('/api/resolve'))).toHaveLength(4)
  })
})

describe('kimunClient Sostén', () => {
  it('asks the certainty and consequences of a node and re-anchors with the reason and the old anchor', async () => {
    const calls = []
    const client = createKimunClient('', fakeFetch(200, { ok: true, data: { value: { added: true } } }, calls))
    const saved = []
    client.onSaved(() => saved.push('saved'))
    await client.certainty('Decision')
    await client.consequences()
    await client.reanchor({ node: 'Decision', at: 'at:a.md#[["A"] {:type :paragraph, :n 1}]', reason: 'se movió', old: 'at:a.md' })
    expect(calls.map(c => c.url)).toEqual(['/api/certainty?ref=Decision', '/api/consequences', '/api/reanchor'])
    expect(JSON.parse(calls[2].init.body)).toEqual({
      node: 'Decision', at: 'at:a.md#[["A"] {:type :paragraph, :n 1}]', reason: 'se movió', old: 'at:a.md',
    })
    expect(saved).toEqual(['saved'])
  })
})
