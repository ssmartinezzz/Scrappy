import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, useLocation, useNavigate } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import MarcasPanel from '@/components/MarcasPanel';
import { fetchData, fetchMarcasBrowser } from '@/api';

vi.mock('@/api', async importOriginal => ({
  ...(await importOriginal()),
  fetchData: vi.fn(),
  fetchMarcasBrowser: vi.fn(),
}));

const prod = n => ({ url: `https://t/${n}`, nombre: `Producto ${n}`, precio: 1000 + n, img: '' });
const marca = { marca: 'Nike', count: 100, rubro: 'indumentaria', img: '', mediana: 1000, precioMin: 1, precioMax: 2, topCats: 'Remera', bestPick: null };

let observers;
beforeEach(() => {
  vi.resetAllMocks();
  observers = [];
  window.IntersectionObserver = class {
    constructor(cb) { this.cb = cb; observers.push(this); }
    observe() {}
    unobserve() {}
    disconnect() { this.gone = true; }
  };
  fetchMarcasBrowser.mockResolvedValue({ marcas: [marca], nextCursor: null, total: 1 });
});

let historial;
function Espia() {
  const location = useLocation();
  historial = { search: location.search, navigate: useNavigate() };
  return null;
}
const montar = (ruta = '/marcas', props = {}) => render(
  <MemoryRouter initialEntries={[ruta]}>
    <MarcasPanel onProductClick={() => {}} {...props} />
    <Espia />
  </MemoryRouter>,
);
const soloListado = (...paginas) => {
  const cola = [...paginas];
  fetchData.mockImplementation(async f => (f.badge ? { productos: [], meta: {} } : cola.shift()));
};
const pedidosDeListado = () => fetchData.mock.calls.filter(([f]) => !f.badge);

const enTarjeta = { selector: '.mar-tile-nombre' };

const tocarCentinela = async () => {
  await waitFor(() => expect(observers.some(o => !o.gone)).toBe(true));
  const vivo = observers.filter(o => !o.gone).at(-1);
  await act(async () => { vivo.cb([{ isIntersecting: true }]); });
};

describe('MarcasPanel — a brand shows ALL its products', () => {
  it('keeps loading keyset pages with the cursor while the backend returns nextCursor', async () => {
    soloListado(
      { productos: [prod(1), prod(2)], nextCursor: 'c1', meta: { total: 3 } },
      { productos: [prod(2), prod(3)], nextCursor: null, meta: {} },
    );
    const user = userEvent.setup();
    montar();

    await user.click(await screen.findByRole('button', { name: /Nike/ }));
    await screen.findByText('Producto 2');
    await tocarCentinela();
    await waitFor(() => expect(screen.getByText('Producto 3')).toBeInTheDocument());

    const [primera, segunda] = pedidosDeListado();
    expect(primera[0]).toEqual({ marca: 'Nike', size: 48, page: 0, orden: 'precio_asc' });
    expect(segunda[0]).toEqual({ marca: 'Nike', size: 48, orden: 'precio_asc', cursor: 'c1' });
    expect(screen.getAllByText('Producto 2')).toHaveLength(1);
    for (const vivo of observers.filter(o => !o.gone)) await act(async () => { vivo.cb([{ isIntersecting: true }]); });
    expect(pedidosDeListado()).toHaveLength(2);
  });
});

const nombrada = n => ({ ...marca, marca: n });

describe('MarcasPanel — the brand grid pages by keyset', () => {
  it('starts A-Z, offers A-Z first, and asks for the first page without a cursor', async () => {
    montar();

    await screen.findByText('Nike');
    expect(fetchMarcasBrowser).toHaveBeenCalledTimes(1);
    expect(fetchMarcasBrowser).toHaveBeenCalledWith(expect.objectContaining({ sort: 'nombre', rubro: '', q: '' }));
    expect(fetchMarcasBrowser.mock.calls[0][0].cursor).toBeFalsy();
    const opciones = screen.getAllByRole('option').map(o => o.textContent);
    expect(opciones[0]).toBe('A–Z');
    expect(screen.getByRole('combobox')).toHaveValue('nombre');
  });

  it('loads the next page with the cursor when the sentinel shows, without repeating brands', async () => {
    fetchMarcasBrowser
      .mockResolvedValueOnce({ marcas: [nombrada('Adidas'), nombrada('Bata')], nextCursor: 'c1', total: 3 })
      .mockResolvedValueOnce({ marcas: [nombrada('Bata'), nombrada('Zara')], nextCursor: null, total: 3 });
    montar();

    await screen.findByText('Bata', enTarjeta);
    await tocarCentinela();

    await screen.findByText('Zara', enTarjeta);
    expect(fetchMarcasBrowser).toHaveBeenLastCalledWith(expect.objectContaining({ sort: 'nombre', cursor: 'c1' }));
    expect(screen.getAllByText('Bata', enTarjeta)).toHaveLength(1);
    expect(observers.filter(o => !o.gone)).toHaveLength(0);
  });

  it('resets the list and drops the cursor when the sort changes', async () => {
    fetchMarcasBrowser
      .mockResolvedValueOnce({ marcas: [nombrada('Adidas')], nextCursor: 'c1', total: 2 })
      .mockResolvedValueOnce({ marcas: [nombrada('Puma')], nextCursor: null, total: 1 });
    const user = userEvent.setup();
    montar();
    await screen.findByText('Adidas', enTarjeta);

    await user.selectOptions(screen.getByRole('combobox'), 'precio_asc');

    await screen.findByText('Puma', enTarjeta);
    expect(screen.queryByText('Adidas', enTarjeta)).not.toBeInTheDocument();
    const ultima = fetchMarcasBrowser.mock.calls.at(-1)[0];
    expect(ultima.sort).toBe('precio_asc');
    expect(ultima.cursor).toBeFalsy();
  });

  it('ignores a response that arrives after the filters changed', async () => {
    let resolverVieja;
    fetchMarcasBrowser
      .mockImplementationOnce(() => new Promise(res => { resolverVieja = res; }))
      .mockResolvedValueOnce({ marcas: [nombrada('Nueva')], nextCursor: null, total: 1 });
    const user = userEvent.setup();
    montar();
    await user.selectOptions(screen.getByRole('combobox'), 'count');
    await screen.findByText('Nueva', enTarjeta);

    await act(async () => { resolverVieja({ marcas: [nombrada('Vieja')], nextCursor: null, total: 1 }); });

    expect(screen.queryByText('Vieja', enTarjeta)).not.toBeInTheDocument();
    expect(screen.getByText('Nueva', enTarjeta)).toBeInTheDocument();
  });
});

describe('MarcasPanel — the URL is the state', () => {
  const minimos = { productos: [prod(9)], meta: {} };

  it('opens a brand with a push, and browser back returns to the loaded grid', async () => {
    fetchData.mockResolvedValue({ productos: [prod(1)], nextCursor: null, meta: {} });
    const user = userEvent.setup();
    montar('/marcas?rubro=indumentaria');

    await user.click(await screen.findByRole('button', { name: /Nike/ }));
    expect(historial.search).toBe('?rubro=indumentaria&marca=Nike');
    expect(screen.getByRole('heading', { level: 1, name: 'Nike' })).toHaveFocus();
    const pedidos = fetchMarcasBrowser.mock.calls.length;

    await act(async () => { historial.navigate(-1); });

    expect(historial.search).toBe('?rubro=indumentaria');
    expect(screen.getByRole('heading', { level: 1, name: 'Marcas' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Nike/ })).toHaveFocus();
    expect(fetchMarcasBrowser).toHaveBeenCalledTimes(pedidos);
  });

  it('resolves a direct link ignoring case and asks products with the canonical name', async () => {
    fetchData.mockImplementation(async f => (f.badge ? minimos : { productos: [prod(1)], meta: {} }));
    montar('/marcas?marca=nIkE');

    expect(await screen.findByRole('heading', { level: 1, name: 'Nike' })).toBeInTheDocument();
    expect(fetchMarcasBrowser).toHaveBeenCalledWith({ marca: 'nike' });
    expect(await screen.findByRole('heading', { name: 'En su precio más bajo' })).toBeInTheDocument();
    expect(pedidosDeListado()[0][0].marca).toBe('Nike');
  });

  it('says so for an unknown brand, offers the way back and asks for no products', async () => {
    fetchMarcasBrowser.mockResolvedValueOnce({ marcas: [], nextCursor: null, total: 0 });
    const user = userEvent.setup();
    montar('/marcas?marca=zzz');

    await screen.findByRole('heading', { name: 'No encontramos esa marca' });
    expect(fetchData).not.toHaveBeenCalled();
    await user.click(screen.getByRole('button', { name: 'Marcas' }));
    expect(historial.search).toBe('');
    expect(await screen.findByRole('button', { name: /Nike/ })).toBeInTheDocument();
  });

  it('requests the chosen category and hides the lowest-price section when it is empty', async () => {
    soloListado({ productos: [prod(1)], meta: {} }, { productos: [prod(2)], meta: {} });
    const user = userEvent.setup();
    montar('/marcas?marca=nike');

    await user.click(await screen.findByRole('button', { name: 'Remera' }));

    await screen.findByText('Producto 2');
    expect(pedidosDeListado().at(-1)[0]).toEqual({ marca: 'Nike', categoria: 'Remera', size: 48, page: 0, orden: 'precio_asc' });
    expect(screen.queryByRole('heading', { name: 'En su precio más bajo' })).not.toBeInTheDocument();
  });
});

describe('MarcasPanel — an error is not an empty list', () => {
  it('shows the error with a retry that recovers', async () => {
    fetchMarcasBrowser.mockRejectedValueOnce(new Error('500'));
    const user = userEvent.setup();
    montar();

    await screen.findByRole('heading', { name: 'No pudimos cargar las marcas' });
    expect(screen.queryByText('Todavía no hay marcas')).not.toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Reintentar' }));
    expect(await screen.findByRole('button', { name: /Nike/ })).toBeInTheDocument();
  });

  it('keeps the tiles when a further page fails and retries it', async () => {
    fetchMarcasBrowser
      .mockResolvedValueOnce({ marcas: [nombrada('Adidas')], nextCursor: 'c1', total: 2 })
      .mockRejectedValueOnce(new Error('500'))
      .mockResolvedValueOnce({ marcas: [nombrada('Zara')], nextCursor: null, total: 2 });
    const user = userEvent.setup();
    montar();
    await screen.findByText('Adidas', enTarjeta);

    await tocarCentinela();
    await screen.findByText('No pudimos cargar más marcas.');
    expect(screen.getByText('Adidas', enTarjeta)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Reintentar' }));
    expect(await screen.findByText('Zara', enTarjeta)).toBeInTheDocument();
  });

  it('names what was searched and clears it', async () => {
    fetchMarcasBrowser.mockResolvedValueOnce({ marcas: [], nextCursor: null, total: 0 });
    const user = userEvent.setup();
    montar('/marcas?q=zzz');

    await screen.findByRole('heading', { name: 'No hay marcas con “zzz”' });
    await user.click(screen.getByRole('button', { name: 'Borrar búsqueda' }));
    expect(historial.search).toBe('');
    expect(screen.getByRole('searchbox', { name: 'Buscar una marca' })).toHaveValue('');
    expect(await screen.findByRole('button', { name: /Nike/ })).toBeInTheDocument();
  });

  it('writes the debounced search into the URL without adding history', async () => {
    const user = userEvent.setup();
    montar('/marcas');
    await screen.findByRole('button', { name: /Nike/ });

    await user.type(screen.getByRole('searchbox'), 'ni');

    await waitFor(() => expect(historial.search).toBe('?q=ni'));
    expect(fetchMarcasBrowser).toHaveBeenLastCalledWith({ rubro: '', sort: 'nombre', q: 'ni' });
  });
});
