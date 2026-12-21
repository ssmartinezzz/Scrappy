import { act, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import OportunidadesBadgePage from './OportunidadesBadgePage';
import { addFavorito, fetchData, removeFavorito } from '../api';
import { ALMOHADON, CAMISA, CAMISA_LINO, HORNO, LISTAS, STATS, TOTALES } from '../test/oportunidadesFixtures';

vi.mock('../api', async importOriginal => ({
  ...(await importOriginal()),
  fetchData: vi.fn(),
  addFavorito: vi.fn(),
  removeFavorito: vi.fn(),
}));

const Where = () => {
  const l = useLocation();
  return <div data-testid="where">{l.pathname + l.search}</div>;
};

function respuestaListado(f) {
  const productos = LISTAS[f.badge] ?? [];
  return { productos, meta: { total: TOTALES[f.badge] ?? productos.length, segmentosStats: STATS } };
}

function renderPage(url, props = {}) {
  const onProductClick = props.onProductClick ?? vi.fn();
  const { unmount } = render(
    <MemoryRouter initialEntries={[url]}>
      <Where />
      <Routes>
        <Route path="/analisis/oportunidades/:badge" element={<OportunidadesBadgePage onProductClick={onProductClick} {...props} />} />
        <Route path="/analisis/oportunidades" element={<div>panel</div>} />
      </Routes>
    </MemoryRouter>,
  );
  return { onProductClick, unmount };
}

const llamadas = () => fetchData.mock.calls.map(c => c[0]);

beforeEach(() => {
  vi.clearAllMocks();
  fetchData.mockImplementation(async f => respuestaListado(f));
  addFavorito.mockResolvedValue({});
  removeFavorito.mockResolvedValue({});
});

describe('OportunidadesBadgePage header and requests', () => {
  it('names the signal, counts its products and links back to the panel keeping the rubro', async () => {
    renderPage('/analisis/oportunidades/all_time_low?rubro=hogar');

    expect(await screen.findByRole('heading', { level: 1, name: 'Mínimo histórico' })).toBeInTheDocument();
    expect(await screen.findByText('5.866 productos en el precio más bajo que les vimos, o muy cerca.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Oportunidades' })).toHaveAttribute('href', '/analisis/oportunidades?rubro=hogar');
    expect(screen.getAllByRole('heading', { level: 1 })).toHaveLength(1);
  });

  it('opens in the order of its own signal and scoped to the rubro', async () => {
    renderPage('/analisis/oportunidades/verified_deal?rubro=hogar');
    await screen.findByText(CAMISA.nombre);

    expect(llamadas()[0]).toEqual({
      badge: 'verified_deal', rubro: 'hogar', excluirCategoria: ['Otros', 'Alimentos'], orden: 'desc_pct', page: 0, size: 48,
    });
    expect(screen.getByRole('combobox', { name: 'Ordenar por' })).toHaveValue('desc_pct');
    expect(screen.getByText('Ordenado por el descuento más grande')).toBeInTheDocument();
  });

  it('falls back to price ascending for a signal without an order of its own', async () => {
    renderPage('/analisis/oportunidades/trending');
    await screen.findByRole('heading', { level: 1, name: 'En demanda' });

    await waitFor(() => expect(llamadas()[0]).toMatchObject({ badge: 'trending', orden: 'precio_asc' }));
  });

  it('honours ?orden= and rewrites it from the select, dropping it when it is the default', async () => {
    const user = userEvent.setup();
    renderPage('/analisis/oportunidades/all_time_low?orden=precio_desc');
    await screen.findByText(CAMISA.nombre);
    expect(llamadas()[0]).toMatchObject({ orden: 'precio_desc' });
    expect(screen.getByRole('combobox', { name: 'Ordenar por' })).toHaveValue('precio_desc');

    await user.selectOptions(screen.getByRole('combobox', { name: 'Ordenar por' }), 'precio_asc');
    await waitFor(() => expect(screen.getByTestId('where').textContent).toBe('/analisis/oportunidades/all_time_low?orden=precio_asc'));
    await waitFor(() => expect(llamadas()).toContainEqual(expect.objectContaining({ orden: 'precio_asc', page: 0 })));

    await user.selectOptions(screen.getByRole('combobox', { name: 'Ordenar por' }), 'baja_historica');
    await waitFor(() => expect(screen.getByTestId('where').textContent).toBe('/analisis/oportunidades/all_time_low'));
    expect(within(screen.getByRole('combobox', { name: 'Ordenar por' })).getAllByRole('option').map(o => o.textContent))
      .toEqual(['Mayor baja primero', 'Menor precio primero', 'Mayor precio primero']);
  });

  it('changes the rubro through the chips keeping the order', async () => {
    const user = userEvent.setup();
    renderPage('/analisis/oportunidades/all_time_low?orden=precio_desc');
    await screen.findByText(CAMISA.nombre);

    await user.click(screen.getByRole('button', { name: 'Tecnología' }));

    await waitFor(() => expect(screen.getByTestId('where').textContent).toBe('/analisis/oportunidades/all_time_low?orden=precio_desc&rubro=tecnologia'));
    await waitFor(() => expect(llamadas()).toContainEqual(expect.objectContaining({ rubro: 'tecnologia', orden: 'precio_desc', page: 0 })));
    expect(screen.getByRole('button', { name: 'Tecnología' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('links back from a signal it does not know', async () => {
    renderPage('/analisis/oportunidades/inventada?rubro=hogar');

    expect(await screen.findByRole('heading', { level: 1, name: 'No conocemos esa señal' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Oportunidades' })).toHaveAttribute('href', '/analisis/oportunidades?rubro=hogar');
    expect(fetchData).not.toHaveBeenCalled();
  });
});

describe('OportunidadesBadgePage grid', () => {
  it('closes each card with the saving or the next signal and draws the price rule from the segment stats', async () => {
    renderPage('/analisis/oportunidades/all_time_low');
    const camisa = (await screen.findByRole('button', { name: new RegExp(CAMISA.nombre) })).closest('.card');
    const lino = screen.getByRole('button', { name: new RegExp(CAMISA_LINO.nombre) }).closest('.card');

    expect(within(camisa).getByText('Ahorrás $47.000')).toBeInTheDocument();
    expect(within(lino).getByText('Debajo del mercado', { selector: '.card-veredicto' })).toBeInTheDocument();
    expect(camisa.querySelector('.regla')).not.toBeNull();
    expect(screen.getByRole('button', { name: new RegExp(HORNO.nombre) }).closest('.card').querySelector('.regla')).toBeNull();
  });

  it('reflects the favourite and compare state it is given and makes both buttons work', async () => {
    const user = userEvent.setup();
    const onToggleFavorito = vi.fn();
    const onToggleComparar = vi.fn();
    renderPage('/analisis/oportunidades/all_time_low', {
      favoritos: [{ url: ALMOHADON.url }], comparar: [{ url: HORNO.url }], onToggleFavorito, onToggleComparar,
    });
    const almohadon = (await screen.findByRole('button', { name: new RegExp(ALMOHADON.nombre) })).closest('.card');
    const horno = screen.getByRole('button', { name: new RegExp(HORNO.nombre) }).closest('.card');

    expect(within(almohadon).getByRole('button', { name: 'Quitar de favoritos' })).toHaveAttribute('aria-pressed', 'true');
    expect(within(horno).getByRole('button', { name: 'Quitar del comparador' })).toHaveAttribute('aria-pressed', 'true');

    await user.click(within(horno).getByRole('button', { name: 'Agregar a favoritos' }));
    expect(addFavorito).toHaveBeenCalledWith({ url: HORNO.url, sitio: HORNO.sitio, nombre: HORNO.nombre });
    expect(onToggleFavorito).toHaveBeenCalledWith(expect.objectContaining({ url: HORNO.url }));
    await user.click(within(almohadon).getByRole('button', { name: 'Comparar' }));
    expect(onToggleComparar).toHaveBeenCalledWith(expect.objectContaining({ url: ALMOHADON.url }));
  });

  it('opens the detail of a product', async () => {
    const user = userEvent.setup();
    const { onProductClick } = renderPage('/analisis/oportunidades/all_time_low');

    await user.click(await screen.findByRole('button', { name: new RegExp(HORNO.nombre) }));

    expect(onProductClick).toHaveBeenCalledWith(expect.objectContaining({ url: HORNO.url }));
  });
});

describe('OportunidadesBadgePage failures and races', () => {
  it('shows the error with a working Reintentar and keeps the chips', async () => {
    const user = userEvent.setup();
    fetchData.mockResolvedValue(null);
    renderPage('/analisis/oportunidades/all_time_low');

    expect(await screen.findByRole('heading', { name: 'No pudimos cargar los productos' })).toBeInTheDocument();
    expect(screen.getByRole('group', { name: 'Rubro' })).toBeInTheDocument();

    fetchData.mockImplementation(async f => respuestaListado(f));
    await user.click(screen.getByRole('button', { name: 'Reintentar' }));

    expect(await screen.findByText(CAMISA.nombre)).toBeInTheDocument();
    expect(screen.queryByText(/No pudimos cargar/)).toBeNull();
  });

  it('treats a rejected request like a failed one', async () => {
    fetchData.mockRejectedValue(new Error('boom'));
    renderPage('/analisis/oportunidades/all_time_low');

    expect(await screen.findByRole('button', { name: 'Reintentar' })).toBeInTheDocument();
  });

  it('aborts the pending request when the rubro changes and when leaving the page', async () => {
    const user = userEvent.setup();
    fetchData.mockImplementation(() => new Promise(() => {}));
    const { unmount } = renderPage('/analisis/oportunidades/all_time_low?rubro=hogar');
    const abortados = () => fetchData.mock.calls.map(([, opciones]) => opciones.signal.aborted);
    await waitFor(() => expect(abortados()).toEqual([false]));

    await user.click(screen.getByRole('button', { name: 'Tecnología' }));
    await waitFor(() => expect(abortados()).toEqual([true, false]));

    unmount();
    expect(abortados()).toEqual([true, true]);
  });

  it('discards the answer of a rubro that is no longer selected', async () => {
    const user = userEvent.setup();
    const pendientes = {};
    fetchData.mockImplementation(f => new Promise(resolver => {
      (pendientes[f.rubro ?? 'todos'] ??= []).push(() => resolver({
        productos: [{ ...HORNO, url: `https://x/${f.rubro}`, nombre: `Producto de ${f.rubro ?? 'todos'}` }],
        meta: { total: 1 },
      }));
    }));
    renderPage('/analisis/oportunidades/all_time_low?rubro=hogar');
    await waitFor(() => expect(pendientes.hogar).toHaveLength(1));

    await user.click(screen.getByRole('button', { name: 'Tecnología' }));
    await waitFor(() => expect(pendientes.tecnologia).toHaveLength(1));
    await act(async () => { pendientes.tecnologia[0](); });
    expect(await screen.findByText('Producto de tecnologia')).toBeInTheDocument();
    await act(async () => { pendientes.hogar[0](); });

    expect(screen.getByText('Producto de tecnologia')).toBeInTheDocument();
    expect(screen.queryByText('Producto de hogar')).toBeNull();
  });
});
