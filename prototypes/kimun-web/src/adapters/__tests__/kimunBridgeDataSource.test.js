import { describe, expect, it, vi } from 'vitest'
import { anchorBadge, anchorRange, bridgeUrlFromSearch, createKimunBridgeDataSource } from '../kimunBridgeDataSource.js'

function response(payload, status = 200) {
  return { ok: status === 200, status, json: async () => payload }
}

describe('Kimun bridge data source', () => {
  it('chooses demo, proxy, or an explicit HTTP origin', () => {
    expect(bridgeUrlFromSearch('?other=1')).toBeNull()
    expect(bridgeUrlFromSearch('?bridge=1')).toBe('')
    expect(bridgeUrlFromSearch('?bridge=http%3A%2F%2F127.0.0.1%3A8788')).toBe('http://127.0.0.1:8788')
    expect(() => bridgeUrlFromSearch('?bridge=file:///tmp')).toThrow()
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
      ['/api/files', { signal }],
      ['/api/file?path=a+%2B+b.cljc', { signal }],
      ['/api/anchors?path=a+%2B+b.cljc&since=HEAD%7E1', { signal }],
    ])
  })

  it('uses the bridge error message for refused reads', async () => {
    const fetchApi = vi.fn().mockResolvedValue(response({ ok: false, error: { message: 'Fuera del proyecto' } }, 403))
    const source = createKimunBridgeDataSource('http://localhost:8788', fetchApi)
    await expect(source.readFile('../escape')).rejects.toThrow('Fuera del proyecto')
    expect(fetchApi).toHaveBeenCalledWith('http://localhost:8788/api/file?path=..%2Fescape', { signal: undefined })
  })

  it('converts half-open Clojure offsets to one-based inclusive viewer ranges', () => {
    const markdown = { kind: 'markdown', line_count: 7 }
    expect(anchorRange({ status: 'resolved', kind: 'section', lines: [4, 7] }, markdown)).toEqual([5, 7])
    expect(anchorRange({ status: 'mutated', kind: 'block', lines: [0, 1] }, markdown)).toEqual([1, 1])
    expect(anchorRange({ status: 'resolved', kind: 'block', lines: [7, 8] }, markdown)).toBeUndefined()
    const code = { kind: 'clojure', line_count: 2 }
    expect(anchorRange({ status: 'resolved', kind: 'file' }, code)).toEqual([1, 2])
    expect(anchorRange({ status: 'resolved', kind: 'file' }, { ...code, line_count: 0 })).toBeUndefined()
  })

  it.each(['unresolved', 'missing', 'file-missing'])('maps %s to missing without highlighting', status => {
    const anchor = { status, kind: 'file' }
    expect(anchorBadge(anchor)).toBe('missing')
    expect(anchorRange(anchor, { kind: 'clojure', line_count: 2 })).toBeUndefined()
  })
})

it('lists previews and forwards the optional path and cancellation', async () => {
  const files = [{ path: 'out/guía.md', text: 'Preview' }]
  const fetchApi = vi.fn().mockResolvedValue(response({ ok: true, data: { files } }))
  const source = createKimunBridgeDataSource('', fetchApi)
  const signal = new AbortController().signal
  expect(await source.listPreviews()).toEqual(files)
  expect(await source.listPreviews({ path: files[0].path, signal })).toEqual(files)
  expect(fetchApi.mock.calls).toEqual([
    ['/api/preview', { signal: undefined }],
    ['/api/preview?path=out%2Fgu%C3%ADa.md', { signal }],
  ])
})
