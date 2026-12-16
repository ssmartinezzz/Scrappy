import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import DetailPanel from '@/components/DetailPanel';
import { fetchHistorial, fetchProductoDetalle } from '@/api';

vi.mock('@/api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    fetchHistorial: vi.fn(),
    fetchProductoDetalle: vi.fn(),
    fetchRecomendacion: vi.fn(() => Promise.resolve(null)),
    fetchIndices: vi.fn(() => Promise.resolve(null)),
  };
});

const PRODUCTO = { url: 'https://t.test/p/1', key: 'abc', nombre: 'Remera', sitio: 'Freres', precio: 20000, categoria: 'Remera' };

const PROMO = {
  sitio: 'Freres', medio: { nombre: 'Santander', tipo: 'banco' }, red: { nombre: 'Visa' },
  tipo: 'cuotas_sin_interes', cuotas: 12, pct: null, alcance: 'sitio',
  vigenciaDesde: null, vigenciaHasta: null, textoFuente: 't', vistoAt: '2026-11-10T10:00:00Z',
};

function pendiente() {
  let resolver;
  const promesa = new Promise(r => { resolver = r; });
  return { promesa, resolver };
}

function montar(props) {
  return render(
    <MemoryRouter>
      <DetailPanel product={PRODUCTO} onClose={vi.fn()} onCerrado={vi.fn()} {...props} />
    </MemoryRouter>,
  );
}

describe('DetailPanel — datos tardíos', () => {
  beforeEach(() => {
    fetchHistorial.mockReset();
    fetchProductoDetalle.mockReset();
  });

  it('mientras el historial está en vuelo reserva el espacio y no dice "sin historial"', async () => {
    const historial = pendiente();
    fetchHistorial.mockReturnValue(historial.promesa);
    fetchProductoDetalle.mockResolvedValue(null);
    const { container } = montar();

    expect(container.querySelector('.detail-reserva-historial')).not.toBeNull();
    expect(screen.queryByText('Sin historial aún')).not.toBeInTheDocument();

    await act(async () => { historial.resolver(null); });
    expect(container.querySelector('.detail-reserva-historial')).toBeNull();
    expect(screen.getByText('Sin historial aún')).toBeInTheDocument();
  });

  it('un historial que falla termina en "sin historial", no en el esqueleto', async () => {
    fetchHistorial.mockRejectedValue(new Error('x'));
    fetchProductoDetalle.mockResolvedValue(null);
    const { container } = montar();
    expect(await screen.findByText('Sin historial aún')).toBeInTheDocument();
    expect(container.querySelector('.detail-reserva-historial')).toBeNull();
  });

  it('las promos reservan espacio mientras viaja el detalle y sin filas no queda sección', async () => {
    const detalle = pendiente();
    fetchHistorial.mockResolvedValue(null);
    fetchProductoDetalle.mockReturnValue(detalle.promesa);
    const { container } = montar();

    expect(container.querySelector('.detail-reserva-promos')).not.toBeNull();
    await act(async () => { detalle.resolver({ promos: [] }); });
    await waitFor(() => expect(container.querySelector('.detail-reserva-promos')).toBeNull());
    expect(screen.queryByText('Cómo pagar')).not.toBeInTheDocument();
  });

  it('las promos reservadas se reemplazan por la sección cuando llegan', async () => {
    const detalle = pendiente();
    fetchHistorial.mockResolvedValue(null);
    fetchProductoDetalle.mockReturnValue(detalle.promesa);
    const { container } = montar();

    await act(async () => { detalle.resolver({ promos: [PROMO] }); });
    await waitFor(() => expect(container.querySelector('.detail-reserva-promos')).toBeNull());
    expect(screen.getByText('Cómo pagar').closest('section')).toHaveClass('detail-tarde');
  });

  it('un detalle que falla libera la reserva', async () => {
    fetchHistorial.mockResolvedValue(null);
    fetchProductoDetalle.mockRejectedValue(new Error('x'));
    const { container } = montar();
    await waitFor(() => expect(container.querySelector('.detail-reserva-promos')).toBeNull());
  });
});

describe('DetailPanel — salida', () => {
  beforeEach(() => {
    fetchHistorial.mockResolvedValue(null);
    fetchProductoDetalle.mockResolvedValue(null);
  });
  afterEach(() => vi.useRealTimers());

  function panel() {
    return document.querySelector('.detail-panel');
  }

  it('abierto marca el estado y no avisa que terminó', () => {
    const onCerrado = vi.fn();
    montar({ onCerrado });
    expect(panel()).toHaveAttribute('data-estado', 'abierto');
    expect(document.querySelector('.detail-backdrop')).toHaveAttribute('data-estado', 'abierto');
    expect(onCerrado).not.toHaveBeenCalled();
  });

  it('cerrando sigue montado y termina con el animationend del panel', () => {
    const onCerrado = vi.fn();
    montar({ cerrando: true, onCerrado });
    expect(panel()).toHaveAttribute('data-estado', 'cerrando');
    expect(document.querySelector('.detail-backdrop')).toHaveAttribute('data-estado', 'cerrando');

    fireEvent.animationEnd(screen.getByText('Remera'));
    expect(onCerrado).not.toHaveBeenCalled();
    fireEvent.animationEnd(panel());
    expect(onCerrado).toHaveBeenCalledTimes(1);
  });

  it('si animationend nunca llega, un temporizador completa el cierre', () => {
    vi.useFakeTimers();
    const onCerrado = vi.fn();
    montar({ cerrando: true, onCerrado });
    act(() => { vi.advanceTimersByTime(339); });
    expect(onCerrado).not.toHaveBeenCalled();
    act(() => { vi.advanceTimersByTime(1); });
    expect(onCerrado).toHaveBeenCalledTimes(1);
  });

  it('desmontar durante la salida cancela el temporizador', () => {
    vi.useFakeTimers();
    const onCerrado = vi.fn();
    const { unmount } = montar({ cerrando: true, onCerrado });
    unmount();
    act(() => { vi.advanceTimersByTime(1000); });
    expect(onCerrado).not.toHaveBeenCalled();
  });

  it('el botón cerrar, Escape y "Ver completo" piden el cierre sin desmontar por su cuenta', () => {
    const onClose = vi.fn();
    montar({ onClose });
    fireEvent.click(screen.getByRole('button', { name: 'Cerrar' }));
    fireEvent.keyDown(document.activeElement ?? document.body, { key: 'Escape' });
    expect(onClose).toHaveBeenCalled();
    expect(panel()).not.toBeNull();
  });

  it('la estrella del panel hace el pop al marcar', () => {
    montar({ onToggleFavorito: vi.fn(), isFavorito: false });
    const estrella = screen.getByRole('button', { name: 'Agregar a favoritos' });
    fireEvent.click(estrella);
    expect(estrella.querySelector('svg')).toHaveClass('fav-pop');
  });

  it('quitar un favorito del panel no hace el pop', () => {
    montar({ onToggleFavorito: vi.fn(), isFavorito: true });
    const guardada = screen.getByRole('button', { name: 'Quitar de favoritos' });
    fireEvent.click(guardada);
    expect(guardada.querySelector('svg')).not.toHaveClass('fav-pop');
  });
});
