import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import PicksPanel from '@/components/PicksPanel';
import { fetchMejores, fetchMejoresPicks } from '@/api';

vi.mock('@/api', async importOriginal => ({
  ...(await importOriginal()),
  fetchMejores: vi.fn(),
  fetchMejoresPicks: vi.fn(),
}));

const pick = (nombre, deporte, sub) => ({
  tipo: 'top', label: 'Buena compra', nombre, precio: 1000, url: `https://t/${nombre}`, img: '', deporte,
  ...(sub ? { subCategoria: sub } : {}),
});

const calza = {
  categoria: 'Calza', count: 4, rubro: 'indumentaria', imgCat: '', mediana: 1000,
  picks: [pick('Calza A', 'running'), pick('Calza B', 'futbol'), pick('Calza C', 'running', 'térmica'), pick('Calza D')],
  subCategorias: [{ valor: 'térmica', etiqueta: 'Térmica', count: 1 }],
  deportes: [{ valor: 'running', count: 2 }, { valor: 'futbol', count: 1 }],
};
const remera = { categoria: 'Remera', count: 1, rubro: 'indumentaria', imgCat: '', mediana: 1000, picks: [pick('Remera A')] };

function Ruta() {
  const { pathname, search } = useLocation();
  return <output data-testid="ruta">{pathname + search}</output>;
}

const renderizar = ruta => render(
  <MemoryRouter initialEntries={[ruta]}>
    <Routes>
      <Route path="/picks/*" element={<><PicksPanel /><Ruta /></>} />
    </Routes>
  </MemoryRouter>,
);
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
  fetchMejores.mockImplementation(async () => [calza, remera]);
  fetchMejoresPicks.mockImplementation(async (categoria, { subCategoria = '', deporte = '' } = {}) => {
    const cat = [calza, remera].find(c => c.categoria === categoria);
    const picks = (cat?.picks || [])
      .filter(p => !subCategoria || p.subCategoria === subCategoria)
      .filter(p => !deporte || p.deporte === deporte);
    return { picks, nextCursor: null, total: picks.length };
  });
});

describe('PicksPanel — deporte filter', () => {
  it('shows a chip per sport with its label and count, and none on a category without sports', async () => {
    renderizar('/picks/indumentaria/calza');

    const fila = await screen.findByRole('group', { name: 'Deporte' });
    expect(fila.querySelectorAll('button')).toHaveLength(3);
    expect(screen.getByRole('button', { name: 'Running (2)' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Fútbol (1)' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Todos los deportes' })).toHaveClass('active');
  });

  it('renders no sport row for a category the server sent without sports', async () => {
    renderizar('/picks/indumentaria/remera');

    expect(await screen.findByText('Remera A')).toBeInTheDocument();
    expect(screen.queryByRole('group', { name: 'Deporte' })).not.toBeInTheDocument();
  });

  it('asks the server for the sport, keeps it in the URL query and drops it on Todos los deportes', async () => {
    const user = userEvent.setup();
    renderizar('/picks/indumentaria/calza');

    await user.click(await screen.findByRole('button', { name: 'Running (2)' }));
    expect(ruta()).toBe('/picks/indumentaria/calza?deporte=running');
    expect(await screen.findByText('Calza C')).toBeInTheDocument();
    expect(screen.queryByText('Calza B')).not.toBeInTheDocument();
    expect(screen.queryByText('Calza D')).not.toBeInTheDocument();
    expect(fetchMejoresPicks).toHaveBeenCalledWith('Calza', expect.objectContaining({ deporte: 'running', cursor: null }));
    expect(screen.getByText(/^2 productos ·/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Running (2)' })).toHaveClass('active');

    fetchMejoresPicks.mockClear();
    await user.click(screen.getByRole('button', { name: 'Todos los deportes' }));
    expect(ruta()).toBe('/picks/indumentaria/calza');
    expect(await screen.findByText('Calza D')).toBeInTheDocument();
    for (const [, opts] of fetchMejoresPicks.mock.calls) expect(opts.deporte || '').toBe('');
  });

  it('opens cold from a deep link and combines with a sub chip without losing the sport', async () => {
    const user = userEvent.setup();
    renderizar('/picks/indumentaria/calza?deporte=running');

    expect(await screen.findByText('Calza A')).toBeInTheDocument();
    expect(screen.queryByText('Calza B')).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Térmica' }));
    expect(ruta()).toBe('/picks/indumentaria/calza/termica?deporte=running');
    await waitFor(() => expect(screen.queryByText('Calza A')).not.toBeInTheDocument());
    expect(screen.getByText('Calza C')).toBeInTheDocument();
    expect(fetchMejoresPicks).toHaveBeenCalledWith('Calza', expect.objectContaining({ subCategoria: 'térmica', deporte: 'running' }));
  });

  it('drops a sport the category does not offer', async () => {
    renderizar('/picks/indumentaria/calza?deporte=golf');

    await waitFor(() => expect(ruta()).toBe('/picks/indumentaria/calza'));
    expect(await screen.findByText('Calza D')).toBeInTheDocument();
  });
});
