import { describe, expect, it, vi } from 'vitest'
import { anchorBadge, anchorRange, bridgeUrlFromSearch, createKimunBridgeDataSource } from '../kimunBridgeDataSource.js'

function response(payload, status = 200) {
  return { ok: status === 200, status, json: async () => payload }
}

describe('Kimun bridge client', () => {
  it('chooses default proxy or an explicit HTTP origin and validates schemes', () => {
    expect(bridgeUrlFromSearch('')).toBe('')
    expect(bridgeUrlFromSearch('?other=1')).toBe('')
    expect(bridgeUrlFromSearch('?bridge=1')).toBe('')
    expect(bridgeUrlFromSearch('?bridge=http%3A%2F%2F127.0.0.1%3A8788')).toBe('http://127.0.0.1:8788')
    expect(() => bridgeUrlFromSearch('?bridge=file:///tmp')).toThrow('URL del bridge inválida')
    expect(() => bridgeUrlFromSearch('?bridge=http://user:pass@127.0.0.1:8788')).toThrow('URL del bridge inválida')
  })

  it('reads files and anchors, encoding paths and forwarding cancellation', async () => {
    const file = { ok: true, path: 'a + b.cljc', kind: 'clojure', content: '(ns a)', line_count: 1 }
    const anchor = { status: 'resolved', kind: 'file' }
    const fetchApi = vi.fn()
      .mockResolvedValueOnce(response({ ok: true, files: [file] }))
      .mockResolvedValueOnce(response(file))
      .mockResolvedValueOnce(response({ ok: true, data: { anchors: [anchor] } }))
    const source = createKimunBridgeDataSource('', fetchApi)
    const signal = new AbortController().signal
    expect(await source.listFiles(signal)).toEqual([file])
    expect(await source.readFile(file.path, signal)).toEqual(file)
    expect(await source.listAnchors(file.path, { since: 'HEAD~1', signal })).toEqual([anchor])
    expect(fetchApi.mock.calls).toEqual([
      ['/api/files', { method: 'GET', signal }],
      ['/api/file?path=a+%2B+b.cljc', { method: 'GET', signal }],
      ['/api/anchors?path=a+%2B+b.cljc&since=HEAD%7E1', { method: 'GET', signal }],
    ])
  })

  it('uses the bridge error message for refused reads and exposes HTTP status/type', async () => {
    const fetchApi = vi.fn().mockResolvedValue(
      response({ ok: false, error: { type: 'out-of-project', message: 'Fuera del proyecto' } }, 403),
    )
    const source = createKimunBridgeDataSource('http://localhost:8788', fetchApi)
    await expect(source.readFile('../escape')).rejects.toMatchObject({
      message: 'Fuera del proyecto',
      code: 'out-of-project',
      status: 403,
    })
    expect(fetchApi).toHaveBeenCalledWith('http://localhost:8788/api/file?path=..%2Fescape', {
      method: 'GET',
      signal: undefined,
    })
  })

  it('converts half-open Clojure offsets to one-based inclusive viewer ranges', () => {
    const markdown = { kind: 'markdown', line_count: 7 }
    expect(anchorRange({ status: 'resolved', kind: 'section', lines: [4, 7] }, markdown)).toEqual([5, 7])
    expect(anchorRange({ status: 'mutated', kind: 'block', lines: [0, 1] }, markdown)).toEqual([1, 1])
    expect(anchorRange({ status: 'resolved', kind: 'block', lines: [7, 8] }, markdown)).toBeUndefined()
    const code = { kind: 'clojure', line_count: 2 }
    expect(anchorRange({ status: 'resolved', kind: 'file' }, code)).toEqual([1, 2])
    expect(anchorRange({ status: 'anchored', kind: 'file' }, code)).toEqual([1, 2])
    expect(anchorRange({ status: 'resolved', kind: 'file' }, { ...code, line_count: 0 })).toBeUndefined()
  })

  it.each(['unresolved', 'missing', 'file-missing'])('maps %s to missing without highlighting', status => {
    const anchor = { status, kind: 'file' }
    expect(anchorBadge(anchor)).toBe('missing')
    expect(anchorRange(anchor, { kind: 'clojure', line_count: 2 })).toBeUndefined()
  })

  it('lists previews and forwards the optional path and cancellation', async () => {
    const files = [{ path: 'out/guía.md', text: 'Preview' }]
    const fetchApi = vi.fn().mockResolvedValue(response({ ok: true, data: { files } }))
    const source = createKimunBridgeDataSource('', fetchApi)
    const signal = new AbortController().signal
    expect(await source.listPreviews()).toEqual(files)
    expect(await source.listPreviews({ path: files[0].path, signal })).toEqual(files)
    expect(fetchApi.mock.calls).toEqual([
      ['/api/preview', { method: 'GET', signal: undefined }],
      ['/api/preview?path=out%2Fgu%C3%ADa.md', { method: 'GET', signal }],
    ])
  })

  it('evaluates S-expressions and reads graph, types, plugins and authoring endpoints', async () => {
    const fetchApi = vi.fn()
      .mockResolvedValueOnce(response({ ok: true, data: { value: { namespace: 'kimun.repl', functions: [] } } }))
      .mockResolvedValueOnce(response({ ok: true, data: { result: 42, value: 42 } }))
      .mockResolvedValueOnce(response({ ok: true, data: { value: { nodes: [], edges: [] } } }))
      .mockResolvedValueOnce(response({ ok: true, data: { value: { registered: [] } } }))
      .mockResolvedValueOnce(response({ ok: true, data: { plugins: ['core'] } }))
      .mockResolvedValueOnce(response({ ok: true, data: { value: { path: 'docs/a.md', blocks: [] } } }))
      .mockResolvedValueOnce(response({ ok: true, data: { value: { saved: true, path: 'docs/a.md' } } }))
      .mockResolvedValueOnce(response({ ok: true, data: { value: { saved: true, path: 'docs/a.md' } } }))
      .mockResolvedValueOnce(response({ ok: true, data: { value: { added: true } } }))

    const client = createKimunBridgeDataSource('', fetchApi)
    expect(await client.catalog()).toEqual({ namespace: 'kimun.repl', functions: [] })
    expect(await client.evalSexpr('(+ 40 2)', { write: true })).toEqual({ result: 42, value: 42 })
    expect(await client.getGraph({ relation: 'about', kind: 'term', limit: 25 })).toEqual({ nodes: [], edges: [] })
    expect(await client.getTypes()).toEqual({ registered: [] })
    expect(await client.getPlugins()).toEqual({ plugins: ['core'] })
    expect(await client.getAuthorDocument('docs/a.md')).toEqual({ path: 'docs/a.md', blocks: [] })
    expect(await client.saveAuthorDocument('docs/a.md', { blocks: [{ id: 'b1', content: 'Hola' }] })).toEqual({
      saved: true,
      path: 'docs/a.md',
    })
    expect(await client.saveAuthorDocument('docs/a.md', { content: '# Hola' })).toEqual({
      saved: true,
      path: 'docs/a.md',
    })
    expect(await client.addDeclaration({
      to: 'kimun/types.clj',
      form: '(type-of (at "docs/a.md") doc)',
      context: 'kimun-web',
    })).toEqual({ added: true })

    expect(fetchApi.mock.calls).toEqual([
      ['/api/catalog', { method: 'GET', signal: undefined }],
      ['/api/eval', {
        method: 'POST',
        signal: undefined,
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ code: '(+ 40 2)', write: true }),
      }],
      ['/api/graph?relation=about&kind=term&limit=25', { method: 'GET', signal: undefined }],
      ['/api/types', { method: 'GET', signal: undefined }],
      ['/api/plugins', { method: 'GET', signal: undefined }],
      ['/api/author/document?path=docs%2Fa.md', { method: 'GET', signal: undefined }],
      ['/api/author/save', {
        method: 'POST',
        signal: undefined,
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ path: 'docs/a.md', blocks: [{ id: 'b1', content: 'Hola' }] }),
      }],
      ['/api/author/save', {
        method: 'POST',
        signal: undefined,
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ path: 'docs/a.md', content: '# Hola' }),
      }],
      ['/api/author/declare', {
        method: 'POST',
        signal: undefined,
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ to: 'kimun/types.clj', form: '(type-of (at "docs/a.md") doc)', context: 'kimun-web' }),
      }],
    ])
  })
})
