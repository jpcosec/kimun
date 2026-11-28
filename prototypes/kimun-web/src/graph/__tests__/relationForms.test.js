import { describe, expect, it } from 'vitest'
import {
  buildRelationForms,
  endpointForm,
  findRelation,
  isPlainSymbol,
  relationOptions,
  validDestination,
} from '../relationForms.js'

const ANCHOR = 'at:docs/guia.md#[["Guía"] {:type :paragraph, :n 1}]'

describe('relation forms drawn in the graph', () => {
  it('declares a new relation first, then the proposition between two terms', () => {
    expect(buildRelationForms({ name: ' explica ', doc: 'A explica B.', isNew: true, source: 'app.api', target: 'app.web' }))
      .toEqual({ forms: ['(relation explica "A explica B.")', '(explica app.api app.web)'] })
    expect(buildRelationForms({ name: 'usa', isNew: false, source: 'app.api', target: 'app.web' }))
      .toEqual({ forms: ['(usa app.api app.web)'] })
  })

  it('asks a new relation for its docstring and escapes it as a Clojure string', () => {
    expect(buildRelationForms({ name: 'explica', doc: '  ', isNew: true, source: 'a', target: 'b' }).error)
      .toMatch(/docstring/)
    expect(buildRelationForms({ name: 'cita', doc: 'A dice "hola" a B', isNew: true, source: 'a', target: 'b' }).forms[0])
      .toBe('(relation cita "A dice \\"hola\\" a B")')
  })

  it('writes an anchor as (at path locator…) keeping keywords, strings and map keys', () => {
    expect(endpointForm(ANCHOR)).toEqual({ form: '(at "docs/guia.md" ["Guía"] {:type :paragraph :n 1})' })
    expect(endpointForm('at:src/app.clj#[{:defn "saludar"}]')).toEqual({ form: '(at "src/app.clj" {:defn "saludar"})' })
    expect(endpointForm('at:README.md')).toEqual({ form: '(at "README.md")' })
    expect(buildRelationForms({ name: 'anchors', isNew: false, source: 'intro_p1', target: ANCHOR }).forms)
      .toEqual(['(anchors intro_p1 (at "docs/guia.md" ["Guía"] {:type :paragraph :n 1}))'])
  })

  it('refuses endpoints that are not plain symbols or anchors, saying why', () => {
    expect(endpointForm('dos palabras').error).toMatch(/símbolo/)
    expect(endpointForm('a/b').error).toMatch(/símbolo/)
    expect(endpointForm('doc:README.md').error).toMatch(/doc/)
    expect(endpointForm('files:src/**').error).toMatch(/files/)
    expect(endpointForm('at:x.md#[{:n').error).toMatch(/localizador/)
    expect(buildRelationForms({ name: 'usa', source: 'a b', target: 'c' }).error).toMatch(/a b/)
    expect(buildRelationForms({ name: 'no vale', source: 'a', target: 'c' }).error).toMatch(/relación/)
  })

  it('tells plain symbols apart', () => {
    for (const ok of ['app.web', 'usa.lectura', 'intro_p1', 'depende-de', 'Guía', '*x*', 'ok?']) expect(isPlainSymbol(ok)).toBe(true)
    for (const bad of ['', 'nil', 'true', '1x', '-2', ':kw', 'a/b', 'a b', '"s"', '.', '(x)']) expect(isPlainSymbol(bad)).toBe(false)
  })

  it('merges declared and drawn relations by bare name; a new name is an exact miss', () => {
    const declared = {
      'sample.rules/usa': { relation: 'sample.rules/usa', name: 'usa', context: 'sample.rules', doc: 'A usa B.', at: { file: 'kimun/rules.clj', line: 10 } },
      'sample.rules/usa.lectura': { name: 'usa.lectura', context: 'sample.rules', at: { file: 'kimun/rules.clj' } },
    }
    const edges = [{ data: { relation: 'sample.rules/usa' } }, { data: { relation: 'otro.ctx/leido' } }]
    const options = relationOptions(declared, edges)
    expect(options.map(o => o.name)).toEqual(['leido', 'usa', 'usa.lectura'])
    expect(findRelation(options, 'usa')).toMatchObject({ context: 'sample.rules', file: 'kimun/rules.clj', doc: 'A usa B.' })
    expect(findRelation(options, 'us')).toBeUndefined()
    expect(findRelation(options, 'leido')).toEqual({ name: 'leido', relation: 'otro.ctx/leido' })
  })

  it('accepts only kimun/<name>.clj as destination', () => {
    expect(validDestination('kimun/notas.clj')).toBe(true)
    for (const bad of ['kimun/a/b.clj', 'notas.clj', 'kimun/notas.md', '../kimun/x.clj', 'kimun/.clj']) {
      expect(validDestination(bad)).toBe(false)
    }
  })
})
