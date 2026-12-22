import { describe, expect, it } from 'vitest';
import { chipsAplicados, chipsDeBusqueda } from './chips';
import { buscarMarcas, indiceDeMarcas, marcasTop } from './marcas';
import { PASOS, franjaElegida, leerPrecio, posicionDe, precioEn } from './precio';
import { separarTalles } from './talles';
import { FACETS, MARCAS } from '../../test/filtrosFixtures';

const VACIO = {
  categorias: [], subCategoria: [], marca: [], talles: [], genero: '', badge: '', segment: '', fit: '', estampado: '',
  escote: '', deporte: '', colorDominante: '', gymrat: false, pack: false, gymSubcatFiltro: null, busq: '', rubroFiltro: '', sitioFiltro: '',
};

describe('brand index', () => {
  it('holds every brand once, by initial, accents folded and digits under #', () => {
    const indice = indiceDeMarcas(MARCAS);

    expect([...indice.values()].flat()).toHaveLength(Object.keys(MARCAS).length);
    expect(indice.get('A').map(m => m.nombre)).toEqual(['Adidas', 'AMPK', 'Asics', 'Ayrun']);
    expect(indice.get('E')[0].nombre).toBe('Éclair');
    expect(indice.get('#')[0].nombre).toBe('47 Street');
  });

  it('ranks the top and searches without accents', () => {
    expect(marcasTop(MARCAS, 2).map(m => m.nombre)).toEqual(['Adidas', 'Nike']);
    expect(buscarMarcas(MARCAS, 'eclair').map(m => m.nombre)).toEqual(['Éclair']);
  });
});

describe('size split', () => {
  it('separates shoe, clothing and the rest without dropping any', () => {
    const grupos = separarTalles(FACETS.talles);

    expect(grupos.calzado).toEqual(['28', '36', '36.5', '42']);
    expect(grupos.ropa).toEqual(['S', 'M', 'XL']);
    expect(grupos.otros).toEqual(['2 años']);
    expect(separarTalles({ 'S/M': 1, 'ÚNICO': 1, 120: 1 })).toMatchObject({ ropa: ['S/M', 'ÚNICO'], otros: ['120'] });
  });
});

describe('price scale', () => {
  const franjas = FACETS.precios;

  it('reads the ends of the scale as no limit', () => {
    expect(precioEn(0, franjas)).toBeUndefined();
    expect(precioEn(PASOS, franjas)).toBeUndefined();
  });

  it('is logarithmic and round-trips within one step', () => {
    expect(precioEn(50, franjas)).toBeGreaterThan(65000);
    expect(precioEn(50, franjas)).toBeLessThan(76000);
    expect(posicionDe(precioEn(37, franjas), franjas, 0)).toBe(37);
  });

  it('clamps prices outside the scale', () => {
    expect(posicionDe(1, franjas, 0)).toBe(0);
    expect(posicionDe(9e9, franjas, 0)).toBe(PASOS);
    expect(posicionDe(undefined, franjas, PASOS)).toBe(PASOS);
  });

  it('highlights only the buckets inside a chosen range', () => {
    expect(franjaElegida({ desde: 10, hasta: 20 }, undefined, undefined)).toBe(false);
    expect(franjaElegida({ desde: 10, hasta: 20 }, 15, undefined)).toBe(true);
    expect(franjaElegida({ desde: 10, hasta: 20 }, 30, undefined)).toBe(false);
  });

  it('reads a typed price', () => {
    expect(leerPrecio('$ 80.000')).toBe(80000);
    expect(leerPrecio('')).toBeUndefined();
  });
});

describe('applied filter chips', () => {
  it('is empty when nothing is applied', () => {
    expect(chipsAplicados(VACIO)).toEqual([]);
    expect(chipsDeBusqueda(VACIO)).toEqual([]);
  });

  it('has one removal action per filter, colour included', () => {
    const chips = chipsAplicados({
      ...VACIO, categorias: ['Remera'], marca: ['Nike'], talles: ['42'], precioMin: 80000, precioMax: 250000,
      colorDominante: 'azul', gymrat: true,
    });

    expect(chips.map(c => c.texto)).toEqual(
      ['Remera', 'Nike', '$80.000 a $250.000', 'Talle 42', 'Color azul', 'Ropa para entrenar']);
    expect(chips[0].accion).toEqual({ type: 'TOGGLE_CAT', v: 'Remera' });
    expect(chips[2].accion.payload).toEqual({ precioMin: undefined, precioMax: undefined });
    expect(chips[4].accion.payload).toEqual({ colorDominante: '' });
    expect(chips[5].accion.payload).toEqual({ gymrat: false, gymSubcatFiltro: null });
  });
});
