import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vitest/config'

// En développement, /api est relayé vers le back Spring Boot local.
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8090' },
  },
  build: {
    chunkSizeWarningLimit: 1500,
  },
  test: {
    environment: 'node',
    include: ['src/**/*.test.ts'],
  },
})
