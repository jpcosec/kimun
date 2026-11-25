import { Icon } from './Icon.jsx'

const dateFormat = new Intl.DateTimeFormat('es-CL', { dateStyle: 'medium', timeStyle: 'short' })

export function HistoryPanel({ markdown, versions, activeVersion, onSelectVersion, onRestore }) {
  const shown = versions.find(version => version.id === activeVersion) || versions[0]

  return (
    <div className="history-body">
      <h2>Historial de versiones</h2>
      <p>Versiones guardadas en este navegador.</p>
      <div className="version-list">
        {versions.map((version, index) => (
          <button
            key={version.id}
            type="button"
            className="version-row"
            aria-pressed={version.id === shown.id}
            onClick={() => onSelectVersion(version.id)}
          >
            <Icon name="git-commit-horizontal" />
            <span>
              <strong>Versión {versions.length - index}{index === 0 ? ' · Actual' : ''}</strong>
              <small>{dateFormat.format(new Date(version.date))}</small>
            </span>
            <code>{version.id.slice(0, 8)}</code>
          </button>
        ))}
      </div>
      <div className="version-preview">
        <div className="version-preview-heading">
          <strong>Markdown de la versión</strong>
          <button
            type="button"
            className="restore-button"
            disabled={shown.markdown === markdown}
            onClick={() => onRestore(shown.markdown)}
          >
            Cargar como borrador
          </button>
        </div>
        <pre>{shown.markdown}</pre>
      </div>
    </div>
  )
}
