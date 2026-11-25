import { expect, it } from 'vitest'
import { findMatchingAnchorIndex, normalizePreviews } from '../blockProvenance.js'

const first = { path: 'guide.md', kind: 'section', locator: ['Guide', 'First'], status: 'resolved', lines: [2, 5] }
const second = { path: 'guide.md', kind: 'block', locator: [['Guide', 'Second'], { type: 'paragraph', n: 1 }], status: 'resolved', lines: [7, 8] }

it('preserves ordered block IDs even when two blocks share an origin', () => {
  const blocks = [
    { id: 'first', text: 'First\n', origin: first },
    { id: 'second', text: 'Second\n', origin: second },
    { id: 'repeat', text: 'First\n', origin: first },
    { id: 'synthetic', text: 'Synthetic\n', origin: null },
  ]
  const text = blocks.map(block => block.text).join('')
  expect(normalizePreviews([{ path: 'out.md', text, bytes: text.length, blocks }])).toEqual([
    { path: 'out.md', text, blocks },
  ])
})

it('preserves the full string recipe when blocks are omitted', () => {
  expect(normalizePreviews([{ path: 'plain.md', text: 'Plain\n' }])).toEqual([
    { path: 'plain.md', text: 'Plain\n', blocks: [] },
  ])
})

it('matches the exact path, kind and nested locator rather than the first anchor on the file', () => {
  const anchors = [
    { kind: first.kind, anchor: { path: first.path, locator: first.locator } },
    { kind: second.kind, anchor: { path: 'other.md', locator: second.locator } },
    { kind: second.kind, anchor: { path: './' + second.path, locator: [second.locator[0], { n: 1, type: 'paragraph' }] } },
  ]
  expect(findMatchingAnchorIndex(anchors, first)).toBe(0)
  expect(findMatchingAnchorIndex(anchors, second)).toBe(2)
  expect(findMatchingAnchorIndex(anchors, { ...second, kind: 'span' })).toBe(-1)
  expect(findMatchingAnchorIndex(anchors, null)).toBe(-1)
})
