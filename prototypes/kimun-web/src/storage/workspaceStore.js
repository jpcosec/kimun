const prefix = 'kimun:demo:2:'

export async function makeVersion(nodeId, markdown, parent, date = new Date().toISOString(), cryptoApi = globalThis.crypto) {
  const input = new TextEncoder().encode(JSON.stringify([nodeId, parent, markdown]))
  const digest = await cryptoApi.subtle.digest('SHA-256', input)
  const id = Array.from(new Uint8Array(digest), byte => byte.toString(16).padStart(2, '0')).join('')
  return { id, parent, date, markdown }
}

export function createWorkspaceStore({ storage, nodes, locks, cryptoApi }) {
  function readVersions(nodeId, fallback) {
    const stored = JSON.parse(storage.getItem(prefix + nodeId + ':versions'))
    return stored?.length ? stored : fallback
  }

  function persistDraft(nodeId, markdown) {
    storage.setItem(prefix + nodeId + ':draft', markdown)
  }

  function commitVersion(nodeId, markdown, fallback) {
    async function commit() {
      const versions = readVersions(nodeId, fallback)
      if (versions[0].markdown === markdown) return versions
      const version = await makeVersion(nodeId, markdown, versions[0].id, undefined, cryptoApi)
      const updated = [version, ...versions]
      storage.setItem(prefix + nodeId + ':versions', JSON.stringify(updated))
      return updated
    }

    return locks ? locks.request(prefix + nodeId, commit) : commit()
  }

  async function loadWorkspace() {
    const entries = await Promise.all(nodes.map(async node => {
      const seed = []
      if (node.previous) {
        seed.push(await makeVersion(node.id, node.previous, null, '2026-11-19T18:00:00Z', cryptoApi))
      }
      seed.unshift(await makeVersion(node.id, node.initial, seed[0]?.id ?? null, '2026-11-24T18:00:00Z', cryptoApi))
      try {
        const versions = readVersions(node.id, seed)
        const markdown = storage.getItem(prefix + node.id + ':draft') ?? versions[0].markdown
        return [node.id, { markdown, versions }]
      } catch {
        return [node.id, { markdown: node.initial, versions: seed }]
      }
    }))
    return new Map(entries)
  }

  return { persistDraft, commitVersion, loadWorkspace }
}
