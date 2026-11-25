import { assign, setup } from 'xstate'
import { demoNodes } from '../demo.js'

export const WORKSPACE_VIEWS = ['graph', 'anchors', 'compositions']
export const DOCUMENT_TABS = ['document', 'markdown', 'history']
export const MOBILE_VIEWS = ['graph', 'document']

const knownNodeIds = new Set(demoNodes.map(node => node.id))
const defaultNodeId = 'mapa'

export function isKnownNode(nodeId) {
  return knownNodeIds.has(nodeId)
}

export function nodeIdFromHash(hash) {
  const nodeId = String(hash || '').replace(/^#/, '')
  return isKnownNode(nodeId) ? nodeId : undefined
}

export function createNavigationContext(selectedNodeId = defaultNodeId) {
  return {
    selectedNodeId: isKnownNode(selectedNodeId) ? selectedNodeId : defaultNodeId,
    workspaceView: 'graph',
    documentTab: 'document',
    activeAnchorId: undefined,
    activeRecipeId: undefined,
    sidebarOpen: false,
    mobileView: 'graph',
  }
}

function selectNode(context, nodeId, showDocument) {
  if (!isKnownNode(nodeId)) return context
  if (nodeId !== context.selectedNodeId) {
    return {
      ...context,
      selectedNodeId: nodeId,
      documentTab: 'document',
      activeAnchorId: undefined,
      mobileView: showDocument ? 'document' : context.mobileView,
      sidebarOpen: false,
    }
  }
  return {
    ...context,
    documentTab: showDocument ? 'document' : context.documentTab,
    mobileView: showDocument ? 'document' : context.mobileView,
    sidebarOpen: false,
  }
}

const selectNodeAction = assign(({ context, event }) =>
  selectNode(context, event.nodeId, event.showDocument ?? true))

const setWorkspaceViewAction = assign(({ context, event }) => {
  let next = { ...context, workspaceView: event.view }
  if (event.nodeId) next = selectNode(next, event.nodeId, event.view === 'graph')
  if (event.anchorId !== undefined) next = { ...next, activeAnchorId: event.anchorId }
  if (event.recipeId !== undefined) next = { ...next, activeRecipeId: event.recipeId }
  return next
})

const openSourceAnchorAction = assign(({ context, event }) => {
  const next = selectNode(context, event.nodeId, false)
  return { ...next, workspaceView: 'anchors', activeAnchorId: event.anchorId }
})

const openCompositionAction = assign(({ context, event }) => ({
  ...context,
  workspaceView: 'compositions',
  activeRecipeId: event.recipeId,
  activeAnchorId: event.anchorId ?? context.activeAnchorId,
}))

export const navigationMachine = setup({
  types: {
    context: {
      selectedNodeId: 'string',
      workspaceView: 'graph | anchors | compositions',
      documentTab: 'document | markdown | history',
      activeAnchorId: 'string | undefined',
      activeRecipeId: 'string | undefined',
      sidebarOpen: 'boolean',
      mobileView: 'graph | document',
    },
    events: {} ,
  },
  guards: {
    isKnownNode: ({ event }) => isKnownNode(event.nodeId),
    isKnownView: ({ event }) => WORKSPACE_VIEWS.includes(event.view),
    isKnownTab: ({ event }) => DOCUMENT_TABS.includes(event.tab),
    isKnownMobileView: ({ event }) => MOBILE_VIEWS.includes(event.view),
  },
  actions: {
    selectNode: selectNodeAction,
    setWorkspaceView: setWorkspaceViewAction,
    openSourceAnchor: openSourceAnchorAction,
    openComposition: openCompositionAction,
  },
}).createMachine({
  id: 'navigation',
  initial: 'ready',
  context: ({ input }) => createNavigationContext(input?.selectedNodeId),
  states: {
    ready: {
      on: {
        SELECT_NODE: { guard: 'isKnownNode', actions: 'selectNode' },
        SET_WORKSPACE_VIEW: { guard: 'isKnownView', actions: 'setWorkspaceView' },
        OPEN_SOURCE_ANCHOR: { guard: 'isKnownNode', actions: 'openSourceAnchor' },
        OPEN_COMPOSITION: { actions: 'openComposition' },
        SET_DOCUMENT_TAB: {
          guard: 'isKnownTab',
          actions: assign({ documentTab: ({ event }) => event.tab }),
        },
        SET_ACTIVE_ANCHOR: {
          actions: assign({ activeAnchorId: ({ event }) => event.anchorId }),
        },
        SET_ACTIVE_RECIPE: {
          actions: assign({ activeRecipeId: ({ event }) => event.recipeId }),
        },
        SET_SIDEBAR: {
          actions: assign({ sidebarOpen: ({ event }) => Boolean(event.open) }),
        },
        TOGGLE_SIDEBAR: {
          actions: assign({ sidebarOpen: ({ context }) => !context.sidebarOpen }),
        },
        SET_MOBILE_VIEW: {
          guard: 'isKnownMobileView',
          actions: assign({ mobileView: ({ event }) => event.view }),
        },
      },
    },
  },
})
