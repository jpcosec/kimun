import { useEffect, useState } from 'react'
import { anchorRange } from '../adapters/kimunBridgeDataSource.js'
import { BridgeAnchorsWorkbench } from './AnchorsWorkbench.jsx'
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

function BridgeFile({ path, source, view }) {
  const file = useRequest(signal => source.readFile(path, signal), [source, path])
  if (file.error) return <p className="workbench" role="alert">{file.error}</p>
  if (!file.data) return <p className="workbench" role="status">Abriendo archivo…</p>
  return view === 'document'
    ? <BridgeDocumentPane file={file.data} />
    : <BridgeAnchorView file={file.data} source={source} />
}

function BridgeAnchorView({ file, source }) {
  const [selected, setSelected] = useState(undefined)
  const anchors = useRequest(signal => source.listAnchors(file.path, { signal }), [source, file.path])
  if (anchors.error) return <p className="workbench" role="alert">{anchors.error}</p>
  if (!anchors.data) return <p className="workbench" role="status">Resolviendo anclajes…</p>
  const firstResolved = anchors.data.findIndex(anchor => anchorRange(anchor, file))
  return (
    <BridgeAnchorsWorkbench file={file} anchors={anchors.data}
      activeIndex={selected ?? Math.max(0, firstResolved)} onSelectAnchor={setSelected} />
  )
}

export function BridgeWorkspace({ source }) {
  const [selected, setSelected] = useState(undefined)
  const [view, setView] = useState('document')
  const [sidebarOpen, setSidebarOpen] = useState(false)
  const files = useRequest(signal => source.listFiles(signal), [source])

  function selectFile(path) {
    setSelected(path)
    setSidebarOpen(false)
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
        </nav>
        <div className="topbar-right"><span className="local-label">Solo lectura</span></div>
      </header>
      {files.error ? <p className="workbench" role="alert">{files.error}</p>
        : !files.data ? <p className="workbench" role="status">Cargando archivos…</p>
        : selected ? <BridgeFile key={selected} path={selected} source={source} view={view} />
        : <p className="workbench">Selecciona un archivo del explorador.</p>}
    </div>
  )
}
