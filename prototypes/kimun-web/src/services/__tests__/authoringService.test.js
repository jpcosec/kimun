import { describe, expect, it } from 'vitest'
import {
  buildTypeOfForm,
  formatAnchorTitle,
  formatLocator,
  insertBlockAfter,
  moveBlock,
  removeBlock,
  toClojureExpr,
  updateBlockContent,
} from '../authoringService.js'

describe('authoringService', () => {
  it('serializes JS values into valid Clojure expressions', () => {
    expect(toClojureExpr(null)).toBe('nil')
    expect(toClojureExpr(true)).toBe('true')
    expect(toClojureExpr(false)).toBe('false')
    expect(toClojureExpr(12)).toBe('12')
    expect(toClojureExpr('a "b"\nc\\d')).toBe('"a \\"b\\"\\nc\\\\d"')
    expect(toClojureExpr([['Intro', 1], { type: 'paragraph', n: 2 }])).toBe(
      '[["Intro" 1] {:type :paragraph :n 2}]',
    )
    expect(toClojureExpr({ type: ':heading', n: 1 })).toBe('{:type :heading :n 1}')
  })

  it('formats Clojure, Markdown and empty locators cleanly', () => {
    expect(formatLocator([])).toBe('Archivo completo')
    expect(formatLocator([{ ns: 'kimun.core' }])).toBe('ns kimun.core')
    expect(formatLocator([{ defn: 'open' }])).toBe('defn open')
    expect(formatLocator([{ def: 'registry' }])).toBe('def registry')
    expect(formatLocator([{ docstring: 'open' }])).toBe('docstring open')
    expect(formatLocator([{ 'ns-docstring': 'kimun.core' }])).toBe('ns-docstring kimun.core')
    expect(formatLocator([[['Intro', 1], ['Blocks', 2]]])).toBe('Sección: Intro (1) › Blocks (2)')
    expect(formatLocator([[], { type: 'paragraph', n: 1 }])).toBe('Inicio (antes de títulos) · paragraph #1')
    expect(formatLocator([[['Intro', 1]], { type: 'paragraph', n: 1 }, [0, 25]])).toBe(
      'Intro (1) · paragraph #1 [0..25]',
    )
    expect(formatAnchorTitle({
      r: 'about',
      kind: 'defn',
      anchor: { locator: [{ defn: 'eval!' }] },
      other: { term: 'repl' },
    })).toBe('about · defn (defn eval!) → repl')
  })

  it('builds (type-of (at ...)) forms for files, blocks, symbols and docstrings', () => {
    expect(buildTypeOfForm('docs/guia.md', null, 'guide')).toBe('(type-of (at "docs/guia.md") guide)')
    expect(buildTypeOfForm('docs/guia.md', {
      locator: [[['Intro', 1]], { type: 'paragraph', n: 2 }],
    }, 'claim')).toBe('(type-of (at "docs/guia.md" [["Intro" 1]] {:type :paragraph :n 2}) claim)')

    const cljBlock = {
      locator: [{ defn: 'save-document!' }],
      'docstring-locator': [{ docstring: 'save-document!' }],
    }
    expect(buildTypeOfForm('src/a.cljc', cljBlock, 'pure-fn')).toBe(
      '(type-of (at "src/a.cljc" {:defn "save-document!"}) pure-fn)',
    )
    expect(buildTypeOfForm('src/a.cljc', cljBlock, 'contract-doc', { targetDocstring: true })).toBe(
      '(type-of (at "src/a.cljc" {:docstring "save-document!"}) contract-doc)',
    )
    expect(buildTypeOfForm('src/a.cljc', {
      locator: [{ ns: 'a' }],
      docstringLocator: [{ 'ns-docstring': 'a' }],
    }, 'module-doc', { targetDocstring: true })).toBe(
      '(type-of (at "src/a.cljc" {:ns-docstring "a"}) module-doc)',
    )

    expect(() => buildTypeOfForm('docs/a.md', null, '')).toThrow('nombre de tipo')
    expect(() => buildTypeOfForm('docs/a.md', null, 'bad type')).toThrow('nombre de tipo')
  })

  it('updates, inserts, moves and removes blocks immutably', () => {
    const initial = [
      { id: 'b1', content: 'uno' },
      { id: 'b2', content: 'dos' },
    ]
    const updated = updateBlockContent(initial, 'b2', 'DOS')
    expect(updated.map(b => b.content)).toEqual(['uno', 'DOS'])
    expect(initial[1].content).toBe('dos')

    const inserted = insertBlockAfter(updated, 'b1', { id: 'b1.5', content: 'medio' })
    expect(inserted.map(b => b.id)).toEqual(['b1', 'b1.5', 'b2'])
    expect(insertBlockAfter(initial, 'missing', { id: 'b3', content: 'fin' }).map(b => b.id)).toEqual([
      'b1',
      'b2',
      'b3',
    ])

    expect(moveBlock(inserted, 'b2', -1).map(b => b.id)).toEqual(['b1', 'b2', 'b1.5'])
    expect(moveBlock(inserted, 'b1', -1)).toBe(inserted)
    expect(moveBlock(inserted, 'missing', 1)).toBe(inserted)
    expect(removeBlock(inserted, 'b1.5').map(b => b.id)).toEqual(['b1', 'b2'])
  })
})
