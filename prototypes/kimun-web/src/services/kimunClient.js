import { parseLostHeader } from '../projections/projectionText.js'

export function bridgeUrlFromSearch(search = '') {
  const value = new URLSearchParams(search).get('bridge')
  if (value === null || value === '1') return ''
  const url = new URL(value)
  if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password) {
    throw new Error('URL del bridge inválida')
  }
  return url.origin
}

const missingStates = new Set(['unresolved', 'missing', 'file-missing'])

export function anchorBadge(anchor) {
  return missingStates.has(anchor?.status) ? 'missing' : (anchor?.status ?? 'unknown')
}

export function anchorRange(anchor, file) {
  if (!anchor || missingStates.has(anchor.status)) return undefined
  const lines = anchor.kind === 'file' && file?.kind === 'clojure'
    && ['anchored', 'mutated', 'resolved'].includes(anchor.status)
    ? [0, file.line_count]
    : anchor.lines
  if (!Array.isArray(lines) || lines.length !== 2 || !lines.every(Number.isInteger)) return undefined
  const [start, end] = lines
  if (start < 0 || start >= end || end > (file?.line_count ?? 0)) return undefined
  return [start + 1, end]
}

export function createKimunClient(baseUrl = '', fetchApi = globalThis.fetch) {
  async function request(method, endpoint, { params = {}, body, signal } = {}) {
    const entries = Object.entries(params).filter(([, value]) => value != null && value !== '')
    const query = new URLSearchParams(entries)
    const suffix = query.size ? '?' + query : ''
    const init = { method, signal }
    if (body !== undefined) {
      init.headers = { 'Content-Type': 'application/json' }
      init.body = JSON.stringify(body)
    }
    const response = await fetchApi(baseUrl + '/api/' + endpoint + suffix, init)
    const payload = await response.json()
    if (!response.ok || !payload.ok) throw bridgeError(response, payload)
    return payload
  }

  function bridgeError(response, payload) {
    const error = new Error(payload?.error?.message ?? 'El bridge respondió ' + response.status)
    error.code = payload?.error?.type
    error.status = response.status
    error.data = payload?.error?.data
    return error
  }

  // Writes announce themselves so caches of derived data (the resolved
  // references below) can be dropped after any save.
  const savedListeners = new Set()
  const refCache = new Map()
  function emitSaved() {
    refCache.clear()
    for (const fn of [...savedListeners]) fn()
  }

  return {
    onSaved(fn) {
      savedListeners.add(fn)
      return () => savedListeners.delete(fn)
    },
    emitSaved,
    // resolveRef memoized per reference until the next save; a failed
    // resolution is not kept.
    resolveRefCached(ref) {
      if (!refCache.has(ref)) {
        const pending = this.resolveRef(ref).catch(err => {
          if (refCache.get(ref) === pending) refCache.delete(ref)
          throw err
        })
        refCache.set(ref, pending)
      }
      return refCache.get(ref)
    },
    health(signal) {
      return request('GET', 'health', { signal })
    },
    async catalog(signal) {
      return (await request('GET', 'catalog', { signal })).data.value
    },
    async evalSexpr(code, { write = false, signal } = {}) {
      const data = (await request('POST', 'eval', { body: { code, write }, signal })).data
      if (write) emitSaved()
      return data
    },
    async listFiles(signal) {
      return (await request('GET', 'files', { signal })).files
    },
    readFile(path, signal) {
      return request('GET', 'file', { params: { path }, signal })
    },
    async listAnchors(path, { since, signal } = {}) {
      return (await request('GET', 'anchors', { params: { path, since }, signal })).data.anchors
    },
    async listPreviews({ path, signal } = {}) {
      return (await request('GET', 'preview', { params: { path }, signal })).data.files
    },
    async getGraph({ relation, kind, limit, signal } = {}) {
      return (await request('GET', 'graph', { params: { relation, kind, limit }, signal })).data.value
    },
    async resolveRef(ref, signal) {
      return (await request('GET', 'resolve', { params: { ref }, signal })).data.value
    },
    async viewData(spec, signal) {
      const body = typeof spec === 'string' ? { view: spec } : { spec }
      return (await request('POST', 'view', { body, signal })).data.value
    },
    async listViews(signal) {
      return (await request('GET', 'views', { signal })).data.value
    },
    async notations(signal) {
      return (await request('GET', 'notations', { signal })).data.value
    },
    async renderView(spec, notation, signal) {
      const body = typeof spec === 'string' ? { view: spec } : { spec }
      if (notation) body.notation = notation
      return (await request('POST', 'view', { body, signal })).data.value
    },
    async exportSpec(spec, notation, signal) {
      const body = typeof spec === 'string' ? { view: spec, notation } : { spec, notation }
      const response = await fetchApi(baseUrl + '/api/view/export', {
        method: 'POST', signal, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body),
      })
      if (!response.ok) throw bridgeError(response, await response.json().catch(() => null))
      // What the way back lost travels in X-Kimun-Lost ("<nodes>,<edges>").
      return { yaml: await response.text(), lost: parseLostHeader(response.headers?.get?.('X-Kimun-Lost')) }
    },
    async getTypes(signal) {
      return (await request('GET', 'types', { signal })).data.value
    },
    async getPlugins(signal) {
      return (await request('GET', 'plugins', { signal })).data
    },
    async getAuthorDocument(path, signal) {
      return (await request('GET', 'author/document', { params: { path }, signal })).data.value
    },
    async saveAuthorDocument(path, { blocks, content, expectedHash, base, signal } = {}) {
      const body = content !== undefined ? { path, content } : { path, blocks }
      if (expectedHash) body.expected_hash = expectedHash
      // The text that was read: with it a stale save is merged, not refused.
      if (typeof base === 'string') body.base = base
      const value = (await request('POST', 'author/save', { body, signal })).data.value
      emitSaved()
      // The save answers {path, merged, written, document}: callers get the
      // written document, with `merged` true when changes made elsewhere were kept.
      return value?.document ? { ...value.document, merged: value.merged === true } : value
    },
    // Sostén (principle 7): the certainty of every node with supports, or of
    // one ({ref, state, supports}; a node without supports is 404
    // support/no-supports), and where a change goes.
    async certainty(ref, signal) {
      return (await request('GET', 'certainty', { params: { ref }, signal })).data.value
    },
    async consequences(ref, signal) {
      return (await request('GET', 'consequences', { params: { ref }, signal })).data.value
    },
    // Re-anchor `node` to the anchor `at`, saying why (`reason`); `old` picks
    // the anchor it stands in for. Answers the declare-add! answer plus `replaces`.
    async reanchor({ node, at, reason, old, to, signal }) {
      const body = { node, at, reason }
      if (old) body.old = old
      if (to) body.to = to
      const value = (await request('POST', 'reanchor', { body, signal })).data.value
      emitSaved()
      return value
    },
    async addDeclaration({ to, form, context, expectedHash, signal }) {
      const body = context ? { to, form, context } : { to, form }
      if (expectedHash) body.expected_hash = expectedHash
      const value = (await request('POST', 'author/declare', { body, signal })).data.value
      emitSaved()
      return value
    },
  }
}
