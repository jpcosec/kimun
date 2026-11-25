import { useMemo } from 'react'
import { highlightClojure, lineRangeText } from '../code/clojureHighlight.js'

export function CodeViewer({
  source = '',
  path,
  start,
  end,
  range,
  label = 'Código Clojure',
  className = '',
}) {
  const lines = useMemo(() => {
    const [from, to] = Array.isArray(range)
      ? range
      : range && typeof range === 'object'
        ? [range.start, range.end]
        : [start, end]
    return highlightClojure(source, from ?? start, to ?? end)
  }, [source, start, end, range])

  const highlighted = lines.filter(line => line.highlighted)
  const rangeLabel = highlighted.length
    ? lineRangeText(highlighted[0].number, highlighted[highlighted.length - 1].number)
    : ''
  const classes = ['code-viewer', className].filter(Boolean).join(' ')

  return (
    <section
      className={classes}
      data-code-viewer
      data-code-path={path}
      aria-label={label + (path ? ' · ' + path : '')}
    >
      <header className="code-viewer-header">
        <span className="code-viewer-title">{label}{path ? ' · ' + path : ''}</span>
        <span className="code-viewer-meta">
          {rangeLabel && <span className="code-viewer-range">{rangeLabel}</span>}
          <span>{lines.length} {lines.length === 1 ? 'línea' : 'líneas'}</span>
        </span>
      </header>
      <ol className="code-lines" role="list" aria-label="Fuente con numeración">
        {lines.map(line => (
          <li
            key={line.number}
            className={'code-line' + (line.highlighted ? ' is-highlighted' : '')}
            data-line={line.number}
            data-highlighted={line.highlighted ? 'true' : undefined}
          >
            <span className="code-line-number" aria-hidden="true">{line.number}</span>
            <code className="code-line-code">
              {line.tokens.length
                ? line.tokens.map((token, index) => (
                  <span
                    key={line.number + ':' + index}
                    className={'code-token code-token--' + token.type}
                  >
                    {token.value}
                  </span>
                ))
                : ' '}
            </code>
          </li>
        ))}
      </ol>
    </section>
  )
}
