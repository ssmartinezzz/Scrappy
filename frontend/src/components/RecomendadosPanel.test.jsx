import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import RecomendadosPanel, { claveDeGusto } from './RecomendadosPanel';
import { fetchRecomendados, sendRecomendadosFeedback } from '../api';

vi.mock('../api', () => ({
  fetchRecomendados: vi.fn(),
  sendRecomendadosFeedback: vi.fn(),
  dismissCategoria: vi.fn(),
}));
vi.mock('./ProductCard', () => ({ default: ({ product }) => <span>{product.nombre}</span> }));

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
