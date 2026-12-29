import { describe, expect, it } from 'vitest';

import { armarEntradas, contarPorTipo, ordenarEntradas } from './guardados';
import { PASTEL_RUBRO, TONO_RUBRO } from './pasteles';

const producto = (url, extra) => ({ url, nombre: url, sitio: 'Tienda', precio: 100, ...extra });

describe('guardados', () => {
  it('sin stock y descontinuados van al final en todos los órdenes', () => {
    const entradas = armarEntradas({ favoritos: [
      producto('b', { precio: 1, stock: 'sin_stock' }), producto('d', { precio: 30 }), producto('a', { precio: 2, descontinuado: true }), producto('c', { precio: 20 }),
    ] });
    const nombres = orden => ordenarEntradas(entradas, orden).map(e => e.nombre).join('');

    expect(nombres('recientes')).toBe('dcba');
    expect(nombres('menor')).toBe('cdba');
    expect(nombres('mayor')).toBe('dcab');
    expect(nombres('nombre')).toBe('cdab');
  });

  it('un producto sin precio nunca es el más barato', () => {
    const entradas = armarEntradas({ favoritos: [producto('sin', { precio: 0 }), producto('con')] });

    expect(ordenarEntradas(entradas, 'menor').map(e => e.nombre)).toEqual(['con', 'sin']);
  });

  it('el porcentaje sólo sale con una oferta verificada; el precio anterior, siempre que sea mayor', () => {
    const [real, dudosa, igual] = armarEntradas({ favoritos: [
      producto('a', { precioOrig: 200, ml: { ofertaReal: true } }),
      producto('b', { precioOrig: 200, ml: { ofertaReal: false } }),
      producto('c', { precioOrig: 100, ml: { ofertaReal: true } }),
    ] });

    expect([real.precioOrig, real.descuento]).toEqual([200, 50]);
    expect([dudosa.precioOrig, dudosa.descuento]).toEqual([200, null]);
    expect([igual.precioOrig, igual.descuento]).toEqual([null, null]);
  });

  it('nombra las partes de cada colección en singular y plural', () => {
    const entradas = armarEntradas({
      outfits: [{ id: 1, nombre: 'Uno', slots: [{ nombre: 'x' }] }],
      pcs: [{ id: 1, picks: [{ nombre: 'x' }, { nombre: 'y' }] }],
    });

    expect(entradas.map(e => e.meta)).toEqual(['Outfit, 1 prenda', 'PC, 2 componentes']);
    expect(new Set(entradas.map(e => e.clave)).size).toBe(2);
    expect(contarPorTipo(entradas)).toEqual({ todos: 2, producto: 0, outfit: 1, pc: 1 });
  });

  it('cada rubro con pastel tiene su tono oscuro', () => {
    expect(Object.keys(TONO_RUBRO)).toEqual(Object.keys(PASTEL_RUBRO));
  });
});
