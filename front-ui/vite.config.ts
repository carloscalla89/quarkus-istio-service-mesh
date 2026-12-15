import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// En dev (npm run dev) el navegador corre en :5173 y hace proxy al borde de kind:
// el infra-gateway (port-forward en localhost:9090). En Cloud Run todo es mismo
// origin y lo resuelve el nginx del contenedor (gcp/cloudrun/front-ui).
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
