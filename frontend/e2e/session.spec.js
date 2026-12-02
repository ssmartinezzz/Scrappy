import { expect, test } from '@playwright/test';

import {
  API_ORIGIN,
  CAMPO_LOGIN,
  esperarDeslogueado,
  esperarSesionViva,
  login,
  readAccounts,
  recolectar401,
  cerrarSesion,
  irAlShell,
} from './helpers.js';

test('a cold reload recovers the session with no login prompt', async ({ page }) => {
  const { viewer } = readAccounts();
  await login(page, viewer);
  await irAlShell(page);
  const dondeEstaba = new URL(page.url()).pathname;

  await page.reload();

  await esperarSesionViva(
    page,
    'the reload landed on the login form. Session recovery is the single ' +
    'failure the bootstrap admission path exists to prevent, and it is the ' +
    'one a user meets on every F5.'
  );
  expect(new URL(page.url()).pathname).toBe(dondeEstaba);
  await expect(page.getByText(viewer.username).first()).toBeVisible();
});

test('reloading repeatedly keeps working (the nonce rotates every time)', async ({ page }) => {
  const { viewer } = readAccounts();
  await login(page, viewer);

  for (let i = 1; i <= 3; i += 1) {
    await page.reload();
    await esperarSesionViva(page, `reload #${i} was bounced to the login form`);
  }
});

test('back and forward navigation restores a working session', async ({ page }) => {
  const { viewer } = readAccounts();
  const golpes = recolectar401(page);
  await login(page, viewer);

  await page.goto('/favoritos');
  await esperarSesionViva(page, 'a full navigation to /favoritos lost the session');

  golpes.reset();
  await page.goBack();
  await esperarSesionViva(page, 'going back lost the session');
  await page.goForward();
  await esperarSesionViva(page, 'going forward lost the session');

  expect(
    golpes.lista,
    'a stale credential was presented during back/forward navigation. The app ' +
    'recovers from a 401 by refreshing and retrying, so the UI can still look ' +
    'fine — which is exactly why this is asserted on the wire and not on the ' +
    'screen.'
  ).toEqual([]);
});

test('logging out and reloading does NOT silently restore the session', async ({ page }) => {
  const { viewer } = readAccounts();
  await login(page, viewer);

  await irAlShell(page);
  await cerrarSesion(page);
  await page.waitForURL(/\/login$/);

  await page.reload();
  await esperarDeslogueado(page, 'a reload resurrected a session that had been logged out');
});

test('an anonymous visitor is sent to the login screen, not into the app', async ({ page }) => {
  const golpes = recolectar401(page);
  await page.goto('/catalogo');
  await esperarDeslogueado(page, 'an anonymous visitor reached /catalogo');

  const refrescos = golpes.lista.filter(g => g.includes('/api/auth/refresh'));
  expect(refrescos.length, 'the bootstrap refresh should have been attempted once').toBe(1);
  expect(
    golpes.lista.filter(g => !g.includes('/api/auth/refresh')),
    'the app fired authenticated requests before auth had settled — AuthGate ' +
    'exists precisely to stop RootGate/AppLayout mounting that early'
  ).toEqual([]);
});
