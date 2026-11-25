export function bridgeUrlFromSearch(search) {
  const value = new URLSearchParams(search).get('bridge')
  if (value === null) return null
  if (value === '1') return ''
  const url = new URL(value)
  if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password) {
    throw new Error('URL del bridge inválida')
  }
  return url.origin
}

export function createKimunBridgeDataSource(baseUrl, fetchApi = globalThis.fetch) {
  async function get(endpoint, params, signal) {
    const query = new URLSearchParams(Object.entries(params).filter(([, value]) => value != null))
    const suffix = query.size ? '?' + query : ''
    const response = await fetchApi(baseUrl + '/api/' + endpoint + suffix, { signal })
    const payload = await response.json()
    if (!response.ok || !payload.ok) {
      throw new Error(payload.error?.message ?? 'El bridge respondió ' + response.status)
    }
    return payload
  }

  return {
    async listFiles(signal) {
      return (await get('files', {}, signal)).files
    },
    readFile(path, signal) {
      return get('file', { path }, signal)
    },
    async listPreviews({ path, signal } = {}) {
      return (await get('preview', { path }, signal)).data.files
    },
    async listAnchors(path, { since, signal } = {}) {
      return (await get('anchors', { path, since }, signal)).data.anchors
    },
  }
}

const missingStates = new Set(['unresolved', 'missing', 'file-missing'])

export function anchorBadge(anchor) {
  return missingStates.has(anchor.status) ? 'missing' : anchor.status
}

export function anchorRange(anchor, file) {
  if (!anchor || missingStates.has(anchor.status)) return undefined
  const lines = anchor.kind === 'file' && file.kind === 'clojure'
    && ['anchored', 'mutated', 'resolved'].includes(anchor.status)
    ? [0, file.line_count] : anchor.lines
  if (!Array.isArray(lines) || lines.length !== 2 || !lines.every(Number.isInteger)) return undefined
  const [start, end] = lines
  if (start < 0 || start >= end || end > file.line_count) return undefined
  return [start + 1, end]
}
