import { expect, test } from '@playwright/test';

import {
  contarRefrescos,
  esperarDeslogueado,
  esperarSesionViva,
  login,
  readAccounts,
  recolectar401,
  cerrarSesion,
} from './helpers.js';

test('a second tab adopts the running session instead of refreshing', async ({ context }) => {
  const { viewer } = readAccounts();
  const refrescos = contarRefrescos(context);

  const tabA = await context.newPage();
  await login(tabA, viewer);
  refrescos.reset();

  const tabB = await context.newPage();
  await tabB.goto('/catalogo');
  await esperarSesionViva(tabB, 'the second tab did not inherit the running session');

  expect(
    refrescos.total,
    'the second tab rotated the refresh token instead of asking its sibling. ' +
    'That works today only because of the grace window; the design is the ' +
    'BroadcastChannel probe in authSession.bootstrap().'
  ).toBe(0);
});

test('a tab that adopted a sibling session also knows WHO it is', async ({ context }) => {
  const { admin } = readAccounts();

  const tabA = await context.newPage();
  await login(tabA, admin);
  await expect(tabA.getByText('Cronjobs').first()).toBeVisible();

  const tabB = await context.newPage();
  await tabB.goto('/catalogo');
  await esperarSesionViva(tabB, 'the second tab did not inherit the running session');

  await expect(
    tabB.getByText(admin.username).first(),
    'the adopting tab has no identity — authSession.adoptBroadcastSession() ' +
    'copies the token but never fetches /api/auth/me, and nothing broadcasts ' +
    'the identity either'
  ).toBeVisible();

  await expect(
    tabB.getByText('Cronjobs').first(),
    'the second tab of an ADMIN session renders as a VIEWER: no Cronjobs nav ' +
    'node, because identity.roles is empty after adoption'
  ).toBeVisible();
});

test('two tabs cold-starting at once send exactly one refresh', async ({ context }) => {
  const { viewer } = readAccounts();

  const tabA = await context.newPage();
  await login(tabA, viewer);
  const tabB = await context.newPage();
  await tabB.goto('/catalogo');
  await esperarSesionViva(tabB, 'the second tab did not inherit the running session');

  await Promise.all([tabA.goto('about:blank'), tabB.goto('about:blank')]);

  const refrescos = contarRefrescos(context);
  const alArrancar = tab => tab.waitForResponse(r => new URL(r.url()).pathname === '/api/events');
  const arranques = [alArrancar(tabA), alArrancar(tabB)];
  await Promise.all([tabA.goto('/catalogo'), tabB.goto('/catalogo')]);
  await Promise.all(arranques);

  expect(
    refrescos.total,
    'more than one refresh reached the backend. The second presents a token ' +
    'the first already rotated, which trips reuse detection against the ' +
    "user's own tabs — and the loser's 401 clears the cookie, logging both out."
  ).toBe(1);

  await esperarSesionViva(tabA, 'tab A did not survive the simultaneous cold start');
  await esperarSesionViva(tabB, 'tab B did not survive the simultaneous cold start');
});

test('logout in one tab closes the other without a doomed request', async ({ context }) => {
  const { viewer } = readAccounts();

  const tabA = await context.newPage();
  await login(tabA, viewer);
  const tabB = await context.newPage();
  await tabB.goto('/catalogo');
  await esperarSesionViva(tabB, 'the second tab did not inherit the running session');

  const golpesEnB = recolectar401(tabB);

  await cerrarSesion(tabA);
  await tabA.waitForURL(/\/login$/);

  await esperarDeslogueado(
    tabB,
    'the sibling tab stayed in the app after the other logged out'
  );

  expect(
    golpesEnB.lista,
    'the sibling only found out it was logged out by making a request and ' +
    'being refused. The `ended` broadcast exists so it never has to.'
  ).toEqual([]);
});
