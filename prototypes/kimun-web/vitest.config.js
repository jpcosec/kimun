import { defineConfig } from 'vitest/config'

export default defineConfig({
  esbuild: {
    jsx: 'automatic',
  },
  test: {
    environment: 'jsdom',
    include: ['src/**/*.test.{js,jsx}'],
    // ELK layout tests are CPU-bound; 5 s timed out on a loaded machine.
    testTimeout: 20000,
  },
})
