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
    const client = createKimunClient('', fakeFetch(200, { ok: true, data: { value: { 'content-hash': 'h2' } } }, calls))
    const res = await client.saveAuthorDocument('docs/a.md', { content: 'x', expectedHash: 'h1' })
    expect(JSON.parse(calls[0].init.body)).toEqual({ path: 'docs/a.md', content: 'x', expected_hash: 'h1' })
    expect(res['content-hash']).toBe('h2')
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
