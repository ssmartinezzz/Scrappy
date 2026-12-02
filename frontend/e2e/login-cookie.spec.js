import { expect, test } from '@playwright/test';

import { API_ORIGIN, login, readAccounts } from './helpers.js';

test('the login response\'s refresh cookie is actually stored by the browser', async ({
  page,
  context,
}) => {
  const { viewer } = readAccounts();
  await login(page, viewer);

  const galletas = await context.cookies();
  const refresh = galletas.find(c => c.name === 'refresh');

  expect(
    refresh,
    'The browser did not keep the refresh cookie that POST /api/auth/login set.\n' +
    '\n' +
    'A cross-origin response can only set a cookie when BOTH halves of\n' +
    'credentialed CORS agree, and on this route neither does:\n' +
    `  - the request must be sent with credentials:'include'\n` +
    '    (frontend/src/lib/authSession.js `login()` sends the default, which\n' +
    "    for a cross-origin request means 'omit' — Set-Cookie is discarded);\n" +
    '  - the response must carry Access-Control-Allow-Credentials: true\n' +
    '    (CorsConfig.java grants that to RefreshCookie.PATH only, so the\n' +
    "    /** mapping answers /api/auth/login with allowCredentials(false),\n" +
    "    and a credentials:'include' request there fails CORS outright).\n" +
    '\n' +
    'Consequence: login appears to work — the access token is in memory and\n' +
    'valid for 15 minutes — but there is no refresh cookie, so a reload cannot\n' +
    'recover the session and the token can never be rotated. Same-origin\n' +
    '(`vite dev`) hides this completely; BOTH shipped topologies have it.'
  ).toBeDefined();

  expect(refresh.path).toBe('/api/auth/refresh');
  expect(refresh.httpOnly).toBe(true);
  expect(refresh.sameSite).toBe('Strict');
  expect(refresh.domain).toBe(new URL(API_ORIGIN).hostname);
});
