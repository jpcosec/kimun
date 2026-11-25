import { describe, expect, it } from 'vitest'
import {
  highlightClojure,
  highlightedLines,
  isLineHighlighted,
  lineNumbers,
  lineRangeText,
  splitSourceLines,
  tokenizeClojure,
  tokenizeClojureLines,
} from '../clojureHighlight.js'

const types = value => tokenizeClojure(value).map(token => token.type)

describe('clojureHighlight', () => {
  it('tokenizes forms, keywords, literals and delimiters', () => {
    expect(tokenizeClojure('(defn ruta-segura? [ruta] {:tipo :guia :ok true :n nil})')).toEqual([
      { type: 'delimiter', value: '(', line: 1, column: 1 },
      { type: 'symbol', value: 'defn', line: 1, column: 2 },
      { type: 'whitespace', value: ' ', line: 1, column: 6 },
      { type: 'symbol', value: 'ruta-segura?', line: 1, column: 7 },
      { type: 'whitespace', value: ' ', line: 1, column: 19 },
      { type: 'delimiter', value: '[', line: 1, column: 20 },
      { type: 'symbol', value: 'ruta', line: 1, column: 21 },
      { type: 'delimiter', value: ']', line: 1, column: 25 },
      { type: 'whitespace', value: ' ', line: 1, column: 26 },
      { type: 'delimiter', value: '{', line: 1, column: 27 },
      { type: 'keyword', value: ':tipo', line: 1, column: 28 },
      { type: 'whitespace', value: ' ', line: 1, column: 33 },
      { type: 'keyword', value: ':guia', line: 1, column: 34 },
      { type: 'whitespace', value: ' ', line: 1, column: 39 },
      { type: 'keyword', value: ':ok', line: 1, column: 40 },
      { type: 'whitespace', value: ' ', line: 1, column: 43 },
      { type: 'literal', value: 'true', line: 1, column: 44 },
      { type: 'whitespace', value: ' ', line: 1, column: 48 },
      { type: 'keyword', value: ':n', line: 1, column: 49 },
      { type: 'whitespace', value: ' ', line: 1, column: 51 },
      { type: 'literal', value: 'nil', line: 1, column: 52 },
      { type: 'delimiter', value: '}', line: 1, column: 55 },
      { type: 'delimiter', value: ')', line: 1, column: 56 },
    ])
  })

  it('recognizes comments, strings, characters, numbers and reader prefixes', () => {
    expect(types('; comentario\n"texto \\"citado\\"" \\newline 42 3/4 -7 #_(ignorado) @valor #\'foo')).toEqual([
      'comment',
      'whitespace',
      'string',
      'whitespace',
      'char',
      'whitespace',
      'number',
      'whitespace',
      'number',
      'whitespace',
      'number',
      'whitespace',
      'prefix',
      'delimiter',
      'symbol',
      'delimiter',
      'whitespace',
      'prefix',
      'symbol',
      'whitespace',
      'prefix',
      'symbol',
    ])
  })

  it('keeps multi-line strings and reports the line where each token starts', () => {
    const source = '(def texto "primera\nsegunda")\n(defn f [] 1)'
    const tokens = tokenizeClojure(source)
    const string = tokens.find(token => token.type === 'string')

    expect(string.value).toBe('"primera\nsegunda"')
    expect(string.line).toBe(1)
    expect(tokens.filter(token => token.type === 'symbol').map(token => token.value)).toEqual(['def', 'texto', 'defn', 'f'])
    expect(tokens.find(token => token.value === 'defn').line).toBe(3)
  })

  it('groups tokens into numbered lines without the trailing empty line', () => {
    const lines = tokenizeClojureLines('(ns demo)\n\n(defn f []\n  :ok)\n')

    expect(lines).toHaveLength(4)
    expect(lines.map(line => line.number)).toEqual([1, 2, 3, 4])
    expect(lines[1].tokens).toEqual([])
    expect(lines[3].tokens.map(token => token.value)).toEqual(['  ', ':ok', ')'])
  })

  it('splits CRLF sources into the same numbered lines', () => {
    expect(splitSourceLines('uno\r\ndos\r\n')).toEqual(['uno', 'dos'])
    expect(tokenizeClojureLines('uno\r\ndos').map(line => line.number)).toEqual([1, 2])
  })

  it('calculates inclusive 1-based highlighted ranges and clamps them', () => {
    expect(highlightedLines(3, 5)).toEqual([3, 4, 5])
    expect(highlightedLines([5, 3])).toEqual([3, 4, 5])
    expect(highlightedLines({ start: 2, end: 3 })).toEqual([2, 3])
    expect(highlightedLines(2, undefined, 4)).toEqual([2])
    expect(highlightedLines(0, 2, 10)).toEqual([1, 2])
    expect(highlightedLines(8, 20, 9)).toEqual([8, 9])
    expect(highlightedLines(20, 30, 9)).toEqual([])
    expect(highlightedLines(undefined, 2)).toEqual([])
  })

  it('marks only the requested code lines and can describe the range', () => {
    const lines = highlightClojure('uno\ndos\ntres\ncuatro', 2, 3)

    expect(lines.map(line => line.highlighted)).toEqual([false, true, true, false])
    expect(isLineHighlighted(2, 2, 3)).toBe(true)
    expect(isLineHighlighted(4, 2, 3)).toBe(false)
    expect(lineRangeText(2, 3)).toBe('Líneas 2–3')
    expect(lineRangeText(4, 4)).toBe('Línea 4')
  })

  it('produces line numbers for the gutter', () => {
    expect(lineNumbers(0)).toEqual([])
    expect(lineNumbers(3)).toEqual([1, 2, 3])
    expect(lineNumbers('2')).toEqual([1, 2])
  })

  it('tokenizes the demo Clojure document in the expected order', () => {
    const source = [
      '(ns kimun.demo',
      '  (:require [clojure.string :as str]))',
      '',
      '(defn ruta-segura? [ruta]',
      '  (not (str/includes? ruta "..")))',
    ].join('\n')
    const lines = tokenizeClojureLines(source)

    expect(lines).toHaveLength(5)
    expect(lines[0].tokens.map(token => token.value)).toEqual(['(', 'ns', ' ', 'kimun.demo'])
    expect(lines[1].tokens.filter(token => token.type === 'keyword').map(token => token.value)).toEqual([':require', ':as'])
    expect(lines[4].tokens.filter(token => token.type === 'string').map(token => token.value)).toEqual(['".."'])
    expect(highlightClojure(source, 4, 5).filter(line => line.highlighted).map(line => line.number)).toEqual([4, 5])
  })
})
