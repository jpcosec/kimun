import { useEffect, useState } from 'react'
import { anchorRange } from '../adapters/kimunBridgeDataSource.js'
import { BridgeAnchorsWorkbench } from './AnchorsWorkbench.jsx'
import { findMatchingAnchorIndex, normalizePreviews } from '../projections/blockProvenance.js'
import { BridgeCompositionsWorkbench } from './CompositionsWorkbench.jsx'
import { BridgeDocumentPane } from './DocumentPane.jsx'
import { ExplorerSidebar } from './ExplorerSidebar.jsx'
import { Icon } from './Icon.jsx'

const descriptions = new Map()

function useRequest(load, deps) {
  const [result, setResult] = useState({})
  useEffect(() => {
    const controller = new AbortController()
    if (load) {
      load(controller.signal).then(
        data => { if (!controller.signal.aborted) setResult({ data }) },
        error => { if (!controller.signal.aborted) setResult({ error: error.message }) },
      )
    }
    return () => controller.abort()
  }, deps)
  return result
}

function BridgeFile({ path, source, view, origin }) {
  const file = useRequest(signal => source.readFile(path, signal), [source, path])
  if (file.error) return <p className="workbench" role="alert">{file.error}</p>
  if (!file.data) return <p className="workbench" role="status">Abriendo archivo…</p>
  return view === 'document'
    ? <BridgeDocumentPane file={file.data} />
    : <BridgeAnchorView file={file.data} source={source} origin={origin} />
}

function BridgeAnchorView({ file, source, origin }) {
  const [selected, setSelected] = useState(undefined)
  const anchors = useRequest(signal => source.listAnchors(file.path, { signal }), [source, file.path])
  if (anchors.error) return <p className="workbench" role="alert">{anchors.error}</p>
  if (!anchors.data) return <p className="workbench" role="status">Resolviendo anclajes…</p>
  const originIndex = findMatchingAnchorIndex(anchors.data, origin)
  // A recipe can declare an inline anchor without using it in a proposition.
  const rows = !origin ? anchors.data
    : originIndex >= 0 ? anchors.data.map((anchor, index) =>
      index === originIndex ? { ...anchor, status: origin.status, lines: origin.lines } : anchor)
    : [...anchors.data, {
      ...origin, anchor: origin, proposition: 'composition-origin', role: 'recipe', r: 'Origen de la composición',
    }]
  const firstResolved = rows.findIndex(anchor => anchorRange(anchor, file))
  const initialIndex = origin
    ? (originIndex >= 0 ? originIndex : rows.length - 1)
    : Math.max(0, firstResolved)
  return (
    <BridgeAnchorsWorkbench file={file} anchors={rows}
      activeIndex={selected ?? initialIndex} onSelectAnchor={setSelected} />
  )
}

function BridgeCompositions({ source, onOpenOrigin }) {
  const preview = useRequest(signal => source.listPreviews({ signal }), [source])
  if (preview.error) return <p className="workbench" role="alert">{preview.error}</p>
  if (!preview.data) return <p className="workbench" role="status">Preparando vistas previas…</p>
  return <BridgeCompositionsWorkbench recipes={normalizePreviews(preview.data)} onOpenOrigin={onOpenOrigin} />
}

export function BridgeWorkspace({ source }) {
  const [selected, setSelected] = useState(undefined)
  const [origin, setOrigin] = useState(undefined)
  const [view, setView] = useState('document')
  const [sidebarOpen, setSidebarOpen] = useState(false)
  const files = useRequest(signal => source.listFiles(signal), [source])

  function selectFile(path) {
    setSelected(path)
    setSidebarOpen(false)
    setOrigin(undefined)
  }

  function openOrigin(nextOrigin) {
    selectFile(nextOrigin.path)
    setOrigin(nextOrigin)
    setView('anchors')
  }

  return (
    <div className={'shell' + (sidebarOpen ? ' sidebar-open' : '')} data-workspace-view={view}>
      <ExplorerSidebar files={files.data ?? []} descriptions={descriptions}
        selectedNodeId={selected} onSelectNode={selectFile} />
      <header className="topbar">
        <div className="breadcrumbs">
          <button id="open-sidebar" type="button" className="icon-button" aria-label="Mostrar explorador"
            aria-expanded={sidebarOpen} onClick={() => setSidebarOpen(open => !open)}>
            <Icon name="menu" />
          </button>
          <span className="breadcrumb-base">Proyecto Kimun</span>
        </div>
        <nav className="workspace-nav" aria-label="Vistas de Kimun">
          <button type="button" aria-current={view === 'document' ? 'page' : undefined}
            onClick={() => setView('document')}>Documento</button>
          <button type="button" aria-current={view === 'anchors' ? 'page' : undefined}
            onClick={() => setView('anchors')}>Anchorings</button>
          <button type="button" aria-current={view === 'compositions' ? 'page' : undefined}
            onClick={() => setView('compositions')}>Composiciones</button>
        </nav>
        <div className="topbar-right"><span className="local-label">Solo lectura</span></div>
      </header>
      {view === 'compositions' ? <BridgeCompositions source={source} onOpenOrigin={openOrigin} />
        : files.error ? <p className="workbench" role="alert">{files.error}</p>
        : !files.data ? <p className="workbench" role="status">Cargando archivos…</p>
        : selected ? <BridgeFile key={selected} path={selected} source={source} view={view} origin={origin} />
        : <p className="workbench">Selecciona un archivo del explorador.</p>}
    </div>
  )
}
