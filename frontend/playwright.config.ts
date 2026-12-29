import { defineConfig } from '@playwright/test';

export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  workers: 1,
  timeout: 45_000,
  use: {
    baseURL: process.env['NOVA_E2E_BASE_URL'],
    browserName: 'chromium',
    launchOptions: { executablePath: process.env['NOVA_E2E_BROWSER_EXECUTABLE'] || undefined },
    trace: 'off',
  },
});
