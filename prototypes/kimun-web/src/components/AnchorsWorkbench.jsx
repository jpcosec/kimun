import { anchorBadge, anchorRange } from '../adapters/kimunBridgeDataSource.js'
import { splitSourceLines } from '../code/clojureHighlight.js'
import { CodeViewer } from './CodeViewer.jsx'

export function AnchorsWorkbench({ hidden, containerRef }) {
  return (
    <main
      id="anchor-workbench"
      ref={containerRef}
      className="workbench"
      hidden={hidden}
      aria-labelledby="anchor-heading"
    />
  )
}

const labels = {
  resolved: 'Resuelto',
  anchored: 'Vigente',
  mutated: 'Cambió',
  ambiguous: 'Ambiguo',
  missing: 'Sin coincidencia',
  unsupported: 'Sin soporte',
  unknown: 'Desconocido',
}

function SourceLines({ source, range }) {
  return (
    <div className="source-lines" aria-label="Fuente con numeración">
      {splitSourceLines(source).map((line, index) => {
        const number = index + 1
        const marked = range && number >= range[0] && number <= range[1]
        return (
          <div key={number} className={'source-line' + (marked ? ' is-anchored is-selected' : '')}
            data-line={number} data-highlighted={marked ? 'true' : undefined}>
            <span aria-hidden="true">{number}</span><code>{line || ' '}</code>
          </div>
        )
      })}
    </div>
  )
}

export function BridgeAnchorsWorkbench({ file, anchors, activeIndex, onSelectAnchor }) {
  const anchor = anchors[activeIndex]
  const range = anchorRange(anchor, file)
  return (
    <main className="workbench" aria-labelledby="anchor-heading">
      <header className="workbench-header"><h1 id="anchor-heading">Anchorings</h1></header>
      <div className="workbench-grid anchor-grid">
        <section className="workbench-panel">
          <header className="workbench-panel-header"><h2>Fuente</h2><code>{file.path}</code></header>
          {file.kind === 'clojure'
            ? <CodeViewer source={file.content} path={file.path} range={range} />
            : <SourceLines source={file.content} range={range} />}
        </section>
        <section className="workbench-panel">
          <header className="workbench-panel-header"><h2>Anclajes del documento</h2></header>
          <div className="workbench-panel-content">
            {anchors.length === 0 && <p>Este archivo no tiene anclajes.</p>}
            <div className="workbench-rows">
              {anchors.map((item, index) => {
                const badge = anchorBadge(item)
                return (
                  <button key={item.proposition + ':' + item.role} type="button" className="workbench-row"
                    aria-pressed={index === activeIndex} onClick={() => onSelectAnchor(index)}>
                    <span className="workbench-row-text">
                      <strong>{item.r}</strong><small>{item.kind}</small>
                    </span>
                    <span className="anchor-status" data-status={badge}>{labels[badge] ?? badge}</span>
                  </button>
                )
              })}
            </div>
            {anchor && (
              <section className="capture-card" aria-label="Detalle del anclaje">
                <h3>Localizador</h3>
                <pre className="workbench-code">{JSON.stringify(anchor.anchor?.locator ?? null, null, 2)}</pre>
                {anchor['declared-at'] && <p className="workbench-note">
                  {anchor['declared-at'].file}:{anchor['declared-at'].line}
                </p>}
              </section>
            )}
          </div>
        </section>
      </div>
    </main>
  )
}
