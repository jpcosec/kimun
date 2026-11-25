import { defineConfig } from 'vite'

export default defineConfig({
  esbuild: {
    jsx: 'automatic',
  },
  server: {
    proxy: {
      '/api': process.env.KIMUN_BRIDGE_URL || 'http://127.0.0.1:8788',
    },
  },
})
