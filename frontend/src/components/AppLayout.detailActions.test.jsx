import { act, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useOutletContext } from 'react-router-dom';
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import AppLayout from './AppLayout';
import { useAuth } from '../auth/AuthProvider';

vi.mock('../auth/AuthProvider', () => ({ useAuth: vi.fn() }));

const PRODUCTO = {
  url: 'https://tienda.test/p/1',
  nombre: 'Funda de prueba',
  sitio: 'Tienda',
  precio: 1000,
  categoria: 'Accesorio Apple',
};

function jsonResponse(body) {
  return { ok: true, status: 200, json: async () => body };
}

function OpenDetailProbe() {
  const { dispatch } = useOutletContext();
  return <button onClick={() => dispatch({ type: 'OPEN_DETAIL', prod: PRODUCTO })}>abrir-detalle</button>;
}

function renderLayout() {
  return render(
    <MemoryRouter initialEntries={['/picks']}>
      <Routes>
        <Route element={<AppLayout />}>
          <Route path="/picks" element={<OpenDetailProbe />} />
        </Route>
      </Routes>
    </MemoryRouter>,
  );
}

describe('AppLayout — detail panel opened outside the catalog route', () => {
  beforeAll(async () => {
    await import('./DetailPanel');
  });

  beforeEach(() => {
    useAuth.mockReturnValue({ user: { username: 'u', roles: ['USER'] }, isAdmin: false });
    global.fetch = vi.fn().mockImplementation((url) => {
      if (String(url).includes('/api/status')) {
        return Promise.resolve(jsonResponse({ tieneData: false, status: 'IDLE', mensaje: '' }));
      }
      return Promise.resolve(jsonResponse({}));
    });
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('renders the favorite and compare actions and toggles both through the layout state', async () => {
    renderLayout();

    await act(async () => { fireEvent.click(await screen.findByText('abrir-detalle')); });

    const fav = await screen.findByRole('button', { name: 'Agregar a favoritos' }, { timeout: 5000 });
    await act(async () => { fireEvent.click(fav); });
    expect(await screen.findByRole('button', { name: 'Quitar de favoritos' })).toBeInTheDocument();

    const comparar = screen.getByRole('button', { name: 'Comparar' });
    await act(async () => { fireEvent.click(comparar); });
    expect(await screen.findByRole('button', { name: 'Quitar del comparador' })).toBeInTheDocument();
  });
});
