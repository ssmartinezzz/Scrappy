import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import RecomendadosPanel, { claveDeGusto } from './RecomendadosPanel';
import { dismissCategoria, fetchRecomendados, sendRecomendadosEventos, sendRecomendadosFeedback } from '../api';

vi.mock('../api', () => ({
  fetchRecomendados: vi.fn(),
  sendRecomendadosFeedback: vi.fn(),
  dismissCategoria: vi.fn(),
  sendRecomendadosEventos: vi.fn(),
}));
vi.mock('./ProductCard', () => ({
  default: ({ product, isFavorito, isInComparar, onOpenDetail, onToggleFavorito, onToggleComparar }) => (
    <>
      <span>{product.nombre}</span>
      <button type="button" onClick={() => onOpenDetail(product)}>Abrir detalle</button>
      <button type="button" aria-pressed={isFavorito} onClick={() => onToggleFavorito(product)}>Favorito</button>
      <button type="button" aria-pressed={isInComparar} onClick={() => onToggleComparar(product)}>Comparar</button>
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

describe('RecomendadosPanel — favoritos, comparador y detalle', () => {
  it('reflects the favorite and compare state of each card', async () => {
    render(<RecomendadosPanel favoritos={[{ url: NIKE_A.url }]} comparar={[{ url: LISA_A.url }]} />);
    await screen.findByText('Nike A');

    expect(within(tarjeta('Nike A')).getByRole('button', { name: 'Favorito' })).toHaveAttribute('aria-pressed', 'true');
    expect(within(tarjeta('Nike B')).getByRole('button', { name: 'Favorito' })).toHaveAttribute('aria-pressed', 'false');
    expect(within(tarjeta('Lisa A')).getByRole('button', { name: 'Comparar' })).toHaveAttribute('aria-pressed', 'true');
    expect(within(tarjeta('Lisa B')).getByRole('button', { name: 'Comparar' })).toHaveAttribute('aria-pressed', 'false');
  });

  it('forwards favorite and compare toggles with the product', async () => {
    const onToggleFavorito = vi.fn();
    const onToggleComparar = vi.fn();
    render(<RecomendadosPanel onToggleFavorito={onToggleFavorito} onToggleComparar={onToggleComparar} />);
    await screen.findByText('Nike A');

    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'Favorito' }));
    await userEvent.click(within(tarjeta('Lisa A')).getByRole('button', { name: 'Comparar' }));

    expect(onToggleFavorito).toHaveBeenCalledWith(NIKE_A);
    expect(onToggleComparar).toHaveBeenCalledWith(LISA_A);
  });

  it('renders the feed with the product grid layout class', async () => {
    render(<RecomendadosPanel />);
    await screen.findByText('Nike A');

    expect(tarjeta('Nike A').parentElement).toHaveClass('grid', 'grid-prods');
  });
});

describe('RecomendadosPanel — después de votar', () => {
  it('a dislike offers to hide the category in a status row, and the card has no per-card dismiss button', async () => {
    dismissCategoria.mockResolvedValue(true);
    render(<RecomendadosPanel />);
    await screen.findByText('Nike A');
    expect(screen.queryByRole('button', { name: /No me interesa/ })).not.toBeInTheDocument();

    await userEvent.click(within(tarjeta('Lisa A')).getByRole('button', { name: 'No me gusta' }));

    const boton = await screen.findByRole('button', { name: 'Ocultar Remera' });
    expect(screen.queryByText('Lisa A')).not.toBeInTheDocument();

    await userEvent.click(boton);

    expect(dismissCategoria).toHaveBeenCalledWith('Remera');
    await waitFor(() => expect(screen.queryByText('Nike A')).not.toBeInTheDocument());
    expect(screen.queryByRole('button', { name: 'Ocultar Remera' })).not.toBeInTheDocument();
  });

  it('a failed hide keeps the row and the products', async () => {
    dismissCategoria.mockResolvedValue(false);
    render(<RecomendadosPanel />);
    await screen.findByText('Nike A');
    await userEvent.click(within(tarjeta('Lisa A')).getByRole('button', { name: 'No me gusta' }));

    await userEvent.click(await screen.findByRole('button', { name: 'Ocultar Remera' }));

    expect(screen.getByText('Nike A')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Ocultar Remera' })).toBeInTheDocument();
  });

  it('a like swaps the card row for "Más como esto", which reloads the reranked feed', async () => {
    render(<RecomendadosPanel />);
    await screen.findByText('Nike A');

    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'Me gusta' }));
    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'Más como esto' }));

    await waitFor(() => expect(fetchRecomendados).toHaveBeenCalledTimes(2));
    expect(fetchRecomendados).toHaveBeenLastCalledWith(0, 24, { genero: '' });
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

  it('records ver only when the detail footer link is used, and nothing for detail, favorite and compare', async () => {
    const onOpenDetail = vi.fn();
    const { unmount } = render(<RecomendadosPanel onOpenDetail={onOpenDetail} />);
    await screen.findByText('Nike B');
    const nikeB = within(tarjeta('Nike B'));

    await userEvent.click(nikeB.getByRole('button', { name: 'Abrir detalle' }));
    await userEvent.click(nikeB.getByRole('button', { name: 'Favorito' }));
    await userEvent.click(nikeB.getByRole('button', { name: 'Comparar' }));
    expect(onOpenDetail).toHaveBeenCalledWith(NIKE_B, expect.any(Function));
    expect(sendRecomendadosEventos).not.toHaveBeenCalled();

    onOpenDetail.mock.calls[0][1]();
    unmount();

    expect(await eventosEnviados()).toEqual([
      { url: NIKE_B.url, tipo: 'ver' },
    ]);
  });

  it('flushes ver at once, so it still counts after the panel unmounts', async () => {
    const onOpenDetail = vi.fn();
    const { unmount } = render(<RecomendadosPanel onOpenDetail={onOpenDetail} />);
    await screen.findByText('Nike B');
    await userEvent.click(within(tarjeta('Nike B')).getByRole('button', { name: 'Abrir detalle' }));
    unmount();
    sendRecomendadosEventos.mockClear();

    onOpenDetail.mock.calls[0][1]();

    await waitFor(() => expect(sendRecomendadosEventos).toHaveBeenCalledTimes(1));
    expect(sendRecomendadosEventos.mock.calls[0][0]).toEqual([{ url: NIKE_B.url, tipo: 'ver' }]);
    expect(sendRecomendadosEventos.mock.calls[0][1]).toEqual({ keepalive: true });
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

describe('RecomendadosPanel — movimiento', () => {
  it('mientras llega la primera página muestra el esqueleto con el texto para lectores de pantalla', () => {
    fetchRecomendados.mockReturnValue(new Promise(() => {}));
    const { container } = render(<RecomendadosPanel />);

    expect(screen.getByRole('status')).toHaveTextContent('Armando tus recomendaciones...');
    expect(container.querySelector('.grid-skeleton')).not.toBeNull();
  });

  it('las tarjetas de la primera página entran escalonadas', async () => {
    render(<RecomendadosPanel />);
    await screen.findByText('Nike A');

    expect(tarjeta('Nike A')).toHaveClass('celda-entra');
    expect(tarjeta('Nike A').style.getPropertyValue('--i')).toBe('0');
    expect(tarjeta('Lisa B').style.getPropertyValue('--i')).toBe('3');
  });

  it('descartar una tarjeta no reanima las demás', async () => {
    render(<RecomendadosPanel />);
    await screen.findByText('Nike A');
    const antes = tarjeta('Lisa A');

    await userEvent.click(within(tarjeta('Nike A')).getByRole('button', { name: 'No me gusta' }));
    await waitFor(() => expect(screen.queryByText('Nike A')).not.toBeInTheDocument());
    expect(tarjeta('Lisa A')).toBe(antes);
  });
});
