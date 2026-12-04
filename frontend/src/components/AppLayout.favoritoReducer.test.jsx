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
