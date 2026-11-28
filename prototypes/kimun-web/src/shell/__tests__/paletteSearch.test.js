import { describe, expect, it } from 'vitest'
import { PALETTE_LIMIT, paletteItems, rankItems } from '../paletteSearch.js'

describe('palette search', () => {
  const items = paletteItems(
    [{ path: 'docs/mapa.md', kind: 'markdown' }, { path: 'src/app.clj', kind: 'clojure' }],
    [
      { id: 'Mapper', kind: 'term', label: 'Mapper', types: [] },
      { id: 'at:src/app.clj', kind: 'anchor', label: 'src/app.clj' },
      { id: 'RoadMap', kind: 'term', label: 'RoadMap', types: [] },
    ],
  )

  it('takes files as doc: refs and only the term nodes of the graph', () => {
    expect(items.map(i => i.id)).toEqual(['doc:docs/mapa.md', 'doc:src/app.clj', 'Mapper', 'RoadMap'])
  })

  it('ranks prefix matches before substring matches, ignoring case', () => {
    expect(rankItems(items, 'MAP').map(i => i.id)).toEqual(['doc:docs/mapa.md', 'Mapper', 'RoadMap'])
    expect(rankItems(items, 'app').map(i => i.id)).toEqual(['doc:src/app.clj', 'Mapper'])
    const reversed = paletteItems([], [
      { id: 'RoadMap', kind: 'term', label: 'RoadMap' },
      { id: 'mapper', kind: 'term', label: 'mapper' },
    ])
    expect(rankItems(reversed, 'Map').map(i => i.id)).toEqual(['mapper', 'RoadMap'])
  })

  it('returns at most 50 results', () => {
    const many = paletteItems(Array.from({ length: 80 }, (_, i) => ({ path: `f${i}.md`, kind: 'markdown' })))
    expect(rankItems(many, 'f')).toHaveLength(PALETTE_LIMIT)
    expect(rankItems(many, '')).toHaveLength(PALETTE_LIMIT)
  })
})
