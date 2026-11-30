import { describe, expect, it } from 'vitest'
import { EXPORTABLE, defaultNotation, notationLooked, notationRequest } from '../NotationView.jsx'

describe('notation view requests', () => {
  it('draws a declared view by name, a hierarchy by prefix and anything else as a focus', () => {
    expect(notationRequest('view:arbol')).toBe('arbol')
    expect(notationRequest('ring', { scope: 'hierarchy' })).toEqual({ hierarchy: 'ring' })
    expect(notationRequest('term:UI.view', { scope: 'hierarchy' })).toEqual({ hierarchy: 'UI.view' })
    expect(notationRequest('kimun.kernel.graph.db', { depth: 2 }))
      .toEqual({ focus: 'kimun.kernel.graph.db', depth: 2, direction: 'both', edges: 'all' })
    expect(notationRequest('doc:README.md')).toEqual({ focus: 'doc:README.md', depth: 1, direction: 'both', edges: 'all' })
    expect(notationRequest('')).toBeNull()
  })

  it('defaults to hierarchy only for a hierarchy spec, declared or not', () => {
    const views = [{ name: 'arbol', spec: { hierarchy: 'app' } }, { name: 'vecindad', spec: { focus: 'a' } }]
    expect(defaultNotation('arbol', views)).toBe('hierarchy')
    expect(defaultNotation('vecindad', views)).toBe('component')
    expect(defaultNotation({ hierarchy: 'ring' })).toBe('hierarchy')
    expect(defaultNotation({ focus: 'x', depth: 1 })).toBe('component')
  })

  it('offers the spec YAML only for the notations export-spec knows', () => {
    expect(EXPORTABLE.includes('statechart')).toBe(true)
    expect(EXPORTABLE.includes('hierarchy')).toBe(false)
  })

  it('says what the drawn view looked at, counting its edges without the nest links', () => {
    const view = {
      spec: { focus: 'Machine.Idle', depth: 2 },
      looked: { mode: 'focus', depth: 2, direction: 'both', limit: 200, truncated: false, 'hidden-edges': 0 },
      links: [{ order: 0 }, { order: 1 }, { order: 2 }],
      skipped: [{ relation: 'r' }],
    }
    expect(notationLooked(view)).toBe('Miré: vecindad de Machine.Idle, profundidad 2, ambas direcciones, 3 aristas')
    const named = { spec: 'arbol', looked: { mode: 'hierarchy', limit: 200, truncated: true }, links: [], skipped: [] }
    expect(notationLooked(named, [{ name: 'arbol', spec: { hierarchy: 'app' } }]))
      .toBe('Miré: jerarquía de app, 0 aristas, truncada en 200 nodos')
    expect(notationLooked({ spec: {}, links: [] })).toBeNull()
  })
})
