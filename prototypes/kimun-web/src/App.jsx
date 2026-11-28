import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Theme } from '@astryxdesign/core/theme'
import { AppShell } from '@astryxdesign/core/AppShell'
import { Badge } from '@astryxdesign/core/Badge'
import { Button } from '@astryxdesign/core/Button'
import { Dialog, DialogHeader } from '@astryxdesign/core/Dialog'
import { DropdownMenu } from '@astryxdesign/core/DropdownMenu'
import { EmptyState } from '@astryxdesign/core/EmptyState'
import { Icon } from '@astryxdesign/core/Icon'
import { Kbd } from '@astryxdesign/core/Kbd'
import { LayerProvider } from '@astryxdesign/core/Layer'
import { HStack, VStack } from '@astryxdesign/core/Layout'
import { Text } from '@astryxdesign/core/Text'
import { TopNav } from '@astryxdesign/core/TopNav'
import { MagnifyingGlassIcon, SunIcon, MoonIcon } from '@heroicons/react/24/outline'
import { themes, defaultThemeSlug } from './astryx-themes.js'
import { bridgeUrlFromSearch, createKimunClient } from './services/kimunClient.js'
import { RefLink } from './components/RefLink.jsx'
import { ShellContext } from './shell/ShellContext.js'
import { VIEWS, findView, viewFor } from './shell/viewRegistry.jsx'
import { PanelLayout } from './shell/PanelLayout.jsx'
import { Palette } from './shell/Palette.jsx'
import { refKind } from './shell/refs.js'
import { closePanel, openPanel, parseRoute, serializeRoute, setActivePanel } from './shell/route.js'

const DEFAULT_ROUTE = { panels: [{ view: 'ide', ref: '' }], active: 0 }

// The route of `hash` restricted to registered views; the default IDE panel
// when nothing valid is left.
function routeFromHash(hash) {
  const parsed = parseRoute(hash)
  const panels = parsed.panels.filter(p => findView(p.view))
  if (!panels.length) return DEFAULT_ROUTE
  return { panels, active: Math.min(parsed.active, panels.length - 1) }
}

function useHashRoute() {
  const [route, setRoute] = useState(() => routeFromHash(window.location.hash))
  const routeRef = useRef(route)
  routeRef.current = route

  useEffect(() => {
    const canonical = serializeRoute(routeRef.current)
    if (window.location.hash !== canonical) window.history.replaceState(null, '', canonical)
    const restore = () => {
      const next = routeFromHash(window.location.hash)
      routeRef.current = next
      setRoute(next)
    }
    window.addEventListener('popstate', restore)
    window.addEventListener('hashchange', restore)
    return () => {
      window.removeEventListener('popstate', restore)
      window.removeEventListener('hashchange', restore)
    }
  }, [])

  // A new history entry for opening, closing or replacing panels; a change of
  // the active panel alone replaces the entry.
  const navigate = useCallback((next, { replace = false } = {}) => {
    const hash = serializeRoute(next)
    routeRef.current = next
    setRoute(next)
    if (hash === window.location.hash) return
    if (replace) window.history.replaceState(null, '', hash)
    else window.history.pushState(null, '', hash)
  }, [])

  return { route, routeRef, navigate }
}

export function App() {
  const [themeSlug, setThemeSlug] = useState(defaultThemeSlug)
  const [colorMode, setColorMode] = useState('light')
  const [replInbox, setReplInbox] = useState(null)
  const [paletteOpen, setPaletteOpen] = useState(false)
  const [modal, setModal] = useState(null)

  const [health, setHealth] = useState(null)
  const [files, setFiles] = useState([])
  const [summary, setSummary] = useState(null)
  const [bootError, setBootError] = useState(null)
  const [loading, setLoading] = useState(true)

  const { route, routeRef, navigate } = useHashRoute()

  const clientConfig = useMemo(() => {
    try {
      const baseUrl = bridgeUrlFromSearch(window.location.search)
      return { client: createKimunClient(baseUrl) }
    } catch (err) {
      return { error: err.message }
    }
  }, [])

  const client = clientConfig.client

  const refreshAll = useCallback((signal) => {
    if (!client) return Promise.resolve()
    setLoading(true)
    setBootError(null)
    return Promise.all([
      client.health(signal),
      client.listFiles(signal),
      client.evalSexpr('(summary)', { signal }).catch(() => null),
    ]).then(([h, flist, sumEnv]) => {
      if (signal?.aborted) return
      setHealth(h)
      setFiles(flist ?? [])
      if (sumEnv?.value) setSummary(sumEnv.value)
      setLoading(false)
    }).catch(err => {
      if (!signal?.aborted) {
        setBootError(err.message)
        setLoading(false)
      }
    })
  }, [client])

  useEffect(() => {
    const controller = new AbortController()
    refreshAll(controller.signal)
    return () => controller.abort()
  }, [refreshAll])

  useEffect(() => {
    function onKey(e) {
      if ((e.metaKey || e.ctrlKey) && !e.altKey && e.key.toLowerCase() === 'k') {
        e.preventDefault()
        setPaletteOpen(open => !open)
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [])

  // `open` bound to panel `index`: 'here' replaces that panel, 'side' adds one
  // after it, 'modal' shows the view over the panels. A null view id means
  // the reference's natural view.
  const makeOpen = useCallback(index => (viewId, ref, { where = 'here' } = {}) => {
    const target = ref ?? ''
    const view = viewFor(viewId, target)
    if (where === 'modal') {
      setModal({ view: view.id, ref: target })
      return
    }
    navigate(openPanel(setActivePanel(routeRef.current, index), view.id, target, where))
  }, [navigate, routeRef])

  const openActive = useCallback(
    (viewId, ref, opts) => makeOpen(routeRef.current.active)(viewId, ref, opts),
    [makeOpen, routeRef],
  )

  // Inside the modal, 'here' and 'modal' replace the modal's view and 'side'
  // moves it to a new panel.
  const modalOpen = useCallback((viewId, ref, { where = 'here' } = {}) => {
    const target = ref ?? ''
    const view = viewFor(viewId, target)
    if (where === 'side') {
      setModal(null)
      navigate(openPanel(routeRef.current, view.id, target, 'side'))
    } else {
      setModal({ view: view.id, ref: target })
    }
  }, [navigate, routeRef])

  const sendToRepl = useCallback(code => {
    setReplInbox({ code, seq: Date.now() })
    const current = routeRef.current
    const ide = current.panels.findIndex(p => p.view === 'ide')
    if (ide >= 0) navigate(setActivePanel(current, ide), { replace: true })
    else navigate(openPanel(current, 'ide', '', 'here'))
  }, [navigate, routeRef])

  const shell = useMemo(() => ({
    client,
    health,
    files,
    refresh: () => refreshAll(),
    replInbox,
    sendToRepl,
    open: openActive,
  }), [client, health, files, refreshAll, replInbox, sendToRepl, openActive])

  // The views menu opens a view in the active panel, on the active reference
  // when the view accepts it and on none otherwise.
  const activePanel = route.panels[route.active]
  const viewMenuItems = VIEWS.map(view => {
    const keep = Boolean(activePanel?.ref) && view.accepts(refKind(activePanel.ref))
    return {
      id: view.id,
      label: view.title,
      isDisabled: !keep && !view.accepts(null),
      onClick: () => navigate(openPanel(routeRef.current, view.id, keep ? activePanel.ref : '', 'here')),
    }
  })

  if (clientConfig.error) {
    return (
      <Theme theme={themes[themeSlug]} mode={colorMode}>
        <LayerProvider>
          <AppShell height="fill" contentPadding={6}>
            <EmptyState title="Configuración inválida del bridge" description={clientConfig.error} />
          </AppShell>
        </LayerProvider>
      </Theme>
    )
  }

  const modalView = modal && findView(modal.view)
  const ModalComponent = modalView?.Component
  const closeModal = isOpen => { if (!isOpen) setModal(null) }

  return (
    <Theme theme={themes[themeSlug]} mode={colorMode}>
      <LayerProvider>
        <ShellContext.Provider value={shell}>
          <AppShell
            height="fill"
            variant="surface"
            contentPadding={0}
            topNav={(
              <TopNav
                label="Navegación superior de Kimun"
                heading={(
                  <HStack gap={2} vAlign="center">
                    <img src="/kimun.svg" alt="" width="24" height="24" />
                    <Text weight="bold">kimun.</Text>
                  </HStack>
                )}
                startContent={(
                  <HStack gap={2} vAlign="center">
                    <Button
                      label="Buscar"
                      size="sm"
                      variant="secondary"
                      icon={<Icon icon={MagnifyingGlassIcon} size="sm" />}
                      endContent={<Kbd keys="mod+K" />}
                      onClick={() => setPaletteOpen(true)}
                    />
                    <DropdownMenu
                      button={{ label: 'Vistas', size: 'sm', variant: 'ghost' }}
                      hasChevron
                      items={viewMenuItems}
                    />
                    {health && (
                      <Badge label={health.writable ? 'Escritura activa' : 'Solo lectura'} variant={health.writable ? 'success' : 'neutral'} />
                    )}
                    {summary && (
                      <Badge
                        label={`${summary.propositions ?? 0} props · ${summary.types ?? 0} tipos · ${summary.plugins ?? 0} plugins`}
                        variant="info"
                      />
                    )}
                  </HStack>
                )}
                endContent={(
                  <HStack gap={2} vAlign="center">
                    <Button
                      label={themeSlug === 'neutral' ? 'Tema: Neutral' : 'Tema: Stone'}
                      size="sm"
                      variant="ghost"
                      onClick={() => setThemeSlug(s => (s === 'neutral' ? 'stone' : 'neutral'))}
                    />
                    <Button
                      label={colorMode === 'light' ? 'Modo oscuro' : 'Modo claro'}
                      isIconOnly
                      size="sm"
                      variant="ghost"
                      icon={<Icon icon={colorMode === 'light' ? MoonIcon : SunIcon} size="sm" />}
                      onClick={() => setColorMode(m => (m === 'light' ? 'dark' : 'light'))}
                    />
                  </HStack>
                )}
              />
            )}
          >
            {bootError ? (
              <VStack padding={6} gap={3}>
                <EmptyState
                  title="No se pudo conectar al bridge de Kimun"
                  description={`${bootError}. Inicia \`python3 prototypes/kimun-web/bridge/server.py --root .\` y reintenta.`}
                  actions={<Button label="Reintentar conexión" variant="primary" onClick={() => refreshAll()} />}
                />
              </VStack>
            ) : loading && !health ? (
              <VStack padding={6}>
                <Text color="secondary">Conectando con Kimun MCP y Kernel REPL…</Text>
              </VStack>
            ) : (
              <PanelLayout
                route={route}
                views={VIEWS}
                makeOpen={makeOpen}
                onActivate={index => navigate(setActivePanel(routeRef.current, index), { replace: true })}
                onClose={index => navigate(closePanel(routeRef.current, index))}
              />
            )}
          </AppShell>

          <Palette
            isOpen={paletteOpen}
            onOpenChange={setPaletteOpen}
            client={client}
            files={files}
            onPick={(ref, where) => openActive(null, ref, { where })}
          />

          {modalView && (
            <Dialog isOpen onOpenChange={closeModal} width="min(1200px, 92vw)" purpose="info" padding={0}>
              <DialogHeader title={modalView.title} onOpenChange={closeModal} />
              <div className="kimun-modal-body" data-testid="kimun-modal">
                {modal.ref && (
                  <div className="kimun-panel-header">
                    <RefLink refId={modal.ref} open={modalOpen} hasActions={false} />
                  </div>
                )}
                <ModalComponent ref={modal.ref} open={modalOpen} />
              </div>
            </Dialog>
          )}
        </ShellContext.Provider>
      </LayerProvider>
    </Theme>
  )
}
