import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useOutletContext } from 'react-router-dom';
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import AppLayout, { appLayoutReducer } from './AppLayout';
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

const AL_VER = vi.fn();

function OpenDetailProbe() {
  const { dispatch } = useOutletContext();
  return (
    <>
      <button onClick={() => dispatch({ type: 'OPEN_DETAIL', prod: PRODUCTO })}>abrir-detalle</button>
      <button onClick={() => dispatch({ type: 'OPEN_DETAIL', prod: PRODUCTO, onVer: AL_VER })}>abrir-con-ver</button>
    </>
  );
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

    fireEvent.click(await screen.findByText('abrir-detalle'));

    const fav = await screen.findByRole('button', { name: 'Agregar a favoritos' }, { timeout: 5000 });
    fireEvent.click(fav);
    expect(await screen.findByRole('button', { name: 'Quitar de favoritos' })).toBeInTheDocument();

    const comparar = screen.getByRole('button', { name: 'Comparar' });
    fireEvent.click(comparar);
    expect(await screen.findByRole('button', { name: 'Quitar del comparador' })).toBeInTheDocument();
  });

  it('el favorito del panel se guarda y se borra en el servidor', async () => {
    renderLayout();
    const pedidos = method => global.fetch.mock.calls
      .filter(([url, init]) => String(url).includes('/api/favoritos') && init?.method === method);

    fireEvent.click(await screen.findByText('abrir-detalle'));
    fireEvent.click(await screen.findByRole('button', { name: 'Agregar a favoritos' }, { timeout: 5000 }));
    await waitFor(() => expect(pedidos('POST')).toHaveLength(1));
    expect(JSON.parse(pedidos('POST')[0][1].body)).toMatchObject({ url: PRODUCTO.url, sitio: 'Tienda' });

    fireEvent.click(await screen.findByRole('button', { name: 'Quitar de favoritos' }));
    await waitFor(() => expect(pedidos('DELETE')).toHaveLength(1));
    expect(String(pedidos('DELETE')[0][0])).toContain(encodeURIComponent(PRODUCTO.url));
  });
});

describe('AppLayout — detalle abierto desde Para ti', () => {
  beforeAll(async () => {
    await import('./DetailPanel');
    await import('./AgentChatPanel');
  });

  beforeEach(() => {
    AL_VER.mockReset();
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

  it('el enlace del pie avisa a onVer', async () => {
    renderLayout();

    fireEvent.click(await screen.findByText('abrir-con-ver'));
    const enlace = await screen.findByRole('link', { name: /Ver en Tienda/ }, { timeout: 5000 });
    fireEvent.click(enlace);

    expect(AL_VER).toHaveBeenCalledTimes(1);
  });

  it('un detalle abierto sin onVer no tiene nada que avisar', async () => {
    renderLayout();

    fireEvent.click(await screen.findByText('abrir-detalle'));
    fireEvent.click(await screen.findByRole('link', { name: /Ver en Tienda/ }, { timeout: 5000 }));

    expect(AL_VER).not.toHaveBeenCalled();
  });

  it('un usuario común no ve eliminar', async () => {
    renderLayout();

    fireEvent.click(await screen.findByText('abrir-detalle'));
    await screen.findByRole('link', { name: /Ver en Tienda/ }, { timeout: 5000 });

    expect(screen.queryByRole('button', { name: /Eliminar del catálogo/ })).not.toBeInTheDocument();
  });

  it('un admin elimina con confirmación y el panel se cierra', async () => {
    useAuth.mockReturnValue({ user: { username: 'a', roles: ['ADMIN'] }, isAdmin: true });
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    renderLayout();

    fireEvent.click(await screen.findByText('abrir-detalle'));
    fireEvent.click(await screen.findByRole('button', { name: /Eliminar del catálogo/ }, { timeout: 5000 }));

    await waitFor(() => expect(screen.queryByRole('link', { name: /Ver en Tienda/ })).not.toBeInTheDocument());
    const llamada = global.fetch.mock.calls.find(([u, o]) => o?.method === 'DELETE');
    expect(String(llamada[0])).toContain(encodeURIComponent(PRODUCTO.url));
  });
});

describe('AppLayout — el panel sale antes de desmontarse', () => {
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

  const panel = () => document.querySelector('.detail-panel');

  it('cerrar deja el panel montado en estado cerrando y después lo desmonta', async () => {
    renderLayout();
    fireEvent.click(await screen.findByText('abrir-detalle'));
    fireEvent.click(await screen.findByRole('button', { name: 'Cerrar' }, { timeout: 5000 }));

    expect(panel()).toHaveAttribute('data-estado', 'cerrando');
    await waitFor(() => expect(panel()).toBeNull());
  });

  it('cerrar dos veces no rompe y un solo cierre alcanza', async () => {
    renderLayout();
    fireEvent.click(await screen.findByText('abrir-detalle'));
    const cerrar = await screen.findByRole('button', { name: 'Cerrar' }, { timeout: 5000 });
    fireEvent.click(cerrar);
    fireEvent.click(cerrar);

    expect(panel()).toHaveAttribute('data-estado', 'cerrando');
    await waitFor(() => expect(panel()).toBeNull());
  });

  it('abrir de nuevo durante la salida cancela el cierre y deja el panel abierto', async () => {
    renderLayout();
    fireEvent.click(await screen.findByText('abrir-detalle'));
    fireEvent.click(await screen.findByRole('button', { name: 'Cerrar' }, { timeout: 5000 }));
    expect(panel()).toHaveAttribute('data-estado', 'cerrando');

    fireEvent.click(screen.getByText('abrir-detalle'));
    await waitFor(() => expect(panel()).toHaveAttribute('data-estado', 'abierto'));
    await new Promise(r => setTimeout(r, 500));
    expect(panel()).toHaveAttribute('data-estado', 'abierto');
  });
});

describe('AppLayout reducer — OPEN_DETAIL y CLOSE_DETAIL', () => {
  it('guarda el onVer junto al producto y lo limpia al cerrar', () => {
    const onVer = () => {};
    const abierto = appLayoutReducer({ detailProd: null, detailOnVer: null }, { type: 'OPEN_DETAIL', prod: PRODUCTO, onVer });

    expect(abierto).toMatchObject({ detailProd: PRODUCTO, detailOnVer: onVer });
    expect(appLayoutReducer(abierto, { type: 'CLOSE_DETAIL' })).toMatchObject({ detailProd: null, detailOnVer: null });
  });

  it('abrir otro producto sin onVer descarta el anterior', () => {
    const previo = { detailProd: PRODUCTO, detailOnVer: () => {} };

    expect(appLayoutReducer(previo, { type: 'OPEN_DETAIL', prod: PRODUCTO }).detailOnVer).toBeNull();
  });
});
