import { describe, expect, it } from 'vitest'
import {
  documentEmptyReason,
  emptyReasonText,
  lookedSummary,
  lostOnReturn,
  parseLostHeader,
  projectionLine,
} from '../projectionText.js'

describe('what a projection says about itself', () => {
  it('names the rules, what it keeps and the links it did not draw', () => {
    const projection = { rules: 'notation-contract §4-§6 con la notación statechart', conserves: 'part', check: 'measured', lost: { 'skipped-links': 3, 'nodes-without-glyph': 0 } }
    expect(projectionLine(projection))
      .toBe('Reglas: notation-contract §4-§6 con la notación statechart · conserva una parte · 3 links sin dibujar')
    expect(projectionLine({ rules: 'r', conserves: 'all', lost: { 'skipped-links': 1 } })).toBe('Reglas: r · conserva todo · 1 link sin dibujar')
    expect(projectionLine(undefined)).toBeNull()
  })

  it('reads the lost counts of the export header and says what the way back lost', () => {
    expect(parseLostHeader('0,2')).toEqual({ nodes: 0, edges: 2 })
    expect(parseLostHeader(null)).toBeNull()
    expect(parseLostHeader('dos')).toBeNull()
    expect(lostOnReturn({ nodes: 0, edges: 0 })).toBe('Al volver no se perdió nada')
    expect(lostOnReturn({ nodes: 2, edges: 3 })).toBe('Al volver se perdieron 2 nodos y 3 relaciones')
    expect(lostOnReturn({ nodes: [], edges: [['A', 'contains', 'B']] })).toBe('Al volver se perdieron 0 nodos y 1 relación')
  })
})

describe('what an answer says it looked at', () => {
  it('tells a document without marking from a file that does not exist', () => {
    expect(emptyReasonText('sin-marcado')).toBe('Este documento no tiene marcado')
    expect(emptyReasonText('archivo-inexistente')).toBe('El archivo no existe')
    expect(emptyReasonText('otra')).toBeNull()
    expect(documentEmptyReason({ error: { code: 'file/not-found', status: 404 } })).toBe('archivo-inexistente')
    expect(documentEmptyReason({ doc: { anchors: [] } })).toBe('sin-marcado')
    expect(documentEmptyReason({ doc: { anchors: [{ ref: 'at:a.md' }] } })).toBeNull()
    expect(documentEmptyReason({ error: { code: 'path/forbidden', status: 403 } })).toBeNull()
  })

  it('sums up the mode, depth, direction, edges and what it hid or cut', () => {
    const looked = { mode: 'focus', depth: 2, direction: 'both', limit: 200, truncated: false, 'hidden-edges': 370 }
    expect(lookedSummary(looked, { spec: { focus: 'X' }, edges: 164 }))
      .toBe('Miré: vecindad de X, profundidad 2, ambas direcciones, 164 aristas, 370 ocultas')
    expect(lookedSummary({ mode: 'focus', depth: 1, direction: 'out', limit: 5, truncated: true, 'hidden-edges': 0 }, { spec: { focus: 'A' }, edges: 1 }))
      .toBe('Miré: vecindad de A, profundidad 1, salientes, 1 arista, truncada en 5 nodos')
    expect(lookedSummary({ mode: 'hierarchy', limit: 200, truncated: false }, { spec: { hierarchy: 'UI' }, edges: 0 }))
      .toBe('Miré: jerarquía de UI, 0 aristas')
    expect(lookedSummary({ mode: 'query', limit: 200, truncated: false }, { edges: 4 })).toBe('Miré: query Datalog, 4 aristas')
    expect(lookedSummary(undefined)).toBeNull()
    // Principle 7: the zone says how firmly it stands.
    expect(lookedSummary({ mode: 'query', limit: 200, truncated: false, certainty: { firm: 1, moved: 2, loose: 0, none: 4 } }, { edges: 4 }))
      .toBe('Miré: query Datalog, 4 aristas, 1 firme, 2 movidos, 0 sueltos')
  })
})
