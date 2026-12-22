import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import OportunidadesPanel from './OportunidadesPanel';
import { addFavorito, fetchData, removeFavorito } from '../api';
import {
  ADORNO, ALMOHADON, BALLERINAS, BASE, BOTINES, CAMISA, CAMISA_LINO, HORNO, LISTAS, TOTALES, VESTIDO, respuesta,
} from '../test/oportunidadesFixtures';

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

function renderPanel(url = '/analisis/oportunidades', props = {}) {
  const onProductClick = props.onProductClick ?? vi.fn();
  const utils = render(
    <MemoryRouter initialEntries={[url]}>
      <Where />
      <Routes>
        <Route path="/analisis/oportunidades" element={<OportunidadesPanel onProductClick={onProductClick} {...props} />} />
        <Route path="/analisis/oportunidades/:badge" element={<div>drill-down</div>} />
      </Routes>
    </MemoryRouter>,
  );
  return { ...utils, onProductClick };
}

const llamadas = () => fetchData.mock.calls.map(c => c[0]);
const ALCANCE = { excluirCategoria: ['Otros', 'Alimentos'] };

beforeEach(() => {
  vi.clearAllMocks();
  fetchData.mockImplementation(async f => respuesta(f));
  addFavorito.mockResolvedValue({});
  removeFavorito.mockResolvedValue({});
});

afterEach(() => {
  vi.useRealTimers();
});

describe('OportunidadesPanel requests', () => {
  it('asks for the four positive signals by their own order, 32 each, scoped to the rubro and the exclusions', async () => {
    renderPanel('/analisis/oportunidades?rubro=indumentaria');
    await screen.findByRole('heading', { name: 'Mínimo histórico' });

    const ordenes = { all_time_low: 'baja_historica', verified_deal: 'desc_pct', below_market: 'mercado_asc', price_dropping: 'baja_historica' };
    for (const [badge, orden] of Object.entries(ordenes)) {
      expect(llamadas()).toContainEqual({ badge, rubro: 'indumentaria', ...ALCANCE, orden, size: 32 });
    }
  });

  it('counts the other signals and the total inside the same rubro and exclusion', async () => {
    renderPanel('/analisis/oportunidades?rubro=indumentaria');
    await screen.findByRole('heading', { name: 'Mínimo histórico' });

    for (const badge of ['trending', 'above_market', 'fake_discount']) {
      expect(llamadas()).toContainEqual({ badge, rubro: 'indumentaria', ...ALCANCE, size: 1 });
    }
    expect(llamadas()).toContainEqual({ rubro: 'indumentaria', ...ALCANCE, size: 1 });
  });
});

describe('OportunidadesPanel content', () => {
  it('has one h1, the count of reviewed products and no date', async () => {
    renderPanel();
    expect(await screen.findByText('Revisamos 166.328 productos.')).toBeInTheDocument();

    expect(screen.getAllByRole('heading', { level: 1 })).toHaveLength(1);
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Oportunidades');
    expect(screen.queryByText(/\d{1,2}\/\d{1,2}/)).toBeNull();
    expect(screen.queryByText(/Precios del/)).toBeNull();
  });

  it('features the product that meets most signals, with the saving and each signal it meets', async () => {
    const { onProductClick } = renderPanel();
    const seccion = (await screen.findByRole('heading', { name: 'Donde coinciden más señales' })).closest('section');

    expect(within(seccion).getByRole('heading', { level: 3, name: CAMISA.nombre })).toBeInTheDocument();
    expect(within(seccion).getByText('$19.900')).toBeInTheDocument();
    expect(within(seccion).getByText('Ahorrás $47.000')).toBeInTheDocument();
    expect(within(seccion.querySelector('article')).getByText('-70%')).toBeInTheDocument();
    for (const titulo of ['Mínimo histórico', 'Descuento verificado', 'Debajo del mercado', 'Bajando de precio']) {
      expect(within(seccion).getAllByText(titulo).length).toBeGreaterThan(0);
    }
    expect(within(seccion).getByText('4 señales')).toBeInTheDocument();

    await userEvent.click(within(seccion).getByRole('button', { name: /Ver detalle/ }));
    expect(onProductClick).toHaveBeenCalledWith(expect.objectContaining({ url: CAMISA.url }));
  });

  it('lists the next best as rows that open the detail', async () => {
    const { onProductClick } = renderPanel();
    const seccion = (await screen.findByRole('heading', { name: 'Donde coinciden más señales' })).closest('section');

    await userEvent.click(within(seccion).getByRole('button', { name: new RegExp(ALMOHADON.nombre) }));

    expect(onProductClick).toHaveBeenCalledWith(expect.objectContaining({ url: ALMOHADON.url }));
  });

  it('draws one section per signal without the featured products, with its total and a link to the drill-down', async () => {
    renderPanel('/analisis/oportunidades?rubro=hogar');
    const titulo = await screen.findByRole('heading', { level: 2, name: 'Mínimo histórico' });
    const seccion = titulo.closest('section');

    expect(within(seccion).getByText('En el precio más bajo que les vimos, o muy cerca.')).toBeInTheDocument();
    expect(within(seccion).getByRole('button', { name: new RegExp(HORNO.nombre) })).toBeInTheDocument();
    expect(within(seccion).getByRole('button', { name: new RegExp(BOTINES.nombre) })).toBeInTheDocument();
    expect(within(seccion).getByRole('button', { name: new RegExp(CAMISA_LINO.nombre) })).toBeInTheDocument();
    expect(within(seccion).queryByText(CAMISA.nombre)).toBeNull();
    expect(within(seccion).queryByText(ALMOHADON.nombre)).toBeNull();
    const ver = within(seccion).getByRole('link', { name: /Ver los 5\.866/ });
    expect(ver).toHaveAttribute('href', '/analisis/oportunidades/all_time_low?rubro=hogar');
    expect(screen.getByRole('heading', { level: 2, name: 'Descuento verificado' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { level: 2, name: 'Debajo del mercado' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { level: 2, name: 'Bajando de precio' })).toBeInTheDocument();
  });

  it('closes each card with the saving, or with the next signal other than the section\'s', async () => {
    renderPanel();
    const minimo = (await screen.findByRole('heading', { name: 'Mínimo histórico' })).closest('section');
    const mercado = screen.getByRole('heading', { name: 'Debajo del mercado' }).closest('section');
    const bajando = screen.getByRole('heading', { name: 'Bajando de precio' }).closest('section');

    expect(within(minimo).getByText('Debajo del mercado', { selector: '.card-veredicto' })).toBeInTheDocument();
    expect(within(mercado).getByText('Mínimo histórico', { selector: '.card-veredicto' })).toBeInTheDocument();
    expect(within(bajando).getByText(`Ahorrás $${(ADORNO.precioOrig - ADORNO.precio).toLocaleString('es-AR')}`)).toBeInTheDocument();
    expect(within(mercado).getByRole('button', { name: new RegExp(BALLERINAS.nombre) })).toBeInTheDocument();
    expect(within(mercado).queryByText(/Ahorrás/)).toBeNull();
    expect(within(mercado).queryByText('Debajo del mercado', { selector: '.card-veredicto' })).toBeNull();
    expect(within(minimo).queryByText('Mínimo histórico', { selector: '.card-veredicto' })).toBeNull();
    expect(within(screen.getByRole('heading', { name: 'Descuento verificado' }).closest('section')).getByText('Ahorrás $50.000')).toBeInTheDocument();
  });

  it('shows the other signals as links with their true share of the total, not scaled', async () => {
    const { container } = renderPanel('/analisis/oportunidades?rubro=hogar');
    const titulo = await screen.findByRole('heading', { name: 'Otras señales del catálogo' });
    await waitFor(() => expect(within(titulo.closest('section')).getAllByRole('link')).toHaveLength(3));
    const seccion = titulo.closest('section');

    const demanda = within(seccion).getByRole('link', { name: /En demanda/ });
    expect(demanda).toHaveAttribute('href', '/analisis/oportunidades/trending?rubro=hogar');
    expect(within(demanda).getByText('93.221')).toBeInTheDocument();
    expect(within(demanda).getByText('56% del total')).toBeInTheDocument();
    expect(within(seccion).getByText('14% del total')).toBeInTheDocument();
    expect(within(seccion).getByText('7% del total')).toBeInTheDocument();
    const anchos = [...container.querySelectorAll('.opo-barra-lleno')].map(b => Number.parseFloat(b.style.width));
    expect(anchos[0]).toBeCloseTo((TOTALES.trending / BASE) * 100, 3);
    expect(anchos[1]).toBeCloseTo((TOTALES.above_market / BASE) * 100, 3);
    expect(anchos[2]).toBeCloseTo((TOTALES.fake_discount / BASE) * 100, 3);
    expect(screen.queryByText(/\(\d+\.\d%\)/)).toBeNull();
  });
});

describe('OportunidadesPanel rubro chips', () => {
  it('renders text-only chips with Todos selected by default', async () => {
    renderPanel();
    await screen.findByRole('heading', { name: 'Mínimo histórico' });

    const chips = screen.getByRole('group', { name: 'Rubro' });
    expect(within(chips).getAllByRole('button').map(b => b.textContent))
      .toEqual(['Todos', 'Indumentaria', 'Tecnología', 'Suplementos', 'Oficina', 'Construcción', 'Hogar', 'Deporte', 'Juguetes', 'Libros', 'Belleza', 'Electrodomésticos', 'Celulares']);
    expect(within(chips).getByRole('button', { name: 'Todos' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('picking a chip writes ?rubro= and refetches with it', async () => {
    const user = userEvent.setup();
    renderPanel();
    await screen.findByRole('heading', { name: 'Mínimo histórico' });

    await user.click(within(screen.getByRole('group', { name: 'Rubro' })).getByRole('button', { name: 'Tecnología' }));

    await waitFor(() => expect(screen.getByTestId('where').textContent).toBe('/analisis/oportunidades?rubro=tecnologia'));
    await waitFor(() => expect(llamadas()).toContainEqual(expect.objectContaining({
      badge: 'all_time_low', rubro: 'tecnologia', orden: 'baja_historica', size: 32,
    })));
  });

  it('keeps the previous content at half opacity and busy while the next rubro loads', async () => {
    const user = userEvent.setup();
    renderPanel();
    await screen.findByRole('heading', { name: 'Mínimo histórico' });
    fetchData.mockImplementation(() => new Promise(() => {}));

    await user.click(screen.getByRole('button', { name: 'Hogar' }));

    const contenido = document.querySelector('.opo-contenido');
    expect(contenido).toHaveAttribute('aria-busy', 'true');
    expect(contenido).toHaveClass('opo-recargando');
    expect(screen.getByRole('heading', { name: 'Mínimo histórico' })).toBeInTheDocument();
  });

  it('aborts every pending request when the rubro changes and when leaving the page', async () => {
    const user = userEvent.setup();
    fetchData.mockImplementation(() => new Promise(() => {}));
    const { unmount } = renderPanel('/analisis/oportunidades?rubro=hogar');
    const abortados = rubro => fetchData.mock.calls
      .filter(([f]) => f.rubro === rubro).map(([, opciones]) => opciones.signal.aborted);
    await waitFor(() => expect(abortados('hogar')).toEqual(Array(4).fill(false)));

    await user.click(screen.getByRole('button', { name: 'Tecnología' }));
    await waitFor(() => expect(abortados('tecnologia')).toEqual(Array(4).fill(false)));
    expect(abortados('hogar')).toEqual(Array(4).fill(true));

    unmount();
    expect(abortados('tecnologia')).toEqual(Array(4).fill(true));
  });

  it('leaves the secondary counts for after the four signals, so they never compete with them', async () => {
    const pendientes = [];
    fetchData.mockImplementation(f => new Promise(resolver => { pendientes.push(() => resolver(respuesta(f))); }));
    renderPanel();
    await waitFor(() => expect(pendientes).toHaveLength(4));
    expect(llamadas().every(f => f.size === 32)).toBe(true);

    await act(async () => { pendientes.forEach(r => r()); });
    await waitFor(() => expect(llamadas().filter(f => f.size === 1)).toHaveLength(4));
  });

  it('discards the answers of a rubro that is no longer selected', async () => {
    const user = userEvent.setup();
    const pendientes = {};
    fetchData.mockImplementation(f => new Promise(resolver => {
      (pendientes[f.rubro] ??= []).push(() => resolver(respuesta(f)));
    }));
    const lentos = { ...LISTAS, all_time_low: [{ ...HORNO, nombre: 'Del rubro viejo', categoria: 'Otra' }] };
    renderPanel('/analisis/oportunidades?rubro=hogar');
    await waitFor(() => expect(pendientes.hogar?.length).toBeGreaterThanOrEqual(4));

    await user.click(screen.getByRole('button', { name: 'Tecnología' }));
    await waitFor(() => expect(pendientes.tecnologia?.length).toBeGreaterThanOrEqual(4));
    await act(async () => { pendientes.tecnologia.forEach(r => r()); });
    await screen.findByRole('heading', { name: 'Mínimo histórico' });
    fetchData.mockImplementation(async f => ({ ...respuesta(f), productos: lentos[f.badge] ?? [] }));
    await act(async () => { pendientes.hogar.forEach(r => r()); });

    expect(screen.getByRole('button', { name: new RegExp(HORNO.nombre) })).toBeInTheDocument();
    expect(screen.queryByText('Del rubro viejo')).toBeNull();
  });

  it('shows the skeleton only after 300 ms', async () => {
    vi.useFakeTimers();
    fetchData.mockImplementation(() => new Promise(() => {}));
    const { container } = renderPanel();

    await act(async () => { vi.advanceTimersByTime(299); });
    expect(container.querySelector('.opo-esqueleto')).toBeNull();
    await act(async () => { vi.advanceTimersByTime(2); });
    expect(container.querySelector('.opo-esqueleto')).toHaveAttribute('aria-hidden', 'true');
  });
});

describe('OportunidadesPanel states', () => {
  it('a failed secondary request only hides its own piece', async () => {
    fetchData.mockImplementation(async f => {
      if (f.size === 1) throw new Error('boom');
      return respuesta(f);
    });
    renderPanel();

    expect(await screen.findByRole('heading', { name: 'Mínimo histórico' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Donde coinciden más señales' })).toBeInTheDocument();
    expect(screen.queryByText(/Revisamos/)).toBeNull();
    expect(screen.queryByRole('heading', { name: 'Otras señales del catálogo' })).toBeNull();
    expect(screen.queryByText(/No pudimos cargar/)).toBeNull();
  });

  it('shows the other signals without a bar when only the total is missing', async () => {
    fetchData.mockImplementation(async f => (f.size === 1 && !f.badge ? null : respuesta(f)));
    const { container } = renderPanel();

    await screen.findByRole('heading', { name: 'Otras señales del catálogo' });
    await waitFor(() => expect(screen.getAllByText(/^\d/, { selector: '.opo-otra-cifras strong' })).toHaveLength(3));

    expect(container.querySelector('.opo-barra')).toBeNull();
    expect(screen.queryByText(/% del total/)).toBeNull();
  });

  it('a failed primary request shows the error with the chips still there, and Reintentar works', async () => {
    const user = userEvent.setup();
    fetchData.mockImplementation(async f => (f.badge === 'verified_deal' && f.size === 32 ? null : respuesta(f)));
    renderPanel();

    expect(await screen.findByRole('heading', { name: 'No pudimos cargar las oportunidades' })).toBeInTheDocument();
    expect(screen.getByText('El servidor no respondió. Los filtros que elegiste siguen puestos.')).toBeInTheDocument();
    expect(screen.getByRole('group', { name: 'Rubro' })).toBeInTheDocument();

    fetchData.mockImplementation(async f => respuesta(f));
    await user.click(screen.getByRole('button', { name: 'Reintentar' }));

    expect(await screen.findByRole('heading', { name: 'Mínimo histórico' })).toBeInTheDocument();
    expect(screen.queryByText(/No pudimos cargar/)).toBeNull();
  });

  it('leaves the error at once on Reintentar, before the answer arrives', async () => {
    const user = userEvent.setup();
    fetchData.mockResolvedValue(null);
    renderPanel();
    await screen.findByRole('heading', { name: 'No pudimos cargar las oportunidades' });

    fetchData.mockImplementation(() => new Promise(() => {}));
    await user.click(screen.getByRole('button', { name: 'Reintentar' }));

    expect(screen.queryByRole('heading', { name: 'No pudimos cargar las oportunidades' })).toBeNull();
    expect(screen.getByRole('status')).toHaveTextContent('Cargando oportunidades.');
  });

  it('drops the count of the previous rubro when the next one fails', async () => {
    const user = userEvent.setup();
    renderPanel();
    await screen.findByText(/^Revisamos/);

    fetchData.mockResolvedValue(null);
    await user.click(screen.getByRole('button', { name: 'Hogar' }));

    await screen.findByRole('heading', { name: 'No pudimos cargar las oportunidades' });
    expect(screen.queryByText(/^Revisamos/)).toBeNull();
  });

  it('announces its state through a single status region', async () => {
    renderPanel();
    await screen.findByRole('heading', { name: 'Mínimo histórico' });

    const estados = screen.getAllByRole('status');
    expect(estados).toHaveLength(1);
    expect(estados[0]).toHaveTextContent('Oportunidades de todos los rubros actualizadas.');
  });

  it('says a rubro has no opportunities today and offers all the rubros', async () => {
    const user = userEvent.setup();
    fetchData.mockImplementation(async f => {
      if (f.rubro === 'libros') return { productos: [], meta: { total: f.size === 1 && !f.badge ? 1200 : 0 } };
      return respuesta(f);
    });
    renderPanel('/analisis/oportunidades?rubro=libros');

    expect(await screen.findByRole('heading', { name: 'Libros no tiene oportunidades hoy' })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Ver todos los rubros' }));

    await waitFor(() => expect(screen.getByTestId('where').textContent).toBe('/analisis/oportunidades'));
    expect(await screen.findByRole('heading', { name: 'Mínimo histórico' })).toBeInTheDocument();
  });

  it('keeps the scraping message for an empty catalogue', async () => {
    fetchData.mockResolvedValue({ productos: [], meta: { total: 0 } });
    renderPanel('/analisis/oportunidades?rubro=oficina');

    expect(await screen.findByText(/Ejecutá un scraping/)).toBeInTheDocument();
    expect(screen.queryByText(/no tiene oportunidades/)).toBeNull();
  });
});

describe('OportunidadesPanel favourites, compare and the row arrows', () => {
  it('saves a favourite from the featured card and reflects the state it is given', async () => {
    const user = userEvent.setup();
    const onToggleFavorito = vi.fn();
    const { rerender } = renderPanel('/analisis/oportunidades', { favoritos: [], onToggleFavorito });
    const destacado = (await screen.findByRole('heading', { level: 3, name: CAMISA.nombre })).closest('article');

    await user.click(within(destacado).getByRole('button', { name: 'Agregar a favoritos' }));

    expect(addFavorito).toHaveBeenCalledWith({ url: CAMISA.url, sitio: CAMISA.sitio, nombre: CAMISA.nombre });
    expect(onToggleFavorito).toHaveBeenCalledWith(expect.objectContaining({ url: CAMISA.url }));

    rerender(
      <MemoryRouter initialEntries={['/analisis/oportunidades']}>
        <Routes>
          <Route path="/analisis/oportunidades" element={<OportunidadesPanel onProductClick={vi.fn()} favoritos={[{ url: CAMISA.url }]} onToggleFavorito={onToggleFavorito} />} />
        </Routes>
      </MemoryRouter>,
    );
    const guardado = within((await screen.findByRole('heading', { level: 3, name: CAMISA.nombre })).closest('article'))
      .getByRole('button', { name: 'Quitar de favoritos' });
    expect(guardado).toHaveAttribute('aria-pressed', 'true');
  });

  it('reflects favourite and compare state on the row cards and forwards the toggles', async () => {
    const user = userEvent.setup();
    const onToggleComparar = vi.fn();
    const onToggleFavorito = vi.fn();
    renderPanel('/analisis/oportunidades', {
      favoritos: [{ url: BOTINES.url }], comparar: [{ url: HORNO.url }], onToggleComparar, onToggleFavorito,
    });
    const seccion = (await screen.findByRole('heading', { name: 'Mínimo histórico' })).closest('section');

    expect(within(seccion).getAllByRole('button', { name: 'Quitar de favoritos' })).toHaveLength(1);
    expect(within(seccion).getAllByRole('button', { name: 'Quitar del comparador' })).toHaveLength(1);

    await user.click(within(seccion).getAllByRole('button', { name: 'Comparar' })[0]);
    expect(onToggleComparar).toHaveBeenCalledWith(expect.objectContaining({ url: BOTINES.url }));
    await user.click(within(seccion).getAllByRole('button', { name: 'Agregar a favoritos' })[0]);
    expect(onToggleFavorito).toHaveBeenCalledWith(expect.objectContaining({ url: HORNO.url }));
  });

  it('pages a row with the arrows, disabled at the ends', async () => {
    renderPanel();
    const seccion = (await screen.findByRole('heading', { name: 'Mínimo histórico' })).closest('section');
    const pista = seccion.querySelector('.opo-fila');
    const scrollBy = vi.fn();
    pista.scrollBy = scrollBy;
    Object.defineProperty(pista, 'clientWidth', { configurable: true, value: 500 });
    Object.defineProperty(pista, 'scrollWidth', { configurable: true, value: 1400 });
    const anterior = within(seccion).getByRole('button', { name: /Anteriores de Mínimo histórico/ });
    const siguiente = within(seccion).getByRole('button', { name: /Siguientes de Mínimo histórico/ });

    fireEvent.scroll(pista);
    expect(anterior).toBeDisabled();
    expect(siguiente).toBeEnabled();
    await userEvent.click(siguiente);
    expect(scrollBy).toHaveBeenCalledWith({ left: 500, behavior: 'smooth' });

    pista.scrollLeft = 900;
    fireEvent.scroll(pista);
    expect(anterior).toBeEnabled();
    expect(siguiente).toBeDisabled();
  });

  it('navigates to the drill-down carrying the rubro', async () => {
    const user = userEvent.setup();
    renderPanel('/analisis/oportunidades?rubro=hogar');

    await user.click(await screen.findByRole('link', { name: /Ver los 2\.867/ }));

    expect(screen.getByTestId('where').textContent).toBe('/analisis/oportunidades/verified_deal?rubro=hogar');
  });

  it('keeps unrelated products out of the featured block', async () => {
    renderPanel();
    const seccion = (await screen.findByRole('heading', { name: 'Donde coinciden más señales' })).closest('section');

    expect(within(seccion).queryByText(VESTIDO.nombre)).toBeNull();
    expect(within(seccion).queryByText(HORNO.nombre)).toBeNull();
  });
});
