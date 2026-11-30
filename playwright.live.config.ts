import { defineConfig, devices } from '@playwright/test'

/** Ensaio local contra o Vite já em execução. Não sobe outro servidor. */
export default defineConfig({
  testDir: './apps/web/e2e',
  testMatch: 'roles-live.spec.ts',
  timeout: 180_000,
  expect: { timeout: 15_000 },
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [['list']],
  use: {
    baseURL: 'http://localhost:5173',
    locale: 'pt-BR',
    trace: 'retain-on-failure',
  },
  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'], viewport: { width: 1440, height: 900 } },
    },
  ],
})
