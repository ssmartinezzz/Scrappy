import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useOutletContext } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';

import AppLayout, { CatalogoPanelRoute } from './AppLayout';
import { useAuth } from '../auth/AuthProvider';

vi.mock('../auth/AuthProvider', () => ({ useAuth: vi.fn() }));

const json = body => ({ ok: true, status: 200, json: async () => body });
const page = (...nombres) => json({
  data: { productos: nombres.map(n => ({ url: n, nombre: n, sitio: 'S', precio: 1000 })), meta: {} },
  page: { number: 0, size: 48, total: nombres.length, totalPages: 1 },
});
const VACIA = json({ data: { productos: [], meta: {} }, page: { number: 0, size: 48, total: 0, totalPages: 0 } });

function Filtro() {
  const { setFilter } = useOutletContext();
  return <button onClick={() => setFilter({ busq: 'zzz' })}>filtrar</button>;
}

async function responder(pendientes, respuesta) {
  const vivos = pendientes.filter(p => !p.respondido);
  vivos.forEach(p => { p.respondido = true; });
  await act(async () => vivos.forEach(p => p.resolver(respuesta)));
}

function montar() {
  useAuth.mockReturnValue({ isAdmin: false, identity: null, logout: vi.fn() });
  const pendientes = [];
  globalThis.fetch = vi.fn().mockImplementation(url => {
    const u = String(url);
    if (u.includes('/api/data')) return new Promise(resolver => { pendientes.push({ resolver }); });
    if (u.includes('/api/status')) return Promise.resolve(json({ data: { tieneData: true, status: 'DONE' } }));
    return Promise.resolve(json({ data: null }));
  });
  render(
    <MemoryRouter initialEntries={['/catalogo']}>
      <Routes>
        <Route element={<AppLayout />}>
          <Route path="/catalogo" element={<><Filtro /><CatalogoPanelRoute /></>} />
        </Route>
      </Routes>
    </MemoryRouter>,
  );
  return pendientes;
}

describe('AppLayout — catálogo mientras carga la primera página', () => {
  afterEach(() => vi.restoreAllMocks());

  it('no muestra el estado vacío con la primera página en vuelo', async () => {
    const pendientes = montar();
    await waitFor(() => expect(pendientes.length).toBeGreaterThan(0));
    expect(screen.queryByText('No hay productos con estos filtros')).not.toBeInTheDocument();

    await responder(pendientes, page('uno', 'dos'));
    expect(await screen.findByText('uno')).toBeInTheDocument();
  });

  it('al cambiar un filtro la grilla vieja queda atenuada sin pasar por el estado vacío', async () => {
    const pendientes = montar();
    await waitFor(() => expect(pendientes.length).toBeGreaterThan(0));
    await responder(pendientes, page('uno', 'dos'));
    await screen.findByText('uno');

    const previos = pendientes.length;
    fireEvent.click(screen.getByText('filtrar'));
    await waitFor(() => expect(pendientes.length).toBeGreaterThan(previos));
    expect(screen.queryByText('No hay productos con estos filtros')).not.toBeInTheDocument();
    expect(document.querySelector('.grid-recargando')).not.toBeNull();
    expect(screen.getByText('uno')).toBeInTheDocument();

    await responder(pendientes, page('tres'));
    expect(await screen.findByText('tres')).toBeInTheDocument();
    expect(document.querySelector('.grid-recargando')).toBeNull();
  });

  it('una búsqueda sin resultados termina en el estado vacío y sin atenuar', async () => {
    const pendientes = montar();
    await waitFor(() => expect(pendientes.length).toBeGreaterThan(0));
    await responder(pendientes, page('uno'));
    await screen.findByText('uno');

    const previos = pendientes.length;
    fireEvent.click(screen.getByText('filtrar'));
    await waitFor(() => expect(pendientes.length).toBeGreaterThan(previos));
    await responder(pendientes, VACIA);

    expect(await screen.findByText('No hay productos con estos filtros')).toBeInTheDocument();
    expect(document.querySelector('.grid-recargando')).toBeNull();
  });

  it('un pedido que falla no deja la grilla atenuada', async () => {
    const pendientes = montar();
    await waitFor(() => expect(pendientes.length).toBeGreaterThan(0));
    await responder(pendientes, page('uno'));
    await screen.findByText('uno');

    const previos = pendientes.length;
    fireEvent.click(screen.getByText('filtrar'));
    await waitFor(() => expect(pendientes.length).toBeGreaterThan(previos));
    await responder(pendientes, json({ data: null }));

    await waitFor(() => expect(document.querySelector('.grid-recargando')).toBeNull());
  });
});
