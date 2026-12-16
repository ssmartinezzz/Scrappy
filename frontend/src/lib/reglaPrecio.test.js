import { describe, expect, it } from 'vitest';
import { posicionPrecio, reglaPrecio, zonaPrecio } from './reglaPrecio';

const stats = { q1: 100, median: 150, q3: 200, fence_low: 0, fence_high: 350 };

describe('posicionPrecio', () => {
  it('q1 cae en el 30% y q3 en el 70%', () => {
    expect(posicionPrecio(100, stats)).toBeCloseTo(0.3);
    expect(posicionPrecio(200, stats)).toBeCloseTo(0.7);
  });

  it('dentro de la banda interpola entre 30% y 70%', () => {
    expect(posicionPrecio(150, stats)).toBeCloseTo(0.5);
  });

  it('debajo de q1 interpola de 0 a 30% desde el límite inferior', () => {
    expect(posicionPrecio(50, stats)).toBeCloseTo(0.15);
    expect(posicionPrecio(0, stats)).toBe(0);
  });

  it('arriba de q3 interpola de 70% a 100% hasta el límite superior', () => {
    expect(posicionPrecio(275, stats)).toBeCloseTo(0.85);
  });

  it('un precio fuera de los límites se recorta a 0 y a 1', () => {
    expect(posicionPrecio(-10, stats)).toBe(0);
    expect(posicionPrecio(10000, stats)).toBe(1);
  });

  it('un fence_low negativo se toma como 0', () => {
    expect(posicionPrecio(50, { ...stats, fence_low: -80 })).toBeCloseTo(0.15);
  });

  it('sin fence_high usa q3 + 1,5 * (q3 - q1)', () => {
    expect(posicionPrecio(275, { q1: 100, q3: 200 })).toBeCloseTo(0.7 + 0.3 * (75 / 150));
    expect(posicionPrecio(350, { q1: 100, q3: 200, fence_high: 150 })).toBe(1);
  });

  it('sin fence_low usa q1 - 1,5 * (q3 - q1), con piso en 0', () => {
    expect(posicionPrecio(0, { q1: 100, q3: 200 })).toBe(0);
    expect(posicionPrecio(25, { q1: 100, q3: 200 })).toBeCloseTo(0.3 * (25 / 100));
  });

  it('abstención: sin q1 o q3, o con q3 <= q1, no hay posición', () => {
    expect(posicionPrecio(100, null)).toBeNull();
    expect(posicionPrecio(100, {})).toBeNull();
    expect(posicionPrecio(100, { q1: 100 })).toBeNull();
    expect(posicionPrecio(100, { q1: 200, q3: 200 })).toBeNull();
    expect(posicionPrecio(100, { q1: 300, q3: 200 })).toBeNull();
    expect(posicionPrecio(undefined, stats)).toBeNull();
    expect(posicionPrecio(NaN, stats)).toBeNull();
  });
});

describe('zonaPrecio', () => {
  it('debajo, dentro y arriba, con los bordes adentro', () => {
    expect(zonaPrecio(99, stats)).toBe('debajo');
    expect(zonaPrecio(100, stats)).toBe('dentro');
    expect(zonaPrecio(200, stats)).toBe('dentro');
    expect(zonaPrecio(201, stats)).toBe('arriba');
  });

  it('sin stats usables no hay zona', () => {
    expect(zonaPrecio(100, undefined)).toBeNull();
    expect(zonaPrecio(100, { q1: 5, q3: 5 })).toBeNull();
  });
});

describe('reglaPrecio', () => {
  it('junta zona, posición y el texto en palabras', () => {
    expect(reglaPrecio(50, stats)).toEqual({ zona: 'debajo', pos: expect.closeTo(0.15), texto: 'Debajo de lo habitual' });
    expect(reglaPrecio(150, stats).texto).toBe('Dentro de lo habitual');
    expect(reglaPrecio(250, stats).texto).toBe('Arriba de lo habitual');
  });

  it('null cuando no se puede medir', () => {
    expect(reglaPrecio(50, {})).toBeNull();
  });
});
