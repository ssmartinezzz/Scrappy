import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { renderPicks, simularNavegadorDePicks } from '@/test/renderPicks';
import { fetchMejores, fetchMejoresPicks } from '@/api';

vi.mock('@/api', async importOriginal => ({
  ...(await importOriginal()),
  fetchMejores: vi.fn(),
  fetchMejoresPicks: vi.fn(),
}));

const cat = (categoria, count, subs) => ({
  categoria, count, imgCat: '', mediana: 1000,
  picks: [{ tipo: 'valor', nombre: `Pick ${categoria}`, precio: 1000, url: `https://t/${categoria}`, img: '' }],
  ...(subs ? { subCategorias: subs.map(([etiqueta, n]) => ({ valor: etiqueta.toLowerCase(), etiqueta, count: n })) } : {}),
});

const POR_RUBRO = {
  tecnologia: [cat('Otros', 900), cat('Auricular', 5), cat('Notebook', 30, [['Oficina', 20], ['Gamer', 10]])],
  electrodomesticos: [cat('Heladera', 12, [['Freezer', 3]])],
};

const ruta = () => screen.getByTestId('ruta').textContent;
const buscador = () => screen.getByRole('searchbox');

beforeEach(() => {
  vi.resetAllMocks();
  simularNavegadorDePicks();
  fetchMejores.mockImplementation(async rubro => POR_RUBRO[rubro] || []);
  fetchMejoresPicks.mockResolvedValue({ picks: [], nextCursor: null, total: 0 });
});

describe('PicksPanel — search inside a rubro', () => {
  it('says there is no match instead of crashing, and clears the search', async () => {
    const user = userEvent.setup();
    renderPicks('/picks/tecnologia');
    await screen.findByText('Notebook');

    await user.type(buscador(), 'zzz');
    expect(screen.getByText('No hay “zzz” en Tecnología')).toBeInTheDocument();
    expect(screen.queryByText('Notebook')).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Borrar búsqueda' }));
    expect(screen.getByText('Notebook')).toBeInTheDocument();
    expect(buscador()).toHaveValue('');
  });

  it('finds a category by its type and opens that type from the shortcut', async () => {
    const user = userEvent.setup();
    renderPicks('/picks/tecnologia');
    await screen.findByText('Notebook');

    await user.type(buscador(), 'gamer');
    expect(screen.getByText('1 categoría con “gamer”')).toBeInTheDocument();
    expect(screen.queryByText('Auricular')).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /^Gamer 10/ }));
    expect(ruta()).toBe('/picks/tecnologia/notebook/gamer');
  });

  it('offers the match of another rubro and opens it there', async () => {
    const user = userEvent.setup();
    renderPicks('/picks/tecnologia');
    await screen.findByText('Notebook');

    await user.type(buscador(), 'heladera');
    const otros = await screen.findByRole('region', { name: 'También en otros rubros' });
    await user.click(within(otros).getByRole('button', { name: 'Heladera en Electrodomésticos' }));
    expect(ruta()).toBe('/picks/electrodomesticos/heladera');
  });

  it('keeps the search when coming back from a category', async () => {
    const user = userEvent.setup();
    renderPicks('/picks/tecnologia?q=note');
    await user.click(await screen.findByText('Notebook'));
    await user.click(await screen.findByRole('button', { name: 'Volver a Tecnología' }));

    await waitFor(() => expect(buscador()).toHaveValue('note'));
    expect(screen.queryByText('Auricular')).not.toBeInTheDocument();
  });
});

describe('PicksPanel — order', () => {
  it('lists the biggest categories first by default, with Otros last', async () => {
    renderPicks('/picks/tecnologia');
    await screen.findByText('Notebook');
    const titulos = screen.getAllByRole('heading', { level: 2 }).map(h => h.textContent);
    expect(titulos).toEqual(['Notebook', 'Auricular', 'Otros']);
  });

  it('reads the order from the URL', async () => {
    renderPicks('/picks/tecnologia?orden=nombre');
    await screen.findByText('Notebook');
    const titulos = screen.getAllByRole('heading', { level: 2 }).map(h => h.textContent);
    expect(titulos).toEqual(['Auricular', 'Notebook', 'Otros']);
  });
});

describe('PicksPanel — rubros landing', () => {
  it('opens a category from the shortcut of its rubro card', async () => {
    const user = userEvent.setup();
    renderPicks();
    await user.click(await screen.findByRole('button', { name: 'Heladera' }));
    expect(ruta()).toBe('/picks/electrodomesticos/heladera');
  });

  it('searches every rubro', async () => {
    const user = userEvent.setup();
    renderPicks();
    await screen.findByRole('button', { name: 'Heladera' });

    await user.type(buscador(), 'freezer');
    await user.click(screen.getByRole('button', { name: /^Freezer 3/ }));
    expect(ruta()).toBe('/picks/electrodomesticos/heladera/freezer');
  });

  it('shows the empty state when no rubro matches', async () => {
    const user = userEvent.setup();
    renderPicks();
    await screen.findByRole('button', { name: 'Heladera' });
    await user.type(buscador(), 'zzz');
    expect(screen.getByText('No hay “zzz” en ningún rubro')).toBeInTheDocument();
  });
});
