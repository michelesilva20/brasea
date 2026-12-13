import { defineConfig } from '@playwright/test'

const baseURL = 'http://localhost:4180'

export default defineConfig({
  testDir: 'e2e',
  outputDir: '../../test-results/landing',
  reporter: 'list',
  use: { baseURL, browserName: 'chromium' },
  webServer: {
    command: 'node ../../node_modules/vite/bin/vite.js preview',
    url: baseURL,
    reuseExistingServer: !process.env.CI,
    timeout: 60_000,
  },
})
