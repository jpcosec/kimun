import { describe, expect, it } from 'vitest'
import { anchorRef, parseAnchorRef, refKind, refPath, sameLocator } from '../refs.js'

describe('references', () => {
  it('classifies every prefix of kimun.kernel.base.ref and treats the rest as terms', () => {
    expect(['term:x', 'at:a.md', 'doc:a.md', 'files:src/**', 'generated:o.md', 'prop:ab', 'rel:r', 'view:v', 'Ring', ''].map(refKind))
      .toEqual(['term', 'anchor', 'doc', 'files', 'generated', 'proposition', 'relation', 'view', 'term', null])
    expect(refPath('at:docs/a.md#[{:defn "f"}]')).toBe('docs/a.md')
    expect(refPath('doc:docs/a.md')).toBe('docs/a.md')
  })

  it('reads an anchor locator from EDN in the shape the bridge sends as JSON', () => {
    const parsed = parseAnchorRef('at:docs/guia.md#[["Guía"] {:type :paragraph, :n 1}]')
    expect(parsed).toEqual({ path: 'docs/guia.md', locator: [['Guía'], { type: 'paragraph', n: 1 }] })
    expect(sameLocator(parsed.locator, [['Guía'], { type: 'paragraph', n: 1 }])).toBe(true)
    expect(sameLocator(parsed.locator, [['Guía'], { type: 'paragraph', n: 9 }])).toBe(false)
    expect(parseAnchorRef('at:src/app.clj')).toEqual({ path: 'src/app.clj', locator: [] })
    expect(parseAnchorRef('at:x#[{:a')).toBeNull()
  })

  it('renders a JSON locator to the canonical at: id of graph-db/node-id', () => {
    // The ids below are the ones /api/graph returns for the e2e fixture.
    expect(anchorRef('docs/guia.md', [['Guía'], { type: 'paragraph', n: 1 }]))
      .toBe('at:docs/guia.md#[["Guía"] {:type :paragraph, :n 1}]')
    expect(anchorRef('src/app.clj', [{ defn: 'saludar' }])).toBe('at:src/app.clj#[{:defn "saludar"}]')
    expect(anchorRef('docs/guia.md', [])).toBe('at:docs/guia.md')
  })
})
