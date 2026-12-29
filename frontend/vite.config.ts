import path from 'node:path'
import tailwindcss from '@tailwindcss/vite'
import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vitest/config'

// O Host original precisa chegar ao backend: é ele que define o corretor da vitrine.
const backend = { target: process.env.BACKEND_URL ?? 'http://localhost:8095', changeOrigin: false }

export default defineConfig({
  plugins: [vue(), tailwindcss()],
  resolve: { alias: { '@': path.resolve(import.meta.dirname, './src') } },
  test: { environment: 'happy-dom' },
  server: {
    host: true,
    port: 5173,
    strictPort: true,
    allowedHosts: ['.localhost'],
    proxy: { '/api': backend, '/midia': backend },
  },
})
