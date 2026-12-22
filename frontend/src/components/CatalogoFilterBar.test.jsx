import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';

import AppLayout, { CatalogoPanelRoute, appLayoutReducer } from './AppLayout';
import { useAuth } from '../auth/AuthProvider';
import { FACETS } from '../test/filtrosFixtures';

vi.mock('../auth/AuthProvider', () => ({ useAuth: vi.fn() }));

const json = body => ({ ok: true, status: 200, json: async () => body });
const RESPUESTAS = {
  '/api/status': { data: { tieneData: true, status: 'DONE', mensaje: '' } },
  '/api/ml/estado': { data: { training: { running: false } } },
};

function preparar({ facets = FACETS, total = 1 } = {}) {
  useAuth.mockReturnValue({ isAdmin: false, identity: null, logout: vi.fn() });
  const pedidos = [];
  globalThis.fetch = vi.fn().mockImplementation((url, init) => {
    const u = String(url);
    if (u.includes('/api/data')) {
      pedidos.push({ u: decodeURIComponent(u), signal: init?.signal });
      return Promise.resolve(json({
        data: { productos: total ? [{ url: 'a', nombre: 'a' }] : [], meta: {} },
        page: { number: 0, size: 48, total, totalPages: 1 },
      }));
    }
    if (u.includes('/api/facets')) return Promise.resolve(json({ data: facets }));
    const hallada = Object.entries(RESPUESTAS).find(([ruta]) => u.includes(ruta));
    return Promise.resolve(json(hallada ? hallada[1] : { data: null }));
  });
  render(
    <MemoryRouter initialEntries={['/catalogo']}>
      <Routes>
        <Route element={<AppLayout />}><Route path="/catalogo" element={<CatalogoPanelRoute />} /></Route>
      </Routes>
    </MemoryRouter>,
  );
  return pedidos;
}

const boton = nombre => screen.findByRole('button', { name: nombre });

async function abrir(nombre) {
  fireEvent.click(await boton(nombre));
  const dialogo = await screen.findByRole('dialog');
  await within(dialogo).findByRole('button', { name: /^Ver \d.* productos?$/ });
  return within(dialogo);
}

const casilla = (panel, nombre) => panel.getByRole('checkbox', { name: new RegExp(`^${nombre} ?[\\d.]+$`) });
const ultimo = pedidos => pedidos.at(-1).u;

function simularMovil() {
  window.matchMedia = () => ({ matches: false, addEventListener: () => {}, removeEventListener: () => {} });
}

describe('catalog filters', () => {
  afterEach(() => { delete window.matchMedia; });

  it('reaches every category of every rubro', async () => {
    preparar();
    const panel = await abrir(/^Categoría/);
    const vistas = new Set();
    for (const rubro of ['Indumentaria', 'Hogar', 'Construcción', 'Deporte']) {
      fireEvent.click(panel.getByRole('button', { name: new RegExp(`^${rubro}`) }));
      const mas = panel.queryByRole('button', { name: /^Ver las/ });
      if (mas) fireEvent.click(mas);
      for (const { categoria } of FACETS.arbolCategorias) {
        const hay = panel.queryAllByRole('checkbox', { name: new RegExp(`^${categoria} ?[\\d.]+$`) }).length
          || panel.queryAllByRole('button', { name: new RegExp(`^${categoria} [\\d.]+$`) }).length;
        if (hay) vistas.add(categoria);
      }
    }
    expect([...vistas].sort()).toEqual([...new Set(FACETS.arbolCategorias.map(c => c.categoria))].sort());
  });

  it('shows Ver las N when a rubro has more than the first slice, and reveals the rest', async () => {
    const arbolCategorias = Array.from({ length: 30 }, (_, i) => ({ categoria: `Mueble ${i}`, rubro: 'hogar', n: 100 - i }));
    preparar({ facets: { arbolCategorias } });
    const panel = await abrir(/^Categoría/);

    expect(panel.getAllByRole('checkbox')).toHaveLength(21);
    fireEvent.click(panel.getByRole('button', { name: 'Ver las 30' }));
    expect(panel.getAllByRole('checkbox')).toHaveLength(30);
  });

  it('browsing a rubro does not filter', async () => {
    const pedidos = preparar();
    const panel = await abrir(/^Categoría/);
    fireEvent.click(panel.getByRole('button', { name: /^Hogar/ }));
    await new Promise(r => setTimeout(r, 300));

    expect(pedidos).toHaveLength(1);
    expect(casilla(panel, 'Placard')).toBeInTheDocument();
  });

  it('groups rapid toggles into one request', async () => {
    const pedidos = preparar();
    const panel = await abrir(/^Categoría/);
    fireEvent.click(casilla(panel, 'Zapatilla'));
    fireEvent.click(casilla(panel, 'Remera'));
    fireEvent.click(casilla(panel, 'Pantalón'));
    expect(pedidos).toHaveLength(1);

    await waitFor(() => expect(pedidos).toHaveLength(2));
    await new Promise(r => setTimeout(r, 350));
    expect(pedidos).toHaveLength(2);
    expect(ultimo(pedidos)).toContain('categoria=Zapatilla&categoria=Remera');
  });

  it('offers subcategories only for one category and drops them when the selection changes', async () => {
    const pedidos = preparar();
    const panel = await abrir(/^Categoría/);
    fireEvent.click(casilla(panel, 'Remera'));
    fireEvent.click(panel.getByRole('button', { name: /^Oversize/ }));
    await waitFor(() => expect(ultimo(pedidos)).toContain('subCategoria=Oversize'));

    fireEvent.click(casilla(panel, 'Zapatilla'));
    expect(panel.queryByText(/^Subcategorías de/)).not.toBeInTheDocument();
    await waitFor(() => expect(ultimo(pedidos)).toContain('categoria=Zapatilla'));
    expect(ultimo(pedidos)).not.toContain('subCategoria');
  });

  it('picks a subcategory from the search, and suggests on no match', async () => {
    const pedidos = preparar();
    const panel = await abrir(/^Categoría/);
    const campo = panel.getByRole('searchbox');
    fireEvent.change(campo, { target: { value: 'basica' } });
    fireEvent.click(panel.getByRole('checkbox', { name: /^Básica\s*en Remera/ }));
    await waitFor(() => expect(ultimo(pedidos)).toContain('categoria=Remera&subCategoria=Básica'));

    fireEvent.change(campo, { target: { value: 'zapatlla' } });
    fireEvent.click(panel.getByRole('button', { name: 'Zapatilla' }));
    expect(campo).toHaveValue('Zapatilla');
  });

  it('reaches every brand through the letters', async () => {
    preparar();
    const panel = await abrir(/^Marca/);
    const vistas = new Set();
    for (const letra of panel.getAllByRole('button', { name: /^[A-Z#]$/ })) {
      if (letra.disabled) continue;
      fireEvent.click(letra);
      panel.getAllByRole('checkbox').forEach(c => vistas.add(c.closest('label').textContent.replace(/[\d.]+$/, '')));
    }
    expect([...vistas].sort()).toEqual(Object.keys(FACETS.marcas).sort());
  });

  it('shows applied chips, removes one and clears them all', async () => {
    const pedidos = preparar();
    const panel = await abrir(/^Marca/);
    fireEvent.click(panel.getByRole('button', { name: /^Nike,/ }));
    fireEvent.click(panel.getByRole('button', { name: /^Puma,/ }));
    fireEvent.click(panel.getByRole('button', { name: /^Ver / }));

    fireEvent.click(await boton('Quitar Nike'));
    await waitFor(() => expect(ultimo(pedidos)).toContain('marca=Puma'));
    expect(ultimo(pedidos)).not.toContain('Nike');

    fireEvent.click(screen.getByRole('button', { name: 'Limpiar todo' }));
    expect(screen.queryByRole('button', { name: 'Quitar Puma' })).not.toBeInTheDocument();
    await waitFor(() => expect(ultimo(pedidos)).not.toContain('marca='));
  });

  it('closes with Escape and returns the focus to its pill', async () => {
    preparar();
    for (const nombre of [/^Categoría/, /^Marca/, /^Más filtros/]) {
      const pildora = await boton(nombre);
      pildora.focus();
      await abrir(nombre);
      expect(pildora).toHaveClass('fil-pildora-abierta');
      await userEvent.keyboard('{Escape}');

      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
      expect(pildora).toHaveFocus();
      expect(pildora).not.toHaveClass('fil-pildora-abierta');
    }
  });

  it('sends the same API parameters from Más filtros', async () => {
    const pedidos = preparar();
    const panel = await abrir(/^Más filtros/);
    for (const nombre of [/Mínimo histórico/, 'Premium', 'Fútbol', 'Capucha', 'Oversize', 'Liso', '42', /Ropa para entrenar/, /Packs y combos/]) {
      const rol = String(nombre).includes('entrenar') || String(nombre).includes('Packs') ? 'switch' : 'button';
      fireEvent.click(panel.getByRole(rol, { name: nombre }));
    }
    await waitFor(() => expect(ultimo(pedidos)).toContain('pack=true'));
    for (const parametro of ['badge=all_time_low', 'segment=premium', 'deporte=futbol', 'escote=capucha', 'fit=oversize', 'estampado=liso', 'talle=42', 'gymrat=true']) {
      expect(ultimo(pedidos)).toContain(parametro);
    }

    fireEvent.click(panel.getByRole('button', { name: 'Limpiar' }));
    await waitFor(() => expect(ultimo(pedidos)).not.toContain('pack=true'));
    expect(ultimo(pedidos)).not.toMatch(/badge|segment|deporte|escote|fit|estampado|talle|gymrat/);
  });

  it('keeps every sport and size reachable', async () => {
    preparar();
    const panel = await abrir(/^Más filtros/);
    expect(panel.queryByRole('button', { name: 'Rugby' })).not.toBeInTheDocument();
    fireEvent.click(panel.getByRole('button', { name: 'Ver 2 más' }));
    expect(panel.getByRole('button', { name: 'Rugby' })).toBeInTheDocument();

    fireEvent.click(panel.getByRole('button', { name: 'Ver los 4 talles' }));
    expect(panel.getByRole('button', { name: '28' })).toBeInTheDocument();
    fireEvent.click(panel.getByRole('button', { name: 'Ver otros talles (1)' }));
    expect(panel.getByRole('button', { name: '2 años' })).toBeInTheDocument();
    fireEvent.click(panel.getByRole('button', { name: 'Ropa' }));
    expect(panel.getByRole('button', { name: 'XL' })).toBeInTheDocument();
  });

  it('commits the price from the fields and from the keyboard handles', async () => {
    const pedidos = preparar();
    const panel = await abrir(/^Más filtros/);
    const desde = panel.getByRole('textbox', { name: 'Desde' });
    fireEvent.change(desde, { target: { value: '80000' } });
    fireEvent.blur(desde);
    await waitFor(() => expect(ultimo(pedidos)).toContain('precioMin=80000'));

    const maximo = panel.getByRole('slider', { name: 'Precio máximo' });
    fireEvent.change(maximo, { target: { value: '70' } });
    fireEvent.keyUp(maximo, { key: 'ArrowLeft' });
    await waitFor(() => expect(ultimo(pedidos)).toContain('precioMax='));
    expect(ultimo(pedidos)).toContain('precioMin=80000');
  });

  it('does not empty the grid on a price field left unchanged', async () => {
    const pedidos = preparar();
    const panel = await abrir(/^Más filtros/);
    fireEvent.blur(panel.getByRole('textbox', { name: 'Hasta' }));
    await new Promise(r => setTimeout(r, 300));
    expect(pedidos).toHaveLength(1);
  });

  it('offers removable filters when nothing matches', async () => {
    preparar({ total: 0 });
    const panel = await abrir(/^Marca/);
    fireEvent.click(panel.getByRole('button', { name: /^Nike,/ }));
    fireEvent.click(panel.getByRole('button', { name: /^Ver / }));

    expect(await screen.findByText('Ningún producto cumple con todo')).toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: 'Quitar Nike' })).toHaveLength(2);
  });

  it('does not crash without the new facet fields', async () => {
    preparar({ facets: { categorias: { Remera: 3 } } });
    const panel = await abrir(/^Categoría/);
    expect(casilla(panel, 'Remera')).toBeInTheDocument();
    await userEvent.keyboard('{Escape}');

    const mas = await abrir(/^Más filtros/);
    expect(mas.queryByRole('slider')).not.toBeInTheDocument();
    expect(mas.getByRole('textbox', { name: 'Desde' })).toBeInTheDocument();
    expect(mas.queryByText('Deporte')).not.toBeInTheDocument();
  });

  it('on a phone drills into a rubro, puts gender in Más filtros and collapses Gama', async () => {
    simularMovil();
    const pedidos = preparar();
    expect(screen.queryByRole('button', { name: 'Hombre' })).not.toBeInTheDocument();
    const panel = await abrir(/^Categoría/);
    fireEvent.click(panel.getByRole('button', { name: /^Indumentaria/ }));
    fireEvent.click(panel.getByRole('button', { name: 'Arriba' }));
    expect(casilla(panel, 'Remera')).toBeInTheDocument();
    fireEvent.click(panel.getByRole('button', { name: 'Volver a los rubros' }));
    expect(panel.getByRole('button', { name: /^Hogar/ })).toBeInTheDocument();
    fireEvent.click(panel.getByRole('button', { name: 'Cerrar' }));

    const mas = await abrir(/^Más filtros/);
    fireEvent.click(mas.getByRole('button', { name: 'Hombre' }));
    await waitFor(() => expect(ultimo(pedidos)).toContain('genero=hombre'));
    expect(mas.queryByRole('button', { name: 'Premium' })).not.toBeInTheDocument();
    fireEvent.click(mas.getByRole('button', { name: /^Gama/ }));
    expect(mas.getByRole('button', { name: 'Premium' })).toBeInTheDocument();
  });

  it('closes the sheet when the handle is dragged down', async () => {
    simularMovil();
    preparar();
    await abrir(/^Marca/);
    const asa = screen.getByTestId('asa');
    const dedo = clientY => ({ touches: [{ clientX: 0, clientY }], changedTouches: [{ clientX: 0, clientY }] });
    fireEvent.touchStart(asa, dedo(100));
    fireEvent.touchMove(asa, dedo(400));
    fireEvent.touchEnd(asa, dedo(400));
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
  });
});

describe('filter requests', () => {
  it('aborts the previous request when a filter changes', async () => {
    useAuth.mockReturnValue({ isAdmin: false, identity: null, logout: vi.fn() });
    const señales = [];
    globalThis.fetch = vi.fn().mockImplementation((url, init) => {
      const u = String(url);
      if (u.includes('/api/data')) {
        señales.push(init.signal);
        return new Promise((_, rechazar) => init.signal.addEventListener('abort',
          () => rechazar(new DOMException('aborted', 'AbortError'))));
      }
      if (u.includes('/api/facets')) return Promise.resolve(json({ data: FACETS }));
      const hallada = Object.entries(RESPUESTAS).find(([ruta]) => u.includes(ruta));
      return Promise.resolve(json(hallada ? hallada[1] : { data: null }));
    });
    render(
      <MemoryRouter initialEntries={['/catalogo']}>
        <Routes>
          <Route element={<AppLayout />}><Route path="/catalogo" element={<CatalogoPanelRoute />} /></Route>
        </Routes>
      </MemoryRouter>,
    );
    const panel = await abrir(/^Categoría/);
    expect(señales).toHaveLength(1);
    expect(señales[0].aborted).toBe(false);

    fireEvent.click(casilla(panel, 'Remera'));
    expect(señales[0].aborted).toBe(true);
    await waitFor(() => expect(señales).toHaveLength(2));
    expect(señales[1].aborted).toBe(false);
  });
});

describe('reducer', () => {
  const estado = { categorias: ['Remera'], subCategoria: ['Oversize'], prods: [], pag: 1 };

  it('clears subcategories when the categories change', () => {
    expect(appLayoutReducer(estado, { type: 'TOGGLE_CAT', v: 'Buzo' }).subCategoria).toEqual([]);
    expect(appLayoutReducer(estado, { type: 'SET_FILTER', payload: { categorias: [] } }).subCategoria).toEqual([]);
    expect(appLayoutReducer(estado, { type: 'SET_FILTER', payload: { categorias: ['Buzo'], subCategoria: ['x'] } }).subCategoria).toEqual(['x']);
  });

  it('ignores a filter that changes nothing', () => {
    expect(appLayoutReducer(estado, { type: 'SET_FILTER', payload: { pag: 1 } })).toBe(estado);
  });
});
