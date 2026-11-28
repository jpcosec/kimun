import { describe, expect, it } from 'vitest'
import { provenanceLabel } from '../provenance.js'

describe('provenanceLabel', () => {
  it('says who declared it, or that nobody signed it', () => {
    expect(provenanceLabel({ how: 'declared', by: 'jp' })).toBe('declarada por jp')
    expect(provenanceLabel({ how: ':declared', by: null })).toBe('declarada (sin autor)')
    expect(provenanceLabel({ how: 'declared', by: '  ' })).toBe('declarada (sin autor)')
  })

  it('names the reading that observed it, and marks what kimun calculated', () => {
    expect(provenanceLabel({ how: 'observed', by: 'reading kimun/leer.clj:3' })).toBe('observada (lectura kimun/leer.clj:3)')
    expect(provenanceLabel({ how: 'calculated', by: 'whoever' })).toBe('calculada')
  })

  it('answers null when it is not known how', () => {
    expect(provenanceLabel({})).toBeNull()
    expect(provenanceLabel()).toBeNull()
    expect(provenanceLabel({ how: 'guessed', by: 'x' })).toBeNull()
  })
})
