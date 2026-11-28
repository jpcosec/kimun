import { describe, expect, it } from 'vitest'
import { VIEWS, naturalView, viewFor } from '../viewRegistry.jsx'

describe('view registry', () => {
  it('opens documents and anchors in the IDE and every other kind in the graph', () => {
    expect(['doc:a.md', 'at:a.md#[{:defn "f"}]', 'Term', 'rel:r', 'view:v'].map(r => naturalView(r).id))
      .toEqual(['ide', 'ide', 'graph', 'graph', 'graph'])
  })

  it('keeps a requested view only when it accepts the kind', () => {
    expect(viewFor('author', 'doc:a.md').id).toBe('author')
    expect(viewFor('author', 'Term').id).toBe('graph')
    expect(viewFor('catalog', '').id).toBe('catalog')
    expect(viewFor('catalog', 'doc:a.md').id).toBe('ide')
    expect(viewFor('notation', 'view:v').id).toBe('notation')
    expect(viewFor('notation', 'doc:a.md').id).toBe('notation')
    expect(VIEWS.map(v => v.id)).toEqual(['ide', 'graph', 'notation', 'author', 'catalog'])
  })
})
