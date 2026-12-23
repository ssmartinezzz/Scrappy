import { act, render } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { curvaBezier } from '../lib/motion';
import { useContador } from './useContador';

let cuadro;

beforeEach(() => {
  vi.spyOn(performance, 'now').mockReturnValue(0);
  vi.stubGlobal('requestAnimationFrame', paso => { cuadro = paso; return 1; });
  vi.stubGlobal('cancelAnimationFrame', () => {});
});

afterEach(() => {
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

function Cuenta({ valor, opciones }) {
  const nodo = useContador(valor, opciones);
  return <span ref={nodo}>{valor}</span>;
}

const avanzar = ms => act(() => { cuadro(ms); });

describe('useContador', () => {
  it('usa el formato, la duración y la curva pedidos', () => {
    const opciones = { formato: v => `n${v}`, duracion: 100, curva: t => t };
    const { container, rerender } = render(<Cuenta valor={0} opciones={opciones} />);

    rerender(<Cuenta valor={10} opciones={opciones} />);
    avanzar(50);
    expect(container.textContent).toBe('n5');
    avanzar(100);
    expect(container.textContent).toBe('n10');
  });

  it('por defecto cuenta porcentajes', () => {
    const { container, rerender } = render(<Cuenta valor={1} />);

    rerender(<Cuenta valor={3} />);
    avanzar(10000);

    expect(container.textContent).toMatch(/^\+?3([.,]0)?%$/);
  });
});

describe('curvaBezier', () => {
  it('va de 0 a 1 y la suave arranca adelantada', () => {
    const suave = curvaBezier(0.2, 0.8, 0.2, 1);

    expect([suave(-1), suave(0), suave(1), suave(2)]).toEqual([0, 0, 1, 1]);
    expect(suave(0.25)).toBeGreaterThan(0.6);
    expect(curvaBezier(0.25, 0.25, 0.75, 0.75)(0.3)).toBeCloseTo(0.3, 3);
  });
});
