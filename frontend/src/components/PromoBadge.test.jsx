import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import PromoBadge from './PromoBadge';

describe('PromoBadge', () => {
  it('muestra la mejor promo con su texto corto', () => {
    render(<PromoBadge product={{ mejorPromo: { medio: 'Transferencia', red: null, tipo: 'descuento', cuotas: null, pct: 15 } }} />);
    expect(screen.getByText('15% con Transferencia')).toBeInTheDocument();
  });
  it('sin mejorPromo no pinta nada', () => {
    const { container } = render(<PromoBadge product={{ medios: ['Visa'] }} />);
    expect(container).toBeEmptyDOMElement();
  });
});
