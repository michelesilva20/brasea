import { defineConfig, devices } from '@playwright/test'

const PORT = Number(process.env['BRASEA_E2E_PORT'] ?? 4173)

export default defineConfig({
  testDir: './apps/web/e2e',
  testIgnore: '**/roles-live.spec.ts',
  timeout: 30_000,
  expect: { timeout: 7_000 },
  fullyParallel: true,
  forbidOnly: Boolean(process.env['CI']),
  retries: 0,
  reporter: [['list']],
  use: {
    baseURL: `http://localhost:${PORT}`,
    trace: 'retain-on-failure',
    locale: 'pt-BR',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: {
    command: `pnpm --filter @brasea/web build && pnpm --filter @brasea/web preview --port ${PORT}`,
    url: `http://localhost:${PORT}/login`,
    reuseExistingServer: true,
    timeout: 120_000,
  },
})
