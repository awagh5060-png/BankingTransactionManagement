import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// The browser only talks to Vite; /api calls are forwarded to Spring Boot.
// Same origin for the browser, so no CORS setup is needed.
const proxy = { '/api': process.env.API_URL || 'http://localhost:8080' }

export default defineConfig({
  plugins: [react()],
  server: { port: 5173, proxy },
  preview: { port: 4173, proxy },
})
