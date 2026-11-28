import { describe, expect, it } from 'vitest'
import { VIEWS, naturalView, viewFor } from '../viewRegistry.jsx'

describe('view registry', () => {
  it('opens documents in the document view, anchors and nothing in the IDE, every other kind in the graph', () => {
    expect(['doc:a.md', 'at:a.md#[{:defn "f"}]', '', 'generated:out/x.md', 'Term', 'rel:r', 'view:v']
      .map(r => naturalView(r).id))
      .toEqual(['document', 'ide', 'ide', 'graph', 'graph', 'graph', 'graph'])
  })

  it('the document view accepts documents, anchors, generated files and nothing', () => {
    expect(['doc:a.md', 'at:a.md', 'generated:out/x.md', '', 'Term'].map(r => viewFor('document', r).id))
      .toEqual(['document', 'document', 'document', 'document', 'graph'])
  })

  it('keeps a requested view only when it accepts the kind', () => {
    expect(viewFor('author', 'doc:a.md').id).toBe('author')
    expect(viewFor('author', 'Term').id).toBe('graph')
    expect(viewFor('catalog', '').id).toBe('catalog')
    expect(viewFor('catalog', 'doc:a.md').id).toBe('document')
    expect(viewFor('ide', 'doc:a.md').id).toBe('ide')
    expect(viewFor('notation', 'view:v').id).toBe('notation')
    expect(viewFor('notation', 'doc:a.md').id).toBe('notation')
    expect(VIEWS.map(v => v.id)).toEqual(['document', 'ide', 'graph', 'notation', 'author', 'catalog'])
  })
})
