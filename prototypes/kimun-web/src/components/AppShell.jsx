import { Icon } from './Icon.jsx'

const workspaceTabs = [
  { id: 'graph', label: 'Grafo', glyph: 'network' },
  { id: 'anchors', label: 'Anchorings', glyph: 'anchor' },
  { id: 'compositions', label: 'Composiciones', glyph: 'layers' },
]

export function AppShell({
  workspaceView,
  mobileView,
  sidebarOpen,
  onToggleSidebar,
  onWorkspaceView,
  onMobileView,
  sidebar,
  graphPane,
  documentPane,
  anchorsWorkbench,
  compositionsWorkbench,
  linkDialog,
}) {
  return (
    <>
      <div
        className={'shell' + (sidebarOpen ? ' sidebar-open' : '')}
        data-workspace-view={workspaceView}
        data-mobile-view={mobileView}
      >
        {sidebar}
        <header className="topbar">
          <div className="breadcrumbs">
            <button
              type="button"
              className="icon-button"
              aria-label="Mostrar explorador"
              title="Mostrar explorador"
              id="open-sidebar"
              aria-expanded={sidebarOpen}
              onClick={onToggleSidebar}
            >
              <Icon name="menu" />
            </button>
            <span className="breadcrumb-base">Espacio de demo</span>
          </div>
          <nav className="workspace-nav" aria-label="Vistas de Kimun">
            {workspaceTabs.map(tab => (
              <button
                key={tab.id}
                type="button"
                data-workspace-tab={tab.id}
                aria-current={workspaceView === tab.id ? 'page' : undefined}
                onClick={() => onWorkspaceView(tab.id)}
              >
                <Icon name={tab.glyph} /><span>{tab.label}</span>
              </button>
            ))}
          </nav>
          <div className="topbar-right"><span className="local-label"><span></span>Datos de demo</span></div>
        </header>
        <div className="mobile-switch" aria-label="Vista principal">
          <button
            type="button"
            id="mobile-graph"
            aria-pressed={mobileView === 'graph'}
            onClick={() => onMobileView('graph')}
          >
            <Icon name="network" /> Grafo
          </button>
          <button
            type="button"
            id="mobile-document"
            aria-pressed={mobileView === 'document'}
            onClick={() => onMobileView('document')}
          >
            <Icon name="file-text" /> Editor
          </button>
        </div>
        <main className="workspace-main" hidden={workspaceView !== 'graph'}>
          {graphPane}
          {documentPane}
        </main>
        {anchorsWorkbench}
        {compositionsWorkbench}
      </div>
      {linkDialog}
    </>
  )
}
