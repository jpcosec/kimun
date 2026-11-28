import { describe, expect, it } from 'vitest'
import {
  codeHighlightLines,
  filterFiles,
  groupByFolder,
  propositionsOf,
  resolveDocLink,
  anchorTargets,
  rowRef,
  supportedNodes,
  unplacedAnchors,
  worstStatus,
} from '../documentModel.js'

const files = [
  { path: 'README.md', kind: 'markdown' },
  { path: 'docs/guia.md', kind: 'markdown' },
  { path: 'docs/v2/00-nucleo.md', kind: 'markdown' },
  { path: 'kimun/rules.clj', kind: 'clojure' },
  { path: 'docs/notas.txt', kind: 'text' },
]

describe('document browser', () => {
  it('filters by every word of the path and by kind, and groups by folder', () => {
    expect(filterFiles(files, 'DOCS md').map(f => f.path)).toEqual(['docs/guia.md', 'docs/v2/00-nucleo.md'])
    expect(filterFiles(files, '', 'code').map(f => f.path)).toEqual(['kimun/rules.clj', 'docs/notas.txt'])
    expect(groupByFolder(filterFiles(files, '', 'markdown')).map(g => [g.folder, g.files.map(f => f.path)]))
      .toEqual([['', ['README.md']], ['docs', ['docs/guia.md']], ['docs/v2', ['docs/v2/00-nucleo.md']]])
  })
})

describe('document marking', () => {
  const para = {
    proposition: 'p1', role: 'b', r: 'sample.rules/anchors', status: 'resolved',
    ref: 'at:docs/guia.md#[["Guía"] {:type :paragraph, :n 1}]',
    anchor: { path: 'docs/guia.md', locator: [['Guía'], { type: 'paragraph', n: 1 }] },
    other: { term: 'intro_p1' }, 'other-ref': 'intro_p1',
  }
  const broken = { ...para, proposition: 'p2', status: 'unresolved', ref: 'at:docs/guia.md#[["Guía"] {:type :paragraph, :n 9}]' }

  it('takes the status of the worst anchor of a span', () => {
    expect(worstStatus([para])).toBe('resolved')
    expect(worstStatus([para, { ...para, status: 'mutated' }])).toBe('changed')
    expect(worstStatus([{ ...para, status: 'mutated' }, broken])).toBe('missing')
    expect(worstStatus([])).toBeNull()
  })

  it('prefers the canonical ref of the backend and orders each proposition by role', () => {
    expect(rowRef({ ...para, ref: 'at:x#[{:k :v}]' })).toBe('at:x#[{:k :v}]')
    expect(rowRef({ ...para, ref: undefined })).toBe('at:docs/guia.md#[["Guía"] {:type :paragraph, :n 1}]')
    const literal = { ...para, proposition: 'p3', role: 'a', other: 42, 'other-ref': null, how: 'declared', by: 'jp' }
    expect(propositionsOf([para, para, literal])).toEqual([
      { id: 'p1', relation: 'sample.rules/anchors', how: null, by: null, a: { ref: 'intro_p1' }, b: { ref: para.ref } },
      { id: 'p3', relation: 'sample.rules/anchors', how: 'declared', by: 'jp', a: { ref: para.ref }, b: { label: '42' } },
    ])
  })

  it('lists the anchors no block carries', () => {
    const doc = { blocks: [{ anchors: [] }, { anchors: [para] }], anchors: [para, broken] }
    expect(unplacedAnchors(doc).map(r => r.proposition)).toEqual(['p2'])
  })

  it('highlights the lines of the code anchors that resolve', () => {
    const file = { kind: 'clojure', line_count: 10 }
    expect(codeHighlightLines([{ status: 'resolved', lines: [3, 6] }, broken, { status: 'resolved', lines: [5, 7] }], file))
      .toEqual([4, 5, 6, 7])
  })
})

describe('links of a rendered document', () => {
  it('resolves relative links inside the project and leaves the rest alone', () => {
    expect(resolveDocLink('docs/v2/00-nucleo.md', '05-estado.md#decisiones')).toBe('docs/v2/05-estado.md')
    expect(resolveDocLink('docs/v2/00-nucleo.md', '../faq.md')).toBe('docs/faq.md')
    expect(resolveDocLink('docs/v2/00-nucleo.md', '/README.md')).toBe('README.md')
    expect(resolveDocLink('README.md', '../fuera.md')).toBeNull()
    expect(resolveDocLink('README.md', 'https://example.com/a.md')).toBeNull()
    expect(resolveDocLink('README.md', '#seccion')).toBeNull()
  })
})

describe('re-anchoring', () => {
  it('offers every block of the document as an at: reference and names the nodes a row supports', () => {
    const doc = {
      path: 'docs/a.md',
      blocks: [
        { kind: 'heading', title: 'Doc', locator: [['Doc']], content: '# Doc' },
        { kind: 'paragraph', title: 'paragraph #1', locator: [['Doc'], { type: 'paragraph', n: 1 }], content: 'Uno\ny dos.' },
        { kind: 'frontmatter', locator: [], content: '---' },
      ],
    }
    expect(anchorTargets(doc)).toEqual([
      { at: 'at:docs/a.md#[["Doc"]]', label: 'Doc: # Doc' },
      { at: 'at:docs/a.md#[["Doc"] {:type :paragraph, :n 1}]', label: 'paragraph #1: Uno y dos.' },
    ])
    expect(supportedNodes([{ 'other-ref': 'X' }, { 'other-ref': null }, { 'other-ref': 'X' }, { 'other-ref': 'Y' }])).toEqual(['X', 'Y'])
  })
})
