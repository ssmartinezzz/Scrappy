import { describe, expect, it } from 'vitest';

import { PRECIO_PISO, PRECIO_TECHO, posicionPrecio, rangoPrecios } from './reglaRango';

describe('posicionPrecio', () => {
  it('spans 0 to 100 on a log scale and clamps outside it', () => {
    expect(posicionPrecio(PRECIO_PISO)).toBeCloseTo(0);
    expect(posicionPrecio(PRECIO_TECHO)).toBeCloseTo(100);
    expect(posicionPrecio(Math.sqrt(PRECIO_PISO * PRECIO_TECHO))).toBeCloseTo(50);
    expect(posicionPrecio(1)).toBeCloseTo(0);
    expect(posicionPrecio(9e9)).toBeCloseTo(100);
  });

  it.each([0, -1, Number.NaN, Infinity, undefined, null])('has no position for %s', valor => {
    expect(posicionPrecio(valor)).toBeNull();
  });
});

describe('rangoPrecios', () => {
  it('is null without any usable end', () => {
    expect(rangoPrecios(0, Number.NaN, 5000)).toBeNull();
  });

  it('collapses to the usable end and drops an unusable median', () => {
    const rango = rangoPrecios(undefined, 10_000, 0);
    expect(rango.desde).toBe(rango.hasta);
    expect(rango.medio).toBeNull();
  });

  it('orders swapped ends and keeps the median inside them', () => {
    const rango = rangoPrecios(100_000, 10_000, 3000);
    expect(rango.desde).toBeLessThan(rango.hasta);
    expect(rango.medio).toBe(rango.desde);
  });
});
