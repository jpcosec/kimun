import { describe, expect, it } from 'vitest'
import { closePanel, openPanel, parseRoute, serializeRoute } from '../route.js'

describe('route grammar', () => {
  it('parses the documented example', () => {
    expect(parseRoute('#/ide/doc%3AREADME.md|graph/RingZeroNamespace?a=1')).toEqual({
      panels: [{ view: 'ide', ref: 'doc:README.md' }, { view: 'graph', ref: 'RingZeroNamespace' }],
      active: 1,
    })
  })

  it('round-trips refs that contain the separators | / ? and #', () => {
    const state = {
      panels: [
        { view: 'ide', ref: 'at:docs/a b.md#[["Guía"] {:type :paragraph, :n 1}]' },
        { view: 'graph', ref: 'term:x|y?a=2' },
        { view: 'catalog', ref: '' },
      ],
      active: 2,
    }
    const hash = serializeRoute(state)
    expect(hash).toBe('#/ide/' + encodeURIComponent(state.panels[0].ref) + '|graph/term%3Ax%7Cy%3Fa%3D2|catalog/?a=2')
    expect(parseRoute(hash)).toEqual(state)
  })

  it('omits ?a for the first panel and reads its absence as 0', () => {
    const state = { panels: [{ view: 'ide', ref: 'doc:a' }, { view: 'graph', ref: 'T' }], active: 0 }
    expect(serializeRoute(state)).toBe('#/ide/doc%3Aa|graph/T')
    expect(parseRoute('#/ide/doc%3Aa|graph/T').active).toBe(0)
  })

  it('yields no panels for an empty or foreign hash and clamps the active index', () => {
    expect(parseRoute('')).toEqual({ panels: [], active: 0 })
    expect(parseRoute('#section')).toEqual({ panels: [], active: 0 })
    expect(parseRoute('#/ide/doc%3Aa?a=7').active).toBe(0)
    expect(parseRoute('#/ide/%E0%A4%A|graph/T').panels).toEqual([{ view: 'graph', ref: 'T' }])
  })
})

describe('panel operations', () => {
  const two = { panels: [{ view: 'ide', ref: 'doc:a' }, { view: 'graph', ref: 'T' }], active: 0 }

  it("'here' replaces the active panel and 'side' inserts after it", () => {
    expect(openPanel(two, 'author', 'doc:a', 'here')).toEqual({
      panels: [{ view: 'author', ref: 'doc:a' }, { view: 'graph', ref: 'T' }], active: 0,
    })
    expect(openPanel(two, 'author', 'doc:a', 'side')).toEqual({
      panels: [{ view: 'ide', ref: 'doc:a' }, { view: 'author', ref: 'doc:a' }, { view: 'graph', ref: 'T' }],
      active: 1,
    })
  })

  it('a fourth panel replaces the active one', () => {
    const three = { panels: [{ view: 'ide', ref: 'doc:a' }, { view: 'graph', ref: 'T' }, { view: 'catalog', ref: '' }], active: 1 }
    expect(openPanel(three, 'author', 'doc:b', 'side')).toEqual({
      panels: [{ view: 'ide', ref: 'doc:a' }, { view: 'author', ref: 'doc:b' }, { view: 'catalog', ref: '' }],
      active: 1,
    })
  })

  it('closing keeps the active panel when possible and never closes the last one', () => {
    const three = { panels: [{ view: 'ide', ref: 'a' }, { view: 'graph', ref: 'b' }, { view: 'catalog', ref: '' }], active: 2 }
    expect(closePanel(three, 0)).toEqual({ panels: three.panels.slice(1), active: 1 })
    expect(closePanel(three, 2)).toEqual({ panels: three.panels.slice(0, 2), active: 1 })
    const one = { panels: [{ view: 'ide', ref: '' }], active: 0 }
    expect(closePanel(one, 0)).toBe(one)
  })
})
