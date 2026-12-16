import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import AppLayout, { RecomendadosPanelRoute } from './AppLayout';
import { useAuth } from '../auth/AuthProvider';
import { fetchRecomendados, sendRecomendadosEventos } from '../api';

vi.mock('../auth/AuthProvider', () => ({ useAuth: vi.fn() }));
vi.mock('../api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    fetchRecomendados: vi.fn(),
    sendRecomendadosEventos: vi.fn(),
    addFavorito: vi.fn(),
    removeFavorito: vi.fn(),
  };
});

const ITEM = {
  url: 'https://tienda.test/p/1', key: 'abcd1234abcd1234', nombre: 'Zapatilla de prueba', sitio: 'Tienda',
  precio: 1000, categoria: 'Zapatilla', marca: 'Marca',
};

function jsonResponse(body) {
  return { ok: true, status: 200, json: async () => body };
}

function renderLayout() {
  return render(
    <MemoryRouter initialEntries={['/para-ti']}>
      <Routes>
        <Route element={<AppLayout />}>
          <Route path="/para-ti" element={<RecomendadosPanelRoute />} />
        </Route>
      </Routes>
    </MemoryRouter>,
  );
}

describe('Para ti dentro del layout', () => {
  beforeAll(async () => {
    await import('./DetailPanel');
    await import('./RecomendadosPanel');
  });

  beforeEach(() => {
    useAuth.mockReturnValue({ user: { username: 'u', roles: ['USER'] }, isAdmin: false });
    fetchRecomendados.mockResolvedValue({ items: [ITEM], total: 1 });
    sendRecomendadosEventos.mockResolvedValue(true);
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

  it('abrir la tarjeta muestra el panel y "Ver en {sitio}" registra ver una sola vez', async () => {
    renderLayout();

    fireEvent.click(await screen.findByRole('button', { name: /Zapatilla de prueba/ }));
    const enlace = await screen.findByRole('link', { name: /Ver en Tienda/ }, { timeout: 5000 });
    expect(sendRecomendadosEventos).not.toHaveBeenCalled();
    fireEvent.click(enlace);

    await waitFor(() => expect(sendRecomendadosEventos).toHaveBeenCalledTimes(1));
    expect(sendRecomendadosEventos.mock.calls[0][0]).toEqual([{ url: ITEM.url, tipo: 'ver' }]);
  });

  it('el favorito de la tarjeta se refleja en la tarjeta y en el panel', async () => {
    renderLayout();
    await screen.findByText('Zapatilla de prueba');

    fireEvent.click(screen.getByRole('button', { name: 'Agregar a favoritos' }));

    expect(screen.getByRole('button', { name: 'Quitar de favoritos' })).toHaveAttribute('aria-pressed', 'true');
    fireEvent.click(screen.getByRole('button', { name: /Zapatilla de prueba/ }));
    await screen.findByRole('link', { name: /Ver en Tienda/ }, { timeout: 5000 });
    const quitar = screen.getAllByRole('button', { name: 'Quitar de favoritos', hidden: true });
    expect(quitar).toHaveLength(2);
    quitar.forEach(b => expect(b).toHaveAttribute('aria-pressed', 'true'));
  });
});
