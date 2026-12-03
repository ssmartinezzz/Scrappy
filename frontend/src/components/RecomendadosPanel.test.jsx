import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import RecomendadosPanel, { claveDeGusto } from './RecomendadosPanel';
import { fetchRecomendados, sendRecomendadosEventos, sendRecomendadosFeedback } from '../api';

vi.mock('../api', () => ({
  fetchRecomendados: vi.fn(),
  sendRecomendadosFeedback: vi.fn(),
  dismissCategoria: vi.fn(),
  sendRecomendadosEventos: vi.fn(),
}));
vi.mock('./ProductCard', () => ({
  default: ({ product, onOpenDetail, onToggleFavorito }) => (
    <>
      <span>{product.nombre}</span>
      <a className="ver-btn" href={product.url} onClick={e => e.preventDefault()}>Ver tienda</a>
      <button type="button" onClick={() => onOpenDetail(product)}>Abrir detalle</button>
      <button type="button" onClick={() => onToggleFavorito(product)}>Favorito</button>
    </>
  ),
}));

const item = (url, nombre, marca, categoria) => ({ url, key: url, nombre, marca, categoria, sitio: 'S' });
const NIKE_A = item('https://t/nike-a', 'Nike A', 'Nike', 'Remera');
const NIKE_B = item('https://t/nike-b', 'Nike B', 'Nike', 'Remera');
const LISA_A = item('https://t/lisa-a', 'Lisa A', '', 'Remera');
const LISA_B = item('https://t/lisa-b', 'Lisa B', '', 'Remera');

function tarjeta(nombre) {
  return screen.getByText(nombre).closest('.recomendados-card-wrap');
}

beforeEach(() => {
  vi.resetAllMocks();
  fetchRecomendados.mockResolvedValue({ items: [NIKE_A, NIKE_B, LISA_A, LISA_B], total: 4 });
  sendRecomendadosFeedback.mockResolvedValue({ ok: true });
  sendRecomendadosEventos.mockResolvedValue(true);
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('RecomendadosPanel — feedback', () => {
  it('a like marks only the voted card and sends its url', async () => {
    render(<RecomendadosPanel />);
    await screen.findByText('Nike A');

    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'Me gusta' }));

    expect(sendRecomendadosFeedback).toHaveBeenCalledWith('', [{ url: NIKE_A.url, liked: true }]);
    expect(within(tarjeta('Nike A')).getByText('Guardado')).toBeInTheDocument();
    for (const otra of ['Nike B', 'Lisa A', 'Lisa B']) {
      expect(within(tarjeta(otra)).getByRole('button', { name: 'Me gusta' })).toBeInTheDocument();
    }
  });

  it('after a like it offers to reload the reranked feed from the first page', async () => {
    render(<RecomendadosPanel />);
    await screen.findByText('Nike A');
    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'Me gusta' }));

    await userEvent.click(screen.getByRole('button', { name: 'Actualizar recomendaciones' }));

    await waitFor(() => expect(fetchRecomendados).toHaveBeenCalledTimes(2));
    expect(fetchRecomendados).toHaveBeenLastCalledWith(0, 24, { genero: '' });
    expect(screen.queryByRole('button', { name: 'Actualizar recomendaciones' })).not.toBeInTheDocument();
  });

  it('a dislike on a branded product hides its brand and category at once', async () => {
    render(<RecomendadosPanel />);
    await screen.findByText('Nike A');

    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'No me gusta' }));

    expect(screen.queryByText('Nike A')).not.toBeInTheDocument();
    expect(screen.queryByText('Nike B')).not.toBeInTheDocument();
    expect(screen.getByText('Lisa A')).toBeInTheDocument();
    expect(screen.getByText('Lisa B')).toBeInTheDocument();
  });

  it('a dislike on an unbranded product hides only that product', async () => {
    render(<RecomendadosPanel />);
    await screen.findByText('Lisa A');

    await userEvent.click(within(tarjeta('Lisa A')).getByRole('button', { name: 'No me gusta' }));

    expect(screen.queryByText('Lisa A')).not.toBeInTheDocument();
    expect(screen.getByText('Lisa B')).toBeInTheDocument();
    expect(screen.getByText('Nike A')).toBeInTheDocument();
  });

  it('a failed vote changes nothing', async () => {
    sendRecomendadosFeedback.mockResolvedValue(null);
    render(<RecomendadosPanel />);
    await screen.findByText('Nike A');

    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'No me gusta' }));

    expect(screen.getByText('Nike B')).toBeInTheDocument();
    expect(within(tarjeta('Nike A')).queryByText('Guardado')).not.toBeInTheDocument();
  });
});

describe('claveDeGusto mirrors the backend FeedbackModel.keyOf', () => {
  it('uses brand and category when there is a brand, the url otherwise', () => {
    expect(claveDeGusto({ marca: ' Nike ', categoria: 'Remera ', url: 'u' })).toBe('Nike|Remera');
    expect(claveDeGusto({ marca: '  ', categoria: 'Remera', url: 'u' })).toBe('url:u');
    expect(claveDeGusto({ categoria: 'Remera', url: 'u' })).toBe('url:u');
  });
});

async function eventosEnviados() {
  await waitFor(() => expect(sendRecomendadosEventos).toHaveBeenCalled());
  return sendRecomendadosEventos.mock.calls.flatMap(([lote]) => lote);
}

class ObservadorFalso {
  static instancias = [];

  constructor(callback) {
    this.callback = callback;
    this.elementos = [];
    ObservadorFalso.instancias.push(this);
  }

  observe(el) { this.elementos.push(el); }

  unobserve() {}

  disconnect() { this.elementos = []; }

  emitir(isIntersecting) { this.callback([{ isIntersecting }]); }
}

function observadorDe(nombre) {
  const wrap = tarjeta(nombre);
  return ObservadorFalso.instancias.filter(o => o.elementos.includes(wrap)).at(-1);
}

describe('RecomendadosPanel — eventos implícitos', () => {
  it('records like and dislike with the voted url', async () => {
    const { unmount } = render(<RecomendadosPanel />);
    await screen.findByText('Nike A');

    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'Me gusta' }));
    await userEvent.click(within(tarjeta('Lisa A')).getByRole('button', { name: 'No me gusta' }));
    unmount();

    expect(await eventosEnviados()).toEqual(expect.arrayContaining([
      { url: NIKE_A.url, tipo: 'like' },
      { url: LISA_A.url, tipo: 'dislike' },
    ]));
  });

  it('records the intent of a vote even when the request fails', async () => {
    sendRecomendadosFeedback.mockResolvedValue(null);
    const { unmount } = render(<RecomendadosPanel />);
    await screen.findByText('Nike A');

    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'Me gusta' }));
    unmount();

    expect(await eventosEnviados()).toContainEqual({ url: NIKE_A.url, tipo: 'like' });
  });

  it('records ver for its own card and nothing for the inert detail and favorite buttons', async () => {
    const { unmount } = render(<RecomendadosPanel />);
    await screen.findByText('Nike B');
    const nikeB = within(tarjeta('Nike B'));

    await userEvent.click(nikeB.getByRole('link', { name: 'Ver tienda' }));
    await userEvent.click(nikeB.getByRole('button', { name: 'Abrir detalle' }));
    await userEvent.click(nikeB.getByRole('button', { name: 'Favorito' }));
    unmount();

    expect(await eventosEnviados()).toEqual([
      { url: NIKE_B.url, tipo: 'ver' },
    ]);
  });

  it('flushes the queue with keepalive when the panel unmounts', async () => {
    const { unmount } = render(<RecomendadosPanel />);
    await screen.findByText('Nike A');
    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'Me gusta' }));

    unmount();

    await waitFor(() => expect(sendRecomendadosEventos).toHaveBeenCalledTimes(1));
    expect(sendRecomendadosEventos.mock.calls[0][1]).toEqual({ keepalive: true });
  });

  it('records an impression with dwell and position when a card leaves the view', async () => {
    let ahora = 1000;
    vi.spyOn(Date, 'now').mockImplementation(() => ahora);
    ObservadorFalso.instancias = [];
    vi.stubGlobal('IntersectionObserver', ObservadorFalso);
    const { unmount } = render(<RecomendadosPanel />);
    await screen.findByText('Lisa A');

    const observador = observadorDe('Lisa A');
    observador.emitir(true);
    ahora += 1500;
    observador.emitir(false);
    unmount();

    expect(await eventosEnviados()).toEqual([
      { url: LISA_A.url, tipo: 'impresion', dwellMs: 1500, posicion: 2 },
    ]);
  });

  it('records the open impression when the panel unmounts', async () => {
    let ahora = 5000;
    vi.spyOn(Date, 'now').mockImplementation(() => ahora);
    ObservadorFalso.instancias = [];
    vi.stubGlobal('IntersectionObserver', ObservadorFalso);
    const { unmount } = render(<RecomendadosPanel />);
    await screen.findByText('Nike A');

    observadorDe('Nike A').emitir(true);
    ahora += 900;
    unmount();

    expect(await eventosEnviados()).toEqual([
      { url: NIKE_A.url, tipo: 'impresion', dwellMs: 900, posicion: 0 },
    ]);
  });

  it('skips impressions without crashing when IntersectionObserver is missing', async () => {
    vi.stubGlobal('IntersectionObserver', undefined);
    const { unmount } = render(<RecomendadosPanel />);
    await screen.findByText('Nike A');

    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'Me gusta' }));
    unmount();

    expect((await eventosEnviados()).map(e => e.tipo)).toEqual(['like']);
  });

  it('keeps working when the event request rejects', async () => {
    sendRecomendadosEventos.mockRejectedValue(new Error('red caida'));
    const { unmount } = render(<RecomendadosPanel />);
    await screen.findByText('Nike A');

    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'Me gusta' }));

    expect(() => unmount()).not.toThrow();
    expect(sendRecomendadosFeedback).toHaveBeenCalledTimes(1);
  });
});
