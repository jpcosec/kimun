import { useCallback, useEffect, useMemo, useState } from 'react'
import { Theme } from '@astryxdesign/core/theme'
import { AppShell } from '@astryxdesign/core/AppShell'
import { Badge } from '@astryxdesign/core/Badge'
import { Button } from '@astryxdesign/core/Button'
import { EmptyState } from '@astryxdesign/core/EmptyState'
import { Icon } from '@astryxdesign/core/Icon'
import { LayerProvider } from '@astryxdesign/core/Layer'
import { HStack, VStack } from '@astryxdesign/core/Layout'
import { SideNav, SideNavHeading, SideNavSection, SideNavItem } from '@astryxdesign/core/SideNav'
import { Text } from '@astryxdesign/core/Text'
import { TopNav } from '@astryxdesign/core/TopNav'
import {
  CodeBracketSquareIcon,
  ShareIcon,
  PencilSquareIcon,
  RectangleStackIcon,
  SunIcon,
  MoonIcon,
} from '@heroicons/react/24/outline'
import { themes, defaultThemeSlug } from './astryx-themes.js'
import { bridgeUrlFromSearch, createKimunClient } from './services/kimunClient.js'
import { IdeWorkspace } from './views/IdeWorkspace.jsx'
import { GraphWorkspace } from './views/GraphWorkspace.jsx'
import { AuthorWorkspace } from './views/AuthorWorkspace.jsx'
import { CatalogWorkspace } from './views/CatalogWorkspace.jsx'

export function App() {
  const [themeSlug, setThemeSlug] = useState(defaultThemeSlug)
  const [colorMode, setColorMode] = useState('light')
  const [view, setView] = useState('ide')
  const [catalogTab, setCatalogTab] = useState('types')
  const [selectedPath, setSelectedPath] = useState(undefined)
  const [highlightRange, setHighlightRange] = useState(null)
  const [initialReplCode, setInitialReplCode] = useState('')

  const [health, setHealth] = useState(null)
  const [files, setFiles] = useState([])
  const [summary, setSummary] = useState(null)
  const [bootError, setBootError] = useState(null)
  const [loading, setLoading] = useState(true)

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
      const list = flist ?? []
      setFiles(list)
      setSelectedPath(prev => {
        if (prev && list.some(f => f.path === prev)) return prev
        const preferred = list.find(f => f.kind === 'clojure') ?? list[0]
        return preferred?.path
      })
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

  function handleOpenIde(path, range = null) {
    if (path) setSelectedPath(path)
    setHighlightRange(range)
    setView('ide')
  }

  function handleOpenAuthor(path) {
    if (path) setSelectedPath(path)
    setView('author')
  }

  function handleSendToRepl(expr) {
    setInitialReplCode(expr)
    setView('ide')
  }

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

  return (
    <Theme theme={themes[themeSlug]} mode={colorMode}>
      <LayerProvider>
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
            startContent={health && (
              <HStack gap={2} vAlign="center">
                <Badge label={health.writable ? 'Escritura activa' : 'Solo lectura'} variant={health.writable ? 'success' : 'neutral'} />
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
        sideNav={(
          <SideNav
            collapsible
            header={(
              <SideNavHeading
                heading="Kernel Workspace"
                subheading={health?.root ? health.root.split('/').pop() : 'Conectando…'}
              />
            )}
          >
            <SideNavSection title="Superficies">
              <SideNavItem
                label="IDE & S-Expr"
                icon={<Icon icon={CodeBracketSquareIcon} size="sm" />}
                isSelected={view === 'ide'}
                onClick={() => setView('ide')}
              />
              <SideNavItem
                label="Grafo BD"
                icon={<Icon icon={ShareIcon} size="sm" />}
                isSelected={view === 'graph'}
                onClick={() => setView('graph')}
              />
              <SideNavItem
                label="Autoría & Bloques"
                icon={<Icon icon={PencilSquareIcon} size="sm" />}
                isSelected={view === 'author'}
                onClick={() => setView('author')}
              />
              <SideNavItem
                label="Tipos, Plugins & Recetas"
                icon={<Icon icon={RectangleStackIcon} size="sm" />}
                isSelected={view === 'catalog'}
                onClick={() => {
                  setCatalogTab('types')
                  setView('catalog')
                }}
              />
            </SideNavSection>
          </SideNav>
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
        ) : view === 'ide' ? (
          <IdeWorkspace
            client={client}
            health={health}
            files={files}
            selectedPath={selectedPath}
            onSelectPath={setSelectedPath}
            highlightRange={highlightRange}
            onHighlightRange={setHighlightRange}
            initialReplCode={initialReplCode}
            onOpenAuthor={handleOpenAuthor}
            onOpenGraph={() => setView('graph')}
          />
        ) : view === 'graph' ? (
          <GraphWorkspace
            client={client}
            onOpenIde={handleOpenIde}
            onOpenAuthor={handleOpenAuthor}
            onSendToRepl={handleSendToRepl}
          />
        ) : view === 'author' ? (
          <AuthorWorkspace
            client={client}
            health={health}
            files={files}
            selectedPath={selectedPath}
            onSelectPath={setSelectedPath}
            onDataChanged={() => refreshAll()}
          />
        ) : (
          <CatalogWorkspace
            client={client}
            initialTab={catalogTab}
            onOpenIde={handleOpenIde}
            onSendToRepl={handleSendToRepl}
          />
        )}
        </AppShell>
      </LayerProvider>
    </Theme>
  )
}
