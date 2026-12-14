import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// En dev (npm run dev) el navegador corre en :5173 y hace proxy al Gateway API
// (port-forward en localhost:9090). En el clúster todo es mismo origin.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/jconfperu': { target: 'http://localhost:9090', changeOrigin: true },
      '/realms': { target: 'http://localhost:9090', changeOrigin: true },
    },
  },
})
