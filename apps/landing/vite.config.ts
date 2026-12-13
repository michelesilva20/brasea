import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  build: { assetsInlineLimit: 0 },
  ssr: { noExternal: ['@brasea/brand-assets'] },
  server: { host: 'localhost', port: 5180, strictPort: true },
  preview: { host: 'localhost', port: 4180, strictPort: true },
})
