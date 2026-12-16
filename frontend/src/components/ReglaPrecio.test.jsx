import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import ReglaPrecio from './ReglaPrecio';

const stats = { n: 80, etiqueta: 'Remera', q1: 10000, q3: 20000, fence_low: 0, fence_high: 35000 };

describe('ReglaPrecio', () => {
  it('es una imagen con su lectura en palabras y la posición en --pos', () => {
    const { container } = render(<ReglaPrecio precio={5000} stats={stats} />);

    expect(screen.getByRole('img', { name: 'Debajo de lo habitual' })).toBeInTheDocument();
    expect(container.firstChild.style.getPropertyValue('--pos')).toBe('0.15');
    expect(container.firstChild).toHaveClass('regla-card', 'regla-debajo');
  });

  it('cada zona tiene su nombre accesible', () => {
    const { rerender } = render(<ReglaPrecio precio={15000} stats={stats} />);
    expect(screen.getByRole('img', { name: 'Dentro de lo habitual' })).toBeInTheDocument();
    rerender(<ReglaPrecio precio={30000} stats={stats} />);
    expect(screen.getByRole('img', { name: 'Arriba de lo habitual' })).toBeInTheDocument();
  });

  it('sin stats usables no pinta nada', () => {
    const { container } = render(<ReglaPrecio precio={5000} stats={{ q1: 5, q3: 5 }} />);
    expect(container).toBeEmptyDOMElement();
  });

  it('en el panel muestra q1 y q3 y la leyenda con la cantidad', () => {
    render(<ReglaPrecio precio={15000} stats={stats} size="panel" />);

    expect(screen.getByText('$10.000')).toBeInTheDocument();
    expect(screen.getByText('$20.000')).toBeInTheDocument();
    expect(screen.getByText('Lo habitual entre 80 productos de Remera')).toBeInTheDocument();
  });

  it('la leyenda omite la cantidad cuando n falta', () => {
    render(<ReglaPrecio precio={15000} stats={{ ...stats, n: undefined }} size="panel" />);

    expect(screen.getByText('Lo habitual de Remera')).toBeInTheDocument();
  });

  it('en la card no hay escala ni leyenda', () => {
    render(<ReglaPrecio precio={15000} stats={stats} size="card" />);

    expect(screen.queryByText('$10.000')).not.toBeInTheDocument();
    expect(screen.queryByText(/Lo habitual/)).not.toBeInTheDocument();
  });
});
