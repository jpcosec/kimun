import { describe, expect, it } from 'vitest'
import { EXPORTABLE, defaultNotation, notationRequest } from '../NotationView.jsx'

describe('notation view requests', () => {
  it('draws a declared view by name, a hierarchy by prefix and anything else as a focus', () => {
    expect(notationRequest('view:arbol')).toBe('arbol')
    expect(notationRequest('ring', { scope: 'hierarchy' })).toEqual({ hierarchy: 'ring' })
    expect(notationRequest('term:UI.view', { scope: 'hierarchy' })).toEqual({ hierarchy: 'UI.view' })
    expect(notationRequest('kimun.kernel.db', { depth: 2 }))
      .toEqual({ focus: 'kimun.kernel.db', depth: 2, direction: 'both', edges: 'all' })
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
})
