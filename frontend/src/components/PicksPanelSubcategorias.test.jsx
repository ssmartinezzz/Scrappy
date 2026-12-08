import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { renderPicks } from '@/test/renderPicks';
import { fetchMejores, fetchMejoresPicks } from '@/api';

vi.mock('@/api', async importOriginal => ({
  ...(await importOriginal()),
  fetchMejores: vi.fn(),
  fetchMejoresPicks: vi.fn(),
}));

const pick = (nombre, sub) => ({
  tipo: 'top', label: 'Buena compra', nombre, precio: 1000, url: `https://t/${nombre}`, img: '',
  ...(sub ? { subCategoria: sub } : {}),
});

const almacenamiento = {
  categoria: 'Almacenamiento', count: 4, rubro: 'tecnologia', imgCat: '', mediana: 1000,
  picks: [pick('Disco A', 'ssd'), pick('Disco B', 'hdd'), pick('Disco C', 'ssd'), pick('Disco D')],
  subCategorias: [
    { valor: 'hdd', etiqueta: 'HDD', count: 1 },
    { valor: 'ssd', etiqueta: 'SSD', count: 2 },
  ],
};
const teclado = {
  categoria: 'Teclado', count: 2, rubro: 'tecnologia', imgCat: '', mediana: 1000,
  picks: [pick('Teclado A', 'inalámbrico'), pick('Teclado B', 'mecánico')],
  subCategorias: [
    { valor: 'inalámbrico', etiqueta: 'Inalámbrico', count: 1 },
    { valor: 'mecánico', etiqueta: 'Mecánico', count: 1 },
  ],
};
const gabinete = { categoria: 'Gabinete', count: 1, rubro: 'tecnologia', imgCat: '', mediana: 1000, picks: [pick('Caja A')] };
const remera = { categoria: 'Remera', count: 1, rubro: 'indumentaria', imgCat: '', mediana: 1000, picks: [pick('Remera A')] };

const ruta = () => screen.getByTestId('ruta').textContent;

beforeEach(() => {
  vi.clearAllMocks();
  window.matchMedia = vi.fn().mockImplementation(query => ({
    matches: true, media: query, addEventListener: vi.fn(), removeEventListener: vi.fn(),
    addListener: vi.fn(), removeListener: vi.fn(),
  }));
  window.IntersectionObserver = class {
    constructor(cb) { this.cb = cb; }
    observe() { this.cb([{ isIntersecting: true }]); }
    disconnect() {}
  };
  fetchMejores.mockImplementation(async rubro => {
    if (rubro === 'tecnologia') return [almacenamiento, teclado, gabinete];
    return [remera];
  });
  fetchMejoresPicks.mockImplementation(async (categoria, { subCategoria = '' } = {}) => {
    const cat = [almacenamiento, teclado, gabinete, remera].find(c => c.categoria === categoria);
    const picks = (cat?.picks || []).filter(p => !subCategoria || p.subCategoria === subCategoria);
    return { picks, nextCursor: null, total: picks.length };
  });
});

describe('PicksPanel — sub-category level of the URL', () => {
  it('selects the chip and filters from a deep link', async () => {
    renderPicks('/picks/tecnologia/almacenamiento/ssd');

    expect(await screen.findByText('Disco A')).toBeInTheDocument();
    expect(screen.getByText('Disco C')).toBeInTheDocument();
    expect(screen.queryByText('Disco B')).not.toBeInTheDocument();
    expect(screen.queryByText('Disco D')).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'SSD' })).toHaveClass('active');
    expect(ruta()).toBe('/picks/tecnologia/almacenamiento/ssd');
  });

  it('asks the server for the deep-linked sub, switches it with the chip and drops it on Todos', async () => {
    const user = userEvent.setup();
    renderPicks('/picks/tecnologia/almacenamiento/hdd');

    expect(await screen.findByText('Disco B')).toBeInTheDocument();
    expect(fetchMejoresPicks).toHaveBeenCalledWith('Almacenamiento', expect.objectContaining({ subCategoria: 'hdd', cursor: null }));
    expect(fetchMejoresPicks).not.toHaveBeenCalledWith('Almacenamiento', expect.objectContaining({ subCategoria: 'ssd' }));
    expect(screen.getByText(/^1 producto ·/)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'SSD' }));
    expect(await screen.findByText('Disco A')).toBeInTheDocument();
    expect(fetchMejoresPicks).toHaveBeenCalledWith('Almacenamiento', expect.objectContaining({ subCategoria: 'ssd', cursor: null }));
    expect(screen.queryByText('Disco B')).not.toBeInTheDocument();

    fetchMejoresPicks.mockClear();
    await user.click(screen.getByRole('button', { name: 'Todos' }));
    expect(await screen.findByText('Disco D')).toBeInTheDocument();
    expect(screen.getByText('Disco B')).toBeInTheDocument();
    expect(fetchMejoresPicks).toHaveBeenCalled();
    for (const [, opts] of fetchMejoresPicks.mock.calls) expect(opts.subCategoria || '').toBe('');
  });

  it('navigates when a chip is clicked and Todos goes back to the category URL', async () => {
    const user = userEvent.setup();
    renderPicks('/picks/tecnologia/almacenamiento');

    await user.click(await screen.findByRole('button', { name: 'HDD' }));
    expect(ruta()).toBe('/picks/tecnologia/almacenamiento/hdd');
    await waitFor(() => expect(screen.queryByText('Disco A')).not.toBeInTheDocument());
    expect(screen.getByText('Disco B')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Todos' }));
    expect(ruta()).toBe('/picks/tecnologia/almacenamiento');
    expect(await screen.findByText('Disco D')).toBeInTheDocument();
  });

  it('round-trips an accented sub-category through its slug', async () => {
    const user = userEvent.setup();
    renderPicks('/picks/tecnologia/teclado');

    await user.click(await screen.findByRole('button', { name: 'Inalámbrico' }));
    expect(ruta()).toBe('/picks/tecnologia/teclado/inalambrico');
    expect(screen.getByText('Teclado A')).toBeInTheDocument();
    expect(screen.queryByText('Teclado B')).not.toBeInTheDocument();
  });

  it('opens an accented sub cold from its slug', async () => {
    renderPicks('/picks/tecnologia/teclado/inalambrico');

    expect(await screen.findByText('Teclado A')).toBeInTheDocument();
    expect(screen.queryByText('Teclado B')).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Inalámbrico' })).toHaveClass('active');
  });

  it('replaces an unknown sub slug with the category URL and shows everything', async () => {
    renderPicks('/picks/tecnologia/almacenamiento/zzz');

    await waitFor(() => expect(ruta()).toBe('/picks/tecnologia/almacenamiento'));
    expect(await screen.findByText('Disco D')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Todos' })).toHaveClass('active');
  });

  it('drops a sub slug on a category without chips', async () => {
    renderPicks('/picks/tecnologia/gabinete/ssd');

    await waitFor(() => expect(ruta()).toBe('/picks/tecnologia/gabinete'));
    expect(await screen.findByText('Caja A')).toBeInTheDocument();
  });

  it('leaves gymrat routes without a sub level', async () => {
    renderPicks('/picks/gymrat/mujer/remera');

    expect(await screen.findByRole('heading', { name: 'Remera' })).toBeInTheDocument();
    expect(ruta()).toBe('/picks/gymrat/mujer/remera');
    expect(screen.queryByRole('group', { name: 'Subcategoría' })).not.toBeInTheDocument();
  });
});
