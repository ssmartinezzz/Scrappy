import { defineConfig, devices } from '@playwright/test';

const APP_ORIGIN = process.env.E2E_APP_ORIGIN || 'http://localhost:5173';
const API_ORIGIN = process.env.E2E_API_BASE_URL || 'http://localhost:3000';

if (new URL(APP_ORIGIN).origin === new URL(API_ORIGIN).origin) {
  throw new Error(
    `SAME-ORIGIN TOPOLOGY DETECTED — refusing to run.\n` +
    `  E2E_APP_ORIGIN   = ${APP_ORIGIN}\n` +
    `  E2E_API_BASE_URL = ${API_ORIGIN}\n` +
    `These must be different origins. Every installation this project ships is\n` +
    `cross-origin; only \`vite dev\`, with its /api proxy, is same-origin, and a\n` +
    `green run there would prove nothing about Origin checking, SameSite, or\n` +
    `the bootstrap admission path.`
  );
}

const APP_PORT = new URL(APP_ORIGIN).port || '5173';

export default defineConfig({
  testDir: './e2e',
  outputDir: './e2e/.artifacts/test-results',

  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [['list']],
  timeout: 45_000,
  expect: { timeout: 10_000 },

  globalSetup: './e2e/global-setup.js',
  globalTeardown: './e2e/global-teardown.js',

  use: {
    baseURL: APP_ORIGIN,
    trace: 'retain-on-failure',
    video: 'off',
    ...devices['Desktop Chrome'],
  },

  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],

  webServer: {
    command: `npm run preview -- --port ${APP_PORT} --strictPort`,
    url: APP_ORIGIN,
    reuseExistingServer: true,
    timeout: 60_000,
    stdout: 'ignore',
    stderr: 'pipe',
  },
});
