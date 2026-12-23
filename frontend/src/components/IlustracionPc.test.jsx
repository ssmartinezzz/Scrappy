import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import IlustracionPc from './IlustracionPc';
import { PASTEL_PARTE } from '../lib/pasteles';

const PARTES = Object.keys(PASTEL_PARTE);

const dibujar = props => render(<IlustracionPc {...props} />).container.querySelector('svg');
const puestas = svg => [...svg.querySelectorAll('[data-puesta="true"]')].map(n => n.dataset.parte).sort();

describe('IlustracionPc', () => {
  it('is decorative: hidden from assistive tech, out of the tab order, no text', () => {
    const svg = dibujar({ partes: PARTES });

    expect(svg.getAttribute('aria-hidden')).toBe('true');
    expect(svg.getAttribute('focusable')).toBe('false');
    expect(svg.textContent).toBe('');
  });

  it('with no parts it still draws the empty case and board', () => {
    const svg = dibujar({});

    expect(puestas(svg)).toEqual([]);
    expect(svg.querySelector('[data-parte="gabinete"]')).not.toBeNull();
    expect(svg.querySelector('[data-parte="mother"]')).not.toBeNull();
    expect(svg.querySelector('[data-parte="bahia"]')).not.toBeNull();
  });

  it.each(PARTES)('adding only %s fills that part and no other', parte => {
    const svg = dibujar({ partes: [parte] });

    expect(puestas(svg)).toEqual([parte]);
  });

  it('draws the full build once per part, and ignores a part it does not know', () => {
    expect(puestas(dibujar({ partes: [...PARTES, 'cpu', 'teclado'] }))).toEqual([...PARTES].sort());
  });

  it('cables appear only when both ends are there', () => {
    const cables = partes => dibujar({ partes }).querySelectorAll('path[stroke-width="4"]').length;

    expect(cables(['fuente'])).toBe(0);
    expect(cables(['gpu'])).toBe(0);
    expect(cables(['gpu', 'fuente'])).toBe(1);
    expect(cables(['mother', 'gpu', 'fuente'])).toBe(2);
  });

  it('the compact version drops details and thickens the lines', () => {
    const completo = dibujar({ partes: PARTES });
    const compacto = dibujar({ partes: PARTES, detalle: false });
    const borde = svg => Number(svg.querySelectorAll('[data-parte="gabinete"] > rect')[2].getAttribute('stroke-width'));

    expect(compacto.querySelectorAll('*').length).toBeLessThan(completo.querySelectorAll('*').length / 1.5);
    expect(borde(compacto)).toBeCloseTo(borde(completo) * 1.5);
  });
});
