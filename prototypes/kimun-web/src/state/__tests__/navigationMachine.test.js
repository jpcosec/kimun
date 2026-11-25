import { describe, expect, it } from 'vitest'
import { createActor } from 'xstate'
import {
  createNavigationContext,
  navigationMachine,
  nodeIdFromHash,
} from '../navigationMachine.js'

function start(selectedNodeId = 'mapa') {
  return createActor(navigationMachine, { input: { selectedNodeId } }).start()
}

describe('navigationMachine', () => {
  it('starts on the graph view with the requested document', () => {
    expect(createNavigationContext('versiones')).toMatchObject({
      selectedNodeId: 'versiones',
      workspaceView: 'graph',
      documentTab: 'document',
      sidebarOpen: false,
      mobileView: 'graph',
    })
  })

  it('navigates from the explorer to a document', () => {
    const actor = start()
    actor.send({ type: 'SELECT_NODE', nodeId: 'versiones' })

    expect(actor.getSnapshot().context).toMatchObject({
      selectedNodeId: 'versiones',
      documentTab: 'document',
      mobileView: 'document',
      sidebarOpen: false,
    })
  })

  it('navigates from an internal link without changing the workspace view', () => {
    const actor = start()
    actor.send({ type: 'SET_WORKSPACE_VIEW', view: 'anchors' })
    actor.send({ type: 'SELECT_NODE', nodeId: 'flujo' })

    expect(actor.getSnapshot().context).toMatchObject({
      selectedNodeId: 'flujo',
      workspaceView: 'anchors',
      documentTab: 'document',
    })
  })

  it('opens a composition and goes from its block back to the source anchor', () => {
    const actor = start()
    actor.send({ type: 'OPEN_COMPOSITION', recipeId: 'guia-de-trabajo', anchorId: 'versiones-restauracion' })

    expect(actor.getSnapshot().context).toMatchObject({
      workspaceView: 'compositions',
      activeRecipeId: 'guia-de-trabajo',
      activeAnchorId: 'versiones-restauracion',
    })

    actor.send({ type: 'OPEN_SOURCE_ANCHOR', nodeId: 'versiones', anchorId: 'versiones-restauracion' })

    expect(actor.getSnapshot().context).toMatchObject({
      selectedNodeId: 'versiones',
      workspaceView: 'anchors',
      activeAnchorId: 'versiones-restauracion',
      documentTab: 'document',
    })
  })

  it('keeps the active anchor when only the workspace view changes', () => {
    const actor = start()
    actor.send({ type: 'SET_ACTIVE_ANCHOR', anchorId: 'mapa-piezas' })
    actor.send({ type: 'SET_WORKSPACE_VIEW', view: 'compositions' })
    actor.send({ type: 'SET_WORKSPACE_VIEW', view: 'anchors' })

    expect(actor.getSnapshot().context.activeAnchorId).toBe('mapa-piezas')
  })

  it('resets the active anchor when another document becomes selected', () => {
    const actor = start()
    actor.send({ type: 'SET_ACTIVE_ANCHOR', anchorId: 'mapa-piezas' })
    actor.send({ type: 'SELECT_NODE', nodeId: 'grafo' })

    expect(actor.getSnapshot().context.activeAnchorId).toBeUndefined()
  })

  it('sets the document tab, sidebar and mobile view', () => {
    const actor = start()
    actor.send({ type: 'SET_DOCUMENT_TAB', tab: 'history' })
    actor.send({ type: 'SET_SIDEBAR', open: true })
    actor.send({ type: 'SET_MOBILE_VIEW', view: 'document' })

    expect(actor.getSnapshot().context).toMatchObject({
      documentTab: 'history',
      sidebarOpen: true,
      mobileView: 'document',
    })

    actor.send({ type: 'TOGGLE_SIDEBAR' })
    expect(actor.getSnapshot().context.sidebarOpen).toBe(false)
  })

  it('ignores unknown documents and invalid values', () => {
    const actor = start()
    actor.send({ type: 'SELECT_NODE', nodeId: 'no-existe' })
    actor.send({ type: 'SET_WORKSPACE_VIEW', view: 'canvas' })
    actor.send({ type: 'SET_DOCUMENT_TAB', tab: 'source' })

    expect(actor.getSnapshot().context).toMatchObject({
      selectedNodeId: 'mapa',
      workspaceView: 'graph',
      documentTab: 'document',
    })
  })

  it('reads only known node ids from the hash', () => {
    expect(nodeIdFromHash('#versiones')).toBe('versiones')
    expect(nodeIdFromHash('#no-existe')).toBeUndefined()
    expect(nodeIdFromHash('')).toBeUndefined()
  })
})
