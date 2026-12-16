import { render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import ProductCard from '@/components/ProductCard';

const base = { url: 'https://t.test/p/1', nombre: 'Remera', sitio: 'Freres', precio: 30000, precioOrig: null,
  categoria: 'Remera', talles: [], cantidadUnidades: 1 };

function renderCard(o = {}) {
  return render(<ProductCard product={{ ...base, ...o }} catStats={{}} isInComparar={false} isFavorito={false}
    onOpenDetail={vi.fn()} onToggleComparar={vi.fn()} onToggleFavorito={vi.fn()} />);
}

describe('ProductCard — promos de pago', () => {
  it('muestra sólo la mejor promo, en una línea con su texto corto', () => {
    renderCard({
      medios: ['Mercado Pago', 'Transferencia'],
      mejorPromo: { medio: 'Transferencia', red: null, tipo: 'descuento', cuotas: null, pct: 15 },
    });
    expect(screen.getByText('15% con Transferencia').closest('.card-promo')).not.toBeNull();
  });

  it('los iconos de medios de pago ya no viven en la card', () => {
    renderCard({
      medios: ['Mercado Pago', 'Transferencia'],
      mejorPromo: { medio: 'Transferencia', red: null, tipo: 'descuento', cuotas: null, pct: 15 },
    });
    expect(screen.queryByRole('img', { name: 'Mercado Pago' })).toBeNull();
  });

  it('sin promos la card no muestra línea de promo', () => {
    renderCard({ medios: [] });
    expect(document.querySelector('.card-promo')).toBeNull();
  });

  it('medios sin mejorPromo (sólo recargos): ninguna línea de promo', () => {
    renderCard({ medios: ['Visa'] });
    expect(document.querySelector('.card-promo')).toBeNull();
    expect(screen.queryByRole('img', { name: 'Visa' })).toBeNull();
  });
});
