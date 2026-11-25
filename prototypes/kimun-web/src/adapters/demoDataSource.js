import { demoNodes } from '../demo.js'
import { createWorkspaceStore } from '../storage/workspaceStore.js'

export function createDemoDataSource({ storage, locks, cryptoApi }) {
  return createWorkspaceStore({ storage, locks, cryptoApi, nodes: demoNodes })
}
