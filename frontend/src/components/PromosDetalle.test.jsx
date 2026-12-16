import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import PromosDetalle from './PromosDetalle';

const promo = (o) => ({
  sitio: 'Tienda', medio: { nombre: 'Santander', tipo: 'banco' }, red: { nombre: 'Visa' },
  tipo: 'cuotas_sin_interes', cuotas: 12, pct: null, alcance: 'sitio',
  vigenciaDesde: null, vigenciaHasta: null, textoFuente: 't', vistoAt: '2026-11-10T10:00:00Z', ...o,
});

const descuento = (medio, pct, o = {}) =>
  promo({ medio: { nombre: medio, tipo: 'medio' }, red: null, tipo: 'descuento', cuotas: null, pct, ...o });

describe('PromosDetalle', () => {
  it('sin promos no hay sección', () => {
    const { container } = render(<PromosDetalle promos={[]} />);
    expect(container).toBeEmptyDOMElement();
    const b = render(<PromosDetalle />);
    expect(b.container).toBeEmptyDOMElement();
  });

  it('agrupa por beneficio: cifra grande, medios con icono y sus redes', () => {
    render(<PromosDetalle promos={[
      promo({}),
      promo({ red: { nombre: 'Mastercard' } }),
      descuento('Transferencia', 15),
    ]} />);
    expect(screen.getByRole('heading', { name: 'Cómo pagar' })).toBeInTheDocument();
    const grupos = screen.getAllByRole('listitem').filter(li => li.classList.contains('promo-grupo'));
    expect(grupos).toHaveLength(2);
    expect(within(grupos[0]).getByText('15%')).toBeInTheDocument();
    expect(within(grupos[0]).getByText('De descuento con Transferencia')).toBeInTheDocument();
    expect(within(grupos[1]).getByText('12')).toBeInTheDocument();
    expect(within(grupos[1]).getByText('Cuotas sin interés')).toBeInTheDocument();
    expect(grupos[1].querySelector('.promo-medio-nombre')).toHaveTextContent('Santander · Visa, Mastercard');
    expect(within(grupos[1]).getByRole('img', { name: 'Santander' })).toBeInTheDocument();
  });

  it('muestra la condición sólo cuando el texto fuente la dice con claridad', () => {
    render(<PromosDetalle promos={[
      descuento('GOcuotas', 20, { textoFuente: '20% de reintegro (tope $10.000 por compra) con Go Cuotas, los jueves' }),
      descuento('MODO', 10, { textoFuente: '10% OFF' }),
    ]} />);
    expect(screen.getByText('Los jueves · Tope $10.000 por compra')).toBeInTheDocument();
    expect(screen.getByText('De reintegro con GOcuotas')).toBeInTheDocument();
    expect(screen.getAllByText(/Los |Tope/)).toHaveLength(1);
  });

  it('muestra 4 grupos y "Ver las N promos" despliega el resto', async () => {
    const lista = [
      descuento('A', 50), descuento('B', 40), descuento('C', 30), descuento('D', 20), descuento('E', 10),
      promo({ cuotas: 6 }), promo({ cuotas: 6, red: { nombre: 'Mastercard' } }),
    ];
    render(<PromosDetalle promos={lista} />);
    const items = () => screen.getAllByRole('listitem').filter(li => li.classList.contains('promo-grupo'));
    expect(items()).toHaveLength(4);
    const boton = screen.getByRole('button', { name: 'Ver las 7 promos' });
    expect(boton).toHaveAttribute('aria-expanded', 'false');

    await userEvent.click(boton);

    expect(items()).toHaveLength(6);
    expect(screen.getByRole('button', { name: 'Ver menos' })).toHaveAttribute('aria-expanded', 'true');
  });

  it('con 4 grupos o menos no hay botón', () => {
    render(<PromosDetalle promos={[promo({}), descuento('A', 10)]} />);
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });
});
