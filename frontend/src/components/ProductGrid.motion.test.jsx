import { act, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import ProductGrid from '@/components/ProductGrid';

vi.mock('@/api', async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, addFavorito: vi.fn(), removeFavorito: vi.fn() };
});

function productos(desde, hasta) {
  return Array.from({ length: hasta - desde }, (_, k) => ({
    url: `https://t.test/p/${desde + k}`,
    nombre: `Producto ${desde + k}`,
    sitio: 'Freres',
    precio: 10000,
    categoria: 'Remera',
    talles: [],
    cantidadUnidades: 1,
  }));
}

function Grilla({ prods, cargando = false, hasMore = false, onLoadMore = () => {} }) {
  return (
    <ProductGrid
      prods={prods}
      view="grid"
      meta={{}}
      catStats={{}}
      hasMore={hasMore}
      total={prods.length}
      comparar={[]}
      favoritos={[]}
      onOpenDetail={() => {}}
      onToggleComparar={() => {}}
      onToggleFavorito={() => {}}
      onLoadMore={onLoadMore}
      cargando={cargando}
    />
  );
}

const avanzar = ms => act(() => { vi.advanceTimersByTime(ms); });
const celdas = c => [...c.querySelectorAll('.celda')];

describe('ProductGrid — movimiento', () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it('primera carga: sin estado vacío, y el esqueleto recién aparece a los 300 ms', () => {
    const { container } = render(<Grilla prods={[]} cargando />);
    expect(screen.queryByText('No hay productos con estos filtros')).not.toBeInTheDocument();
    expect(container.querySelector('.grid-skeleton')).toBeNull();

    avanzar(299);
    expect(container.querySelector('.grid-skeleton')).toBeNull();
    avanzar(1);
    expect(container.querySelector('.grid-skeleton')).not.toBeNull();
    expect(screen.getByRole('status')).toHaveTextContent('Cargando productos...');
    expect(screen.queryByText('No hay productos con estos filtros')).not.toBeInTheDocument();
  });

  it('mientras carga la primera página no pide otra; recién con productos habilita el scroll infinito', () => {
    const onLoadMore = vi.fn();
    const { rerender } = render(<Grilla prods={[]} cargando hasMore onLoadMore={onLoadMore} />);
    avanzar(1000);
    expect(onLoadMore).not.toHaveBeenCalled();

    rerender(<Grilla prods={productos(0, 3)} hasMore onLoadMore={onLoadMore} />);
    expect(onLoadMore).toHaveBeenCalledTimes(1);
  });

  it('una respuesta rápida nunca muestra el esqueleto', () => {
    const { container, rerender } = render(<Grilla prods={[]} cargando />);
    avanzar(150);
    rerender(<Grilla prods={productos(0, 3)} />);
    avanzar(1000);
    expect(container.querySelector('.grid-skeleton')).toBeNull();
    expect(celdas(container)).toHaveLength(3);
  });

  it('sin resultados y sin carga en curso sí muestra el estado vacío', () => {
    render(<Grilla prods={[]} cargando={false} />);
    expect(screen.getByText('No hay productos con estos filtros')).toBeInTheDocument();
  });

  it('recarga con productos: la grilla vieja queda en su lugar atenuada y pasados 300 ms se cambia por el esqueleto', () => {
    const { container, rerender } = render(<Grilla prods={productos(0, 4)} />);
    rerender(<Grilla prods={[]} cargando />);

    const grilla = container.querySelector('.grid-prods');
    expect(grilla).toHaveClass('grid-recargando');
    expect(grilla).toHaveAttribute('aria-busy', 'true');
    expect(celdas(container)).toHaveLength(4);
    expect(screen.queryByText('No hay productos con estos filtros')).not.toBeInTheDocument();

    avanzar(300);
    expect(container.querySelector('.grid-skeleton')).not.toBeNull();
    expect(container.querySelector('.grid-recargando')).toBeNull();
  });

  it('una recarga que falla no deja la grilla atenuada', () => {
    const { container, rerender } = render(<Grilla prods={productos(0, 4)} />);
    rerender(<Grilla prods={[]} cargando />);
    rerender(<Grilla prods={[]} cargando={false} />);
    expect(container.querySelector('.grid-recargando')).toBeNull();
    expect(screen.getByText('No hay productos con estos filtros')).toBeInTheDocument();
  });

  it('la primera página entra escalonada con tope y la siguiente no se anima', () => {
    const { container, rerender } = render(<Grilla prods={[]} cargando />);
    rerender(<Grilla prods={productos(0, 9)} cargando={false} hasMore />);
    const primeras = celdas(container);
    expect(primeras.every(c => c.classList.contains('celda-entra'))).toBe(true);
    expect(primeras.map(c => c.style.getPropertyValue('--i'))).toEqual(['0', '1', '2', '3', '4', '5', '6', '6', '6']);

    rerender(<Grilla prods={productos(0, 12)} hasMore />);
    const todas = celdas(container);
    expect(todas).toHaveLength(12);
    expect(todas.slice(9).some(c => c.classList.contains('celda-entra'))).toBe(false);
    expect(todas[0]).toBe(primeras[0]);
  });

  it('una grilla que ya venía cargada al montar no repite la entrada', () => {
    const { container } = render(<Grilla prods={productos(0, 5)} />);
    expect(container.querySelector('.celda-entra')).toBeNull();
  });

  it('cambiar un favorito no repite la entrada de las celdas', () => {
    const { container, rerender } = render(<Grilla prods={[]} cargando />);
    rerender(<Grilla prods={productos(0, 3)} />);
    const antes = celdas(container).map(c => c.className);
    rerender(<Grilla prods={productos(0, 3)} />);
    expect(celdas(container).map(c => c.className)).toEqual(antes);
  });

  it('una grilla nueva tras vaciar vuelve a entrar con la cascada', () => {
    const { container, rerender } = render(<Grilla prods={[]} cargando />);
    rerender(<Grilla prods={productos(0, 3)} />);
    const primera = celdas(container)[0];
    rerender(<Grilla prods={[]} cargando />);
    rerender(<Grilla prods={productos(10, 13)} />);
    expect(celdas(container)[0]).not.toBe(primera);
    expect(celdas(container)[0]).toHaveClass('celda-entra');
  });
});
