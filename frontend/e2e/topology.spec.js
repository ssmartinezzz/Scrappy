import { expect, test } from '@playwright/test';

import { API_ORIGIN, APP_ORIGIN, login, readAccounts } from './helpers.js';

test('the served bundle addresses the backend cross-origin', async ({ page, context }) => {
  const { viewer } = readAccounts();

  const alBackend = [];
  const alFrontend = [];
  context.on('request', req => {
    const url = req.url();
    if (url.startsWith(`${API_ORIGIN}/api/`)) alBackend.push(`${req.method()} ${url}`);
    if (url.startsWith(`${APP_ORIGIN}/api/`)) alFrontend.push(`${req.method()} ${url}`);
  });

  await login(page, viewer);

  expect(
    alFrontend,
    'The bundle sent API requests to its OWN origin. That is a same-origin\n' +
    'build — `dist/` was built without VITE_API_BASE_URL, so api.js fell back\n' +
    'to a relative path. Every auth assertion in this directory would then be\n' +
    'testing a topology this project never ships. Rebuild with\n' +
    `VITE_API_BASE_URL=${API_ORIGIN} (tests/e2e/run-e2e.sh does it for you).`
  ).toEqual([]);

  expect(
    alBackend.length,
    `no request reached ${API_ORIGIN} at all — is the bundle talking to somewhere else entirely?`
  ).toBeGreaterThan(0);
});

test('a legitimate refresh is cross-origin but same-site', async ({ page, context }) => {
  const { viewer } = readAccounts();

  const refrescos = [];
  context.on('request', req => {
    if (req.method() === 'POST' && req.url().startsWith(`${API_ORIGIN}/api/auth/refresh`)) {
      refrescos.push(req);
    }
  });

  await login(page, viewer);
  await page.reload();
  await expect(page.locator('#login-username')).toHaveCount(0);

  expect(refrescos.length, 'the reload sent no refresh at all').toBeGreaterThan(0);

  const cabeceras = await refrescos[refrescos.length - 1].allHeaders();
  expect(cabeceras['origin']).toBe(APP_ORIGIN);
  expect(
    cabeceras['sec-fetch-site'],
    'the browser did not report same-site. If this says same-origin, the run ' +
    'is going through a proxy and is not the shipped topology.'
  ).toBe('same-site');
});
