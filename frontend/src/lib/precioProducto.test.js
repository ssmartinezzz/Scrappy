import { describe, expect, it } from 'vitest';
import { descuentoPct, dinero } from './precioProducto';

describe('dinero', () => {
  it('formatea es-AR con $ y sin ARS', () => {
    expect(dinero(82999)).toBe('$82.999');
    expect(dinero(0)).toBe('$0');
  });
});

describe('descuentoPct', () => {
  const p = (o) => ({ precio: 31000, precioOrig: 100000, ml: { ofertaReal: true }, ...o });

  it('redondea (1 - precio / original)', () => {
    expect(descuentoPct(p({}))).toBe(69);
    expect(descuentoPct(p({ precio: 82999, precioOrig: 100000 }))).toBe(17);
  });

  it('sólo con ofertaReal', () => {
    expect(descuentoPct(p({ ml: { ofertaReal: false } }))).toBeNull();
    expect(descuentoPct(p({ ml: undefined }))).toBeNull();
  });

  it('sólo con precio original mayor que el actual', () => {
    expect(descuentoPct(p({ precioOrig: 31000 }))).toBeNull();
    expect(descuentoPct(p({ precioOrig: null }))).toBeNull();
    expect(descuentoPct(p({ precioOrig: 31100 }))).toBeNull();
  });
});
