import { createContext, useContext } from 'react'

// What every view shares besides its reference: the bridge client, health,
// the project's files, a refresh after writes, the REPL inbox and `open`.
export const ShellContext = createContext({
  client: null,
  health: null,
  files: [],
  refresh: () => {},
  replInbox: null,
  sendToRepl: () => {},
  open: () => {},
})

export function useShell() {
  return useContext(ShellContext)
}
