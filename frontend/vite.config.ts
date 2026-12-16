/// <reference types="vitest/config" />
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv } from 'vite'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  // BACKEND_URL is a dev-server-only setting (no VITE_ prefix, so it never reaches the bundle).
  const env = loadEnv(mode, process.cwd(), '')
  const backendUrl = env.BACKEND_URL || 'http://localhost:8081'

  return {
    plugins: [react(), tailwindcss()],
    resolve: {
      alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
    },
    server: {
      port: 5173,
      strictPort: true,
      // Host names allowed to reach the dev server besides localhost, e.g. a Cloudflare quick tunnel
      // for real-device testing. Comma-separated; a leading dot allows subdomains.
      allowedHosts: (env.DEV_ALLOWED_HOSTS || '.trycloudflare.com').split(',').map((h) => h.trim()).filter(Boolean),
      // Same-origin proxy in development: the browser talks only to :5173, so no CORS
      // round-trips are needed locally. Production uses VITE_API_BASE_URL or a reverse proxy.
      proxy: {
        '/api': { target: backendUrl, changeOrigin: true },
        '/actuator': { target: backendUrl, changeOrigin: true },
        '/ws': { target: backendUrl, changeOrigin: true, ws: true },
      },
    },
    build: {
      rolldownOptions: {
        output: {
          // Long-lived vendor chunks: app deploys don't invalidate cached framework code.
          codeSplitting: {
            groups: [
              { name: 'vendor-react', test: /node_modules[\\/](react|react-dom|scheduler|react-router)[\\/]/ },
              { name: 'vendor-motion', test: /node_modules[\\/](framer-motion|motion-dom|motion-utils)[\\/]/ },
              { name: 'vendor-data', test: /node_modules[\\/](@tanstack|axios|zod|react-hook-form|@hookform)[\\/]/ },
            ],
          },
        },
      },
    },
    test: {
      environment: 'jsdom',
      // Pinned: the default pool failed to run setup files on Node 26 ("failed to find the current suite").
      pool: 'threads',
      setupFiles: ['./src/test/setup.ts'],
      css: false,
    },
  }
})
