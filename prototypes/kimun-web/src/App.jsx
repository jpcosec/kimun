import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { useActor } from '@xstate/react'
import { demoNodes } from './demo.js'
import {
  byId,
  describe,
  readMarkdown,
  relativeLink,
  resolveLink,
} from './model.js'
import { createDemoDataSource } from './adapters/demoDataSource.js'
import { bridgeUrlFromSearch, createKimunBridgeDataSource } from './adapters/kimunBridgeDataSource.js'
import { BridgeWorkspace } from './components/BridgeWorkspace.jsx'
import {
  navigationMachine,
  nodeIdFromHash,
} from './state/navigationMachine.js'
import { mountWorkbenches } from './workbench.js'
import { AppShell } from './components/AppShell.jsx'
import { AnchorsWorkbench } from './components/AnchorsWorkbench.jsx'
import { CompositionsWorkbench } from './components/CompositionsWorkbench.jsx'
import { DocumentPane } from './components/DocumentPane.jsx'
import { ExplorerSidebar } from './components/ExplorerSidebar.jsx'
import { GraphPane } from './components/GraphPane.jsx'
import { LinkDialog } from './components/LinkDialog.jsx'

export function App() {
  const config = useMemo(() => {
    try {
      const url = bridgeUrlFromSearch(window.location.search)
      return url === null ? {} : { source: createKimunBridgeDataSource(url) }
    } catch {
      return { error: 'URL del bridge inválida' }
    }
  }, [])
  if (config.error) return <p role="alert">{config.error}</p>
  return config.source ? <BridgeWorkspace source={config.source} /> : <DemoWorkspace />
}

function DemoWorkspace() {
  const [initialNodeId] = useState(() => nodeIdFromHash(window.location.hash) || 'mapa')
  const [snapshot, send] = useActor(navigationMachine, { input: { selectedNodeId: initialNodeId } })
  const {
    selectedNodeId,
    workspaceView,
    documentTab,
    activeAnchorId,
    activeRecipeId,
    sidebarOpen,
    mobileView,
  } = snapshot.context

  const store = useMemo(() => createDemoDataSource({
    storage: globalThis.localStorage,
    locks: globalThis.navigator?.locks,
    cryptoApi: globalThis.crypto,
  }), [])

  const [documents, setDocuments] = useState(null)
  const [blocked, setBlocked] = useState(() => new Set())
  const [notice, setNotice] = useState('')
  const [saving, setSaving] = useState(false)
  const [activeVersion, setActiveVersion] = useState(undefined)
  const [linkOpen, setLinkOpen] = useState(false)

  const documentsRef = useRef(documents)
  const snapshotRef = useRef(snapshot)
  const blockedRef = useRef(blocked)
  const linkOpenRef = useRef(linkOpen)
  const previousNodeRef = useRef(selectedNodeId)
  const searchRef = useRef(undefined)
  const editorRef = useRef(undefined)
  const anchorHostRef = useRef(undefined)
  const compositionHostRef = useRef(undefined)
  const workbenchesRef = useRef(undefined)

  documentsRef.current = documents
  snapshotRef.current = snapshot
  blockedRef.current = blocked
  linkOpenRef.current = linkOpen

  useEffect(() => {
    let active = true
    store.loadWorkspace().then(workspace => {
      if (active) setDocuments(workspace)
    })
    return () => { active = false }
  }, [store])

  const descriptions = useMemo(() => {
    if (!documents) return new Map()
    return new Map(demoNodes.map(node => [
      node.id,
      describe(node, readMarkdown(documents.get(node.id).markdown)),
    ]))
  }, [documents])

  useEffect(() => {
    if (previousNodeRef.current === selectedNodeId) return
    previousNodeRef.current = selectedNodeId
    setActiveVersion(undefined)
    setNotice('')
  }, [selectedNodeId])

  useEffect(() => {
    const target = new URL(window.location.href)
    target.hash = selectedNodeId
    if (target.href !== window.location.href) window.history.replaceState(null, '', target)
  }, [selectedNodeId])

  useEffect(() => {
    function handleHashChange() {
      const nodeId = nodeIdFromHash(window.location.hash)
      if (!nodeId || nodeId === snapshotRef.current.context.selectedNodeId) return
      send({
        type: 'SET_WORKSPACE_VIEW',
        view: snapshotRef.current.context.workspaceView,
        nodeId,
      })
    }
    window.addEventListener('hashchange', handleHashChange)
    return () => window.removeEventListener('hashchange', handleHashChange)
  }, [send])

  function writeDocument(nodeId, markdown) {
    try {
      store.persistDraft(nodeId, markdown)
      setBlocked(previous => {
        if (!previous.has(nodeId)) return previous
        const next = new Set(previous)
        next.delete(nodeId)
        return next
      })
    } catch {
      setBlocked(previous => {
        if (previous.has(nodeId)) return previous
        return new Set(previous).add(nodeId)
      })
    }
  }

  function handleDraftChange(nodeId, markdown) {
    setNotice('')
    writeDocument(nodeId, markdown)
    setDocuments(previous => {
      const current = previous.get(nodeId)
      if (!current || current.markdown === markdown) return previous
      const next = new Map(previous)
      next.set(nodeId, { ...current, markdown })
      return next
    })
  }

  async function saveVersion() {
    if (saving) return
    const id = snapshotRef.current.context.selectedNodeId
    const state = documentsRef.current?.get(id)
    if (!state) return
    const { markdown, versions } = state

    if (markdown === versions[0].markdown) {
      if (blockedRef.current.has(id)) writeDocument(id, markdown)
      setNotice('Versión al día')
      return
    }

    setSaving(true)
    try {
      const updated = await store.commitVersion(id, markdown, versions)
      setDocuments(previous => {
        const current = previous.get(id)
        if (!current) return previous
        const next = new Map(previous)
        next.set(id, { ...current, versions: updated })
        return next
      })
      if (snapshotRef.current.context.selectedNodeId === id) {
        setActiveVersion(updated[0].id)
        setNotice('Versión guardada')
      }
    } catch {
      if (snapshotRef.current.context.selectedNodeId === id) setNotice('No se pudo crear la versión')
    } finally {
      setSaving(false)
    }
  }

  const saveVersionRef = useRef(saveVersion)
  saveVersionRef.current = saveVersion

  useEffect(() => {
    function handleKeyDown(event) {
      if (event.key === 'Escape' && !linkOpenRef.current) {
        send({ type: 'SET_SIDEBAR', open: false })
      }
      if (!(event.ctrlKey || event.metaKey)) return
      if (event.key.toLowerCase() === 'k' && !linkOpenRef.current) {
        event.preventDefault()
        if (window.matchMedia('(max-width: 760px)').matches) send({ type: 'SET_SIDEBAR', open: true })
        searchRef.current?.focus()
      }
      if (event.key.toLowerCase() === 's') {
        event.preventDefault()
        if (snapshotRef.current.context.workspaceView === 'graph') saveVersionRef.current()
      }
    }
    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  }, [send])

  useEffect(() => {
    if (!documents || workbenchesRef.current) return
    workbenchesRef.current = mountWorkbenches({
      getDocuments: () => documentsRef.current,
      editSource: nodeId => send({ type: 'SET_WORKSPACE_VIEW', view: 'graph', nodeId }),
      viewSource: (nodeId, anchorId) => send({ type: 'OPEN_SOURCE_ANCHOR', nodeId, anchorId }),
      viewComposition: (recipeId, anchorId) => send({ type: 'OPEN_COMPOSITION', recipeId, anchorId }),
      onAnchorSelect: anchorId => {
        if (snapshotRef.current.context.activeAnchorId !== anchorId) {
          send({ type: 'SET_ACTIVE_ANCHOR', anchorId })
        }
      },
      onRecipeSelect: recipeId => {
        if (snapshotRef.current.context.activeRecipeId !== recipeId) {
          send({ type: 'SET_ACTIVE_RECIPE', recipeId })
        }
      },
    })
  }, [documents, send])

  useEffect(() => {
    if (workspaceView !== 'anchors' || !documents || !workbenchesRef.current) return
    workbenchesRef.current.renderAnchors(selectedNodeId, activeAnchorId)
  }, [workspaceView, selectedNodeId, activeAnchorId, documents])

  useEffect(() => {
    if (workspaceView !== 'compositions' || !documents || !workbenchesRef.current) return
    workbenchesRef.current.renderCompositions(selectedNodeId, activeRecipeId, activeAnchorId)
  }, [workspaceView, selectedNodeId, activeRecipeId, activeAnchorId, documents])

  const handleExplorerNode = useCallback(nodeId => {
    send({
      type: 'SET_WORKSPACE_VIEW',
      view: snapshotRef.current.context.workspaceView,
      nodeId,
    })
  }, [send])

  const selectedNode = byId.get(selectedNodeId)
  const selectedState = documents?.get(selectedNodeId)
  if (!documents || !selectedState) return null

  const blockedCurrent = blocked.has(selectedNodeId)
  const handleOpenNode = nodeId => send({ type: 'SELECT_NODE', nodeId })

  function handleOpenLink(href) {
    const linked = resolveLink(byId.get(snapshotRef.current.context.selectedNodeId), href)
    if (linked) send({ type: 'SELECT_NODE', nodeId: linked })
  }

  function handleInsertLink(target) {
    const source = byId.get(snapshotRef.current.context.selectedNodeId)
    const title = descriptions.get(target.id)?.title || target.title
    editorRef.current?.insertLink(
      title,
      relativeLink(source, target),
      snapshotRef.current.context.documentTab,
    )
    setLinkOpen(false)
  }

  function handleRestore(markdown) {
    editorRef.current?.load(markdown, true)
    handleDraftChange(snapshotRef.current.context.selectedNodeId, markdown)
    setNotice('Versión cargada como borrador')
    send({ type: 'SET_DOCUMENT_TAB', tab: 'document' })
    requestAnimationFrame(() => document.getElementById('tab-document')?.focus())
  }

  return (
    <AppShell
      workspaceView={workspaceView}
      mobileView={mobileView}
      sidebarOpen={sidebarOpen}
      onToggleSidebar={() => send({ type: 'TOGGLE_SIDEBAR' })}
      onWorkspaceView={view => send({ type: 'SET_WORKSPACE_VIEW', view })}
      onMobileView={view => send({ type: 'SET_MOBILE_VIEW', view })}
      sidebar={(
        <ExplorerSidebar
          descriptions={descriptions}
          selectedNodeId={selectedNodeId}
          onSelectNode={handleExplorerNode}
          inputRef={searchRef}
        />
      )}
      graphPane={(
        <GraphPane
          descriptions={descriptions}
          selectedNodeId={selectedNodeId}
          onOpenNode={handleOpenNode}
        />
      )}
      documentPane={(
        <DocumentPane
          node={selectedNode}
          documentState={selectedState}
          documentTab={documentTab}
          onDocumentTab={tab => send({ type: 'SET_DOCUMENT_TAB', tab })}
          editorRef={editorRef}
          onDraftChange={markdown => handleDraftChange(selectedNodeId, markdown)}
          onOpenLink={handleOpenLink}
          onSave={saveVersion}
          saving={saving}
          blocked={blockedCurrent}
          notice={notice}
          activeVersion={activeVersion}
          onSelectVersion={setActiveVersion}
          onRestore={handleRestore}
          onOpenLinkDialog={() => setLinkOpen(true)}
        />
      )}
      anchorsWorkbench={(
        <AnchorsWorkbench hidden={workspaceView !== 'anchors'} containerRef={anchorHostRef} />
      )}
      compositionsWorkbench={(
        <CompositionsWorkbench hidden={workspaceView !== 'compositions'} containerRef={compositionHostRef} />
      )}
      linkDialog={(
        <LinkDialog
          open={linkOpen}
          descriptions={descriptions}
          selectedNodeId={selectedNodeId}
          onClose={() => setLinkOpen(false)}
          onInsert={handleInsertLink}
        />
      )}
    />
  )
}
