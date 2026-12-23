import { expect } from '@playwright/test';

import { API_ORIGIN } from './accounts.js';

export { API_ORIGIN, APP_ORIGIN, readAccounts } from './accounts.js';

export const CAMPO_LOGIN = '#login-username';

export function marcadorApp(page) {
  return page
    .getByText('Catálogo')
    .or(page.getByRole('heading', { name: 'Scrappy' }))
    .or(page.getByText('Sin datos todavía'))
    .first();
}

export function marcadorAutenticado(page) {
  return page.getByRole('button', { name: /^Sesión de / });
}

export async function cerrarSesion(page) {
  await page.getByRole('button', { name: /^Sesión de / }).click();
  await page.getByRole('menuitem', { name: 'Cerrar sesión' }).click();
}

export async function esperarQueAsiente(page) {
  await expect(
    page.locator(CAMPO_LOGIN).or(marcadorApp(page)).first()
  ).toBeVisible({ timeout: 25_000 });
}

export async function esperarSesionViva(page, mensaje) {
  await esperarQueAsiente(page);
  await expect(page.locator(CAMPO_LOGIN), mensaje).toHaveCount(0);
}

export async function esperarDeslogueado(page, mensaje) {
  await esperarQueAsiente(page);
  await expect(page.locator(CAMPO_LOGIN), mensaje).toHaveCount(1);
}

export async function login(page, cuenta) {
  await page.goto('/login');
  await page.fill('#login-username', cuenta.username);
  await page.fill('#login-password', cuenta.password);
  await page.getByRole('button', { name: 'Ingresar' }).click();

  await page.waitForURL(url => !url.pathname.startsWith('/login'), { timeout: 25_000 });
  await esperarSesionViva(page, 'the login form submitted but the app never came up');
  if (new URL(page.url()).pathname.startsWith('/catalogo')) {
    await expect(marcadorAutenticado(page)).toBeVisible();
  }
}

export async function irAlShell(page) {
  if (!new URL(page.url()).pathname.startsWith('/catalogo')) {
    await page.goto('/catalogo');
    await esperarSesionViva(page, 'navigating to the app shell dropped to the login form');
  }
  await expect(marcadorAutenticado(page)).toBeVisible();
}

export function contarRefrescos(context) {
  const urls = [];
  context.on('request', req => {
    if (req.method() === 'POST' && req.url().startsWith(`${API_ORIGIN}/api/auth/refresh`)) {
      urls.push(req.url());
    }
  });
  return {
    get total() { return urls.length; },
    reset() { urls.length = 0; },
  };
}

export function recolectar401(page) {
  const golpes = [];
  page.on('response', res => {
    if (res.status() === 401) golpes.push(`${res.request().method()} ${res.url()}`);
  });
  return {
    get lista() { return [...golpes]; },
    reset() { golpes.length = 0; },
  };
}

export async function cortarElBackend(context) {
  await context.route(`${API_ORIGIN}/**`, route => route.abort('connectionrefused'));
}

export async function restaurarElBackend(context) {
  await context.unroute(`${API_ORIGIN}/**`);
}

export async function navegarPorElMenu(page, menu, item) {
  await page.getByRole('button', { name: menu, exact: true }).click();
  await page.getByRole('link', { name: new RegExp(`^${item}`) }).click();
}

export async function navegarEnLaApp(page, ruta) {
  await page.evaluate(r => {
    window.history.pushState({}, '', r);
    window.dispatchEvent(new PopStateEvent('popstate'));
  }, ruta);
}
