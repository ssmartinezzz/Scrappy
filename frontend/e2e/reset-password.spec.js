import { expect, test } from '@playwright/test';

import { API_ORIGIN } from './helpers.js';

const TOKEN = 'e2e-fragment-canary-Ab3xZ9_kQ1-token';

test('the token is stripped from the fragment before any network call', async ({ page }) => {
  const urlsVistas = [];
  const referers = [];
  page.on('request', req => {
    urlsVistas.push(req.url());
    const ref = req.headers()['referer'];
    if (ref) referers.push(ref);
  });

  await page.goto(`/reset-password#token=${TOKEN}`);

  await expect(page.locator('#reset-password')).toBeVisible();

  expect(
    await page.evaluate(() => window.location.hash),
    'the token is still in the address bar. It will ride along in the Referer ' +
    'of every request this page makes from here on.'
  ).toBe('');
  expect(await page.evaluate(() => window.location.pathname)).toBe('/reset-password');

  const filtradas = urlsVistas.filter(u => u.includes(TOKEN));
  expect(filtradas, 'a request URL carried the reset token').toEqual([]);

  const referersConToken = referers.filter(r => r.includes(TOKEN));
  expect(
    referersConToken,
    'a Referer header carried the reset token to another origin'
  ).toEqual([]);
});

test('the stripped token is still the one submitted, and only in the body', async ({ page }) => {
  const confirmaciones = [];
  page.on('request', req => {
    if (req.url() === `${API_ORIGIN}/api/auth/password-reset/confirm`) confirmaciones.push(req);
  });

  await page.goto(`/reset-password#token=${TOKEN}`);
  await expect(page.locator('#reset-password')).toBeVisible();

  const nueva = 'una-password-larga-de-verdad';
  await page.fill('#reset-password', nueva);
  await page.fill('#reset-confirm-password', nueva);
  await page.getByRole('button', { name: 'Cambiar contraseña' }).click();

  await expect
    .poll(() => confirmaciones.length, { message: 'confirm was never called' })
    .toBe(1);

  const peticion = confirmaciones[0];
  const cuerpo = JSON.parse(peticion.postData());
  expect(cuerpo.token, 'the fragment strip lost the token instead of keeping it').toBe(TOKEN);
  expect(cuerpo.password).toBe(nueva);

  expect(peticion.url()).not.toContain(TOKEN);
  expect(peticion.headers()['referer'] || '').not.toContain(TOKEN);

  await expect(page.getByRole('alert')).toContainText(/no sirve, ya fue usado o venció/);
});

test('arriving with no fragment at all says so instead of posting nothing', async ({ page }) => {
  await page.goto('/reset-password');
  await expect(page.getByRole('alert')).toContainText(/enlace no es válido/);
  await expect(page.locator('#reset-password')).toHaveCount(0);
});
