import { webcrypto } from 'node:crypto'
import { beforeEach, describe, expect, it } from 'vitest'
import { demoNodes } from '../../demo.js'
import { createWorkspaceStore } from '../workspaceStore.js'

const nodeId = 'versiones'
const oldVersion = {
  id: 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa',
  parent: null,
  date: '2026-11-19T18:00:00Z',
  markdown: '# Versiones\n\nTexto anterior.\n',
}

function store() {
  return createWorkspaceStore({ storage: localStorage, nodes: demoNodes, cryptoApi: webcrypto })
}

describe('workspaceStore', () => {
  beforeEach(() => localStorage.clear())

  it('reads drafts and versions written with the previous kimun:demo:2 keys', async () => {
    localStorage.setItem('kimun:demo:2:' + nodeId + ':versions', JSON.stringify([oldVersion]))
    localStorage.setItem('kimun:demo:2:' + nodeId + ':draft', '# Borrador previo\n')

    const documents = await store().loadWorkspace()

    expect(documents.get(nodeId).markdown).toBe('# Borrador previo\n')
    expect(documents.get(nodeId).versions).toEqual([oldVersion])
    expect(localStorage.getItem('kimun:demo:2:' + nodeId + ':draft')).toBe('# Borrador previo\n')
  })

  it('persists a draft under the exact legacy key', () => {
    store().persistDraft(nodeId, '# Nuevo borrador\n')

    expect(localStorage.getItem('kimun:demo:2:' + nodeId + ':draft')).toBe('# Nuevo borrador\n')
  })

  it('commits a version on top of preexisting history and reloads it', async () => {
    localStorage.setItem('kimun:demo:2:' + nodeId + ':versions', JSON.stringify([oldVersion]))

    const versions = await store().commitVersion(nodeId, '# Versiones\n\nTexto nuevo.\n', [oldVersion])

    expect(versions).toHaveLength(2)
    expect(versions[0]).toMatchObject({
      parent: oldVersion.id,
      markdown: '# Versiones\n\nTexto nuevo.\n',
    })
    expect(versions[1]).toEqual(oldVersion)

    const stored = JSON.parse(localStorage.getItem('kimun:demo:2:' + nodeId + ':versions'))
    expect(stored).toEqual(versions)

    const documents = await store().loadWorkspace()
    expect(documents.get(nodeId).versions).toEqual(versions)
    expect(documents.get(nodeId).markdown).toBe(versions[0].markdown)
  })

  it('does not duplicate a version when the markdown is already current', async () => {
    localStorage.setItem('kimun:demo:2:' + nodeId + ':versions', JSON.stringify([oldVersion]))

    const versions = await store().commitVersion(nodeId, oldVersion.markdown, [oldVersion])

    expect(versions).toEqual([oldVersion])
    expect(JSON.parse(localStorage.getItem('kimun:demo:2:' + nodeId + ':versions'))).toEqual([oldVersion])
  })

  it('falls back to the demo seed when there is no stored workspace', async () => {
    const documents = await store().loadWorkspace()
    const versions = documents.get('mapa').versions

    expect(versions).toHaveLength(2)
    expect(versions[0].parent).toBe(versions[1].id)
    expect(versions[0].markdown).toContain('# Mapa de Kimun')
    expect(documents.get('mapa').markdown).toBe(demoNodes.find(node => node.id === 'mapa').initial)
    expect(documents.get(nodeId).versions).toHaveLength(1)
  })
})
