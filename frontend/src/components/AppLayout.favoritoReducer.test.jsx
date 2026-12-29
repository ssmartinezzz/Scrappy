import { describe, expect, it } from 'vitest';

import { appLayoutReducer } from './AppLayout';

const estadoInicial = { favoritos: [], comparar: [] };

describe('AppLayout reducer — TOGGLE_FAVORITO conserva el stock', () => {
  it('guarda stock y vistoEnStockAt del producto para que el carrusel marque Sin stock', () => {
    const prod = {
      url: 'https://tienda.test/p/1', sitio: 'Tienda', nombre: 'SSD', img: 'x.jpg', precio: 10,
      stock: 'sin_stock', vistoEnStockAt: '2026-11-03T15:00:00Z',
    };

    const estado = appLayoutReducer(estadoInicial, { type: 'TOGGLE_FAVORITO', prod });

    expect(estado.favoritos).toHaveLength(1);
    expect(estado.favoritos[0]).toMatchObject({
      url: prod.url, descontinuado: false, stock: 'sin_stock', vistoEnStockAt: '2026-11-03T15:00:00Z',
    });
  });

  it('quitar un favorito existente lo saca de la lista', () => {
    const prod = { url: 'https://tienda.test/p/1', stock: 'en_stock' };
    const con = appLayoutReducer(estadoInicial, { type: 'TOGGLE_FAVORITO', prod });

    expect(appLayoutReducer(con, { type: 'TOGGLE_FAVORITO', prod }).favoritos).toEqual([]);
  });
});

describe('AppLayout reducer — sacar y devolver un guardado', () => {
  const estado = {
    favoritos: [{ url: 'a' }, { url: 'b' }, { url: 'c' }], savedOutfits: [{ id: 1 }, { id: 2 }], savedPcs: [{ id: 1 }],
  };

  it.each([
    ['producto', 'favoritos', 'b', { url: 'b' }, 1],
    ['outfit', 'savedOutfits', 1, { id: 1 }, 0],
    ['pc', 'savedPcs', 1, { id: 1 }, 0],
  ])('%s: sale de su colección y vuelve al mismo lugar', (tipo, coleccion, id, item, indice) => {
    const sin = appLayoutReducer(estado, { type: 'SACAR_GUARDADO', tipo, id });
    expect(sin[coleccion]).toEqual(estado[coleccion].filter((_, i) => i !== indice));

    expect(appLayoutReducer(sin, { type: 'DEVOLVER_GUARDADO', tipo, item, indice })).toEqual(estado);
  });

  it('devolver uno que ya está no lo duplica', () => {
    expect(appLayoutReducer(estado, { type: 'DEVOLVER_GUARDADO', tipo: 'producto', item: { url: 'a' }, indice: 2 })).toBe(estado);
  });
});
