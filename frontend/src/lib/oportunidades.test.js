import { describe, expect, it } from 'vitest';
import {
  EXCLUIR_CATEGORIAS, SENALES, SENALES_OTRAS, SENALES_POSITIVAS, ahorro, armarFila, elegirDestacados, etiquetaDelTotal,
  lineaSenal, opcionesDeOrden, ordenDeQuery, ordenPorDefecto, porcentajeDelTotal, rubroDeQuery, rutaOportunidades,
  senalDe, senalesPositivas,
} from './oportunidades';

const prod = (n, extra = {}) => ({
  url: `https://tienda.test/p/${n}`, nombre: `Producto ${n}`, sitio: 'Tienda', categoria: `Cat ${n}`, precio: 1000, precioOrig: null,
  ml: { badges: [], ofertaReal: false }, ...extra,
});

const conSenales = (n, badges, extra = {}) => prod(n, { ...extra, ml: { badges, ofertaReal: extra.ofertaReal ?? false } });

describe('oportunidades helpers', () => {
  it('the fixed junk exclusion is Otros and Alimentos', () => {
    expect(EXCLUIR_CATEGORIAS).toEqual(['Otros', 'Alimentos']);
  });

  it('rubroDeQuery accepts only the rubro vocabulary', () => {
    expect(rubroDeQuery(new URLSearchParams('rubro=tecnologia'))).toBe('tecnologia');
    expect(rubroDeQuery(new URLSearchParams('rubro=bogus'))).toBe('');
    expect(rubroDeQuery(new URLSearchParams(''))).toBe('');
  });

  it('rutaOportunidades keeps ?rubro= and ?orden= only when set', () => {
    expect(rutaOportunidades('')).toBe('/analisis/oportunidades');
    expect(rutaOportunidades('hogar')).toBe('/analisis/oportunidades?rubro=hogar');
    expect(rutaOportunidades('hogar', 'all_time_low')).toBe('/analisis/oportunidades/all_time_low?rubro=hogar');
    expect(rutaOportunidades('', 'all_time_low')).toBe('/analisis/oportunidades/all_time_low');
    expect(rutaOportunidades('hogar', 'all_time_low', 'precio_desc')).toBe('/analisis/oportunidades/all_time_low?rubro=hogar&orden=precio_desc');
  });
});

describe('SENALES', () => {
  it('owns title, sentence and order of every badge, the four positive ones in page order', () => {
    expect(SENALES_POSITIVAS.map(s => [s.badge, s.orden])).toEqual([
      ['all_time_low', 'baja_historica'],
      ['verified_deal', 'desc_pct'],
      ['below_market', 'mercado_asc'],
      ['price_dropping', 'baja_historica'],
    ]);
    expect(SENALES_OTRAS.map(s => s.badge)).toEqual(['trending', 'above_market', 'fake_discount']);
    expect(SENALES.every(s => s.titulo && s.frase && s.listado)).toBe(true);
    expect(senalDe('trending').titulo).toBe('En demanda');
    expect(senalDe('nope')).toBeNull();
  });

  it('orders a drill-down by its own signal, with the price orders as alternatives', () => {
    expect(ordenPorDefecto('verified_deal')).toBe('desc_pct');
    expect(ordenPorDefecto('trending')).toBe('precio_asc');
    expect(opcionesDeOrden('below_market')).toEqual(['mercado_asc', 'precio_asc', 'precio_desc']);
    expect(opcionesDeOrden('trending')).toEqual(['precio_asc', 'precio_desc']);
  });

  it('reads ?orden= only when it is one of the options of that signal', () => {
    expect(ordenDeQuery(new URLSearchParams('orden=precio_desc'), 'all_time_low')).toBe('precio_desc');
    expect(ordenDeQuery(new URLSearchParams('orden=desc_pct'), 'all_time_low')).toBe('baja_historica');
    expect(ordenDeQuery(new URLSearchParams(''), 'all_time_low')).toBe('baja_historica');
  });
});

describe('ahorro', () => {
  it('is the pesos saved only for a verified offer with a positive difference', () => {
    expect(ahorro(prod(1, { precio: 19900, precioOrig: 66900, ml: { ofertaReal: true } }))).toBe(47000);
  });

  it('abstains when the offer is not verified, the price did not drop or data is missing', () => {
    expect(ahorro(prod(1, { precio: 19900, precioOrig: 66900, ml: { ofertaReal: false } }))).toBeNull();
    expect(ahorro(prod(1, { precio: 100, precioOrig: 100, ml: { ofertaReal: true } }))).toBeNull();
    expect(ahorro(prod(1, { precio: 100, precioOrig: 50, ml: { ofertaReal: true } }))).toBeNull();
    expect(ahorro(prod(1, { precio: 100, precioOrig: null, ml: { ofertaReal: true } }))).toBeNull();
    expect(ahorro(undefined)).toBeNull();
  });
});

describe('senalesPositivas', () => {
  it('lists the positive signals a product meets in page order, ignoring the others', () => {
    const p = conSenales(1, ['trending', 'below_market', 'all_time_low']);
    expect(senalesPositivas(p).map(s => s.badge)).toEqual(['all_time_low', 'below_market']);
  });

  it('falls back to the single badge field', () => {
    expect(senalesPositivas({ ml: { badge: 'verified_deal' } }).map(s => s.badge)).toEqual(['verified_deal']);
    expect(senalesPositivas({})).toEqual([]);
  });
});

describe('elegirDestacados', () => {
  it('keeps only products with two or more positive signals', () => {
    const lista = [conSenales(1, ['all_time_low']), conSenales(2, ['all_time_low', 'below_market']), conSenales(3, ['trending', 'above_market'])];
    expect(elegirDestacados(lista).map(p => p.url)).toEqual([lista[1].url]);
  });

  it('sorts by number of signals, then pesos saved, then url', () => {
    const tres = conSenales(9, ['all_time_low', 'below_market', 'verified_deal']);
    const ahorraMas = conSenales(5, ['all_time_low', 'below_market'], { precio: 100, precioOrig: 900, ofertaReal: true });
    const ahorraMenos = conSenales(4, ['all_time_low', 'below_market'], { precio: 100, precioOrig: 200, ofertaReal: true });
    const empateB = conSenales(2, ['all_time_low', 'below_market']);
    const empateA = conSenales(1, ['all_time_low', 'below_market']);
    const orden = elegirDestacados([empateB, ahorraMenos, empateA, ahorraMas, tres]).map(p => p.url);
    expect(orden).toEqual([tres, ahorraMas, ahorraMenos, empateA, empateB].map(p => p.url));
  });

  it('keeps one per category and one per name and store, and caps the list', () => {
    const a = conSenales(1, ['all_time_low', 'below_market'], { categoria: 'Camisa' });
    const mismaCategoria = conSenales(2, ['all_time_low', 'below_market'], { categoria: 'Camisa' });
    const mismoNombre = conSenales(3, ['all_time_low', 'below_market'], { nombre: '  producto 1 ', sitio: 'TIENDA' });
    const otras = Array.from({ length: 8 }, (_, i) => conSenales(10 + i, ['all_time_low', 'below_market']));
    const elegidos = elegirDestacados([a, mismaCategoria, mismoNombre, ...otras], 5);
    expect(elegidos).toHaveLength(5);
    expect(elegidos[0].url).toBe(a.url);
    expect(elegidos.map(p => p.url)).not.toContain(mismaCategoria.url);
    expect(elegidos.map(p => p.url)).not.toContain(mismoNombre.url);
  });

  it('counts a product once when it comes from several lists, and is empty without candidates', () => {
    const p = conSenales(1, ['all_time_low', 'below_market']);
    expect(elegirDestacados([p, p, { ...p }])).toHaveLength(1);
    expect(elegirDestacados([])).toEqual([]);
    expect(elegirDestacados(null)).toEqual([]);
  });
});

describe('armarFila', () => {
  const de = (n, categoria) => prod(n, { categoria });

  it('drops the featured products, including the same product under another url, and duplicates', () => {
    const destacado = prod(1);
    const lista = [destacado, prod(2, { nombre: destacado.nombre, sitio: destacado.sitio }), prod(3), prod(4, { nombre: 'Producto 3' }), prod(5)];
    expect(armarFila(lista, { excluir: [destacado] }).map(p => p.url)).toEqual([prod(3).url, prod(5).url]);
  });

  it('caps each category at two while there are other products', () => {
    const lista = [de(1, 'A'), de(2, 'A'), de(3, 'A'), de(4, 'B'), de(5, 'B'), de(6, 'B'), de(7, 'C')];
    const fila = armarFila(lista, { max: 5, porCategoria: 2 });
    expect(fila.map(p => p.url)).toEqual([1, 2, 4, 5, 7].map(n => prod(n).url));
  });

  it('fills up with the skipped ones, in order, when the row is short', () => {
    const lista = [de(1, 'A'), de(2, 'A'), de(3, 'A'), de(4, 'A'), de(5, 'B')];
    expect(armarFila(lista, { max: 10, porCategoria: 2 }).map(p => p.url)).toEqual([1, 2, 5, 3, 4].map(n => prod(n).url));
    expect(armarFila(lista, { max: 4, porCategoria: 2 }).map(p => p.url)).toEqual([1, 2, 5, 3].map(n => prod(n).url));
  });

  it('leaves the products of an earlier row for the end', () => {
    const lista = [de(1, 'A'), de(2, 'B'), de(3, 'C'), de(4, 'D')];
    const fila = armarFila(lista, { yaMostrados: [lista[0], lista[2]] });
    expect(fila.map(p => p.url)).toEqual([2, 4, 1, 3].map(n => prod(n).url));
    expect(armarFila(lista, { yaMostrados: lista, max: 2 })).toHaveLength(2);
  });

  it('caps the row at ten by default and tolerates no input', () => {
    const lista = Array.from({ length: 30 }, (_, i) => de(i, `Cat ${i % 15}`));
    expect(armarFila(lista)).toHaveLength(10);
    expect(armarFila(null)).toEqual([]);
  });
});

describe('lineaSenal', () => {
  it('prefers the saving', () => {
    const p = conSenales(1, ['all_time_low', 'below_market'], { precio: 19900, precioOrig: 66900, ofertaReal: true });
    expect(lineaSenal(p, 'all_time_low')).toMatchObject({ clave: 'ahorro', etiqueta: 'Ahorrás $47.000' });
  });

  it('otherwise names the next positive signal other than the section\'s', () => {
    const p = conSenales(1, ['all_time_low', 'price_dropping']);
    expect(lineaSenal(p, 'all_time_low').etiqueta).toBe('Bajando de precio');
    expect(lineaSenal(p, 'price_dropping').etiqueta).toBe('Mínimo histórico');
  });

  it('abstains when there is nothing else to say', () => {
    expect(lineaSenal(conSenales(1, ['all_time_low']), 'all_time_low')).toBeNull();
    expect(lineaSenal(conSenales(1, ['trending']), 'all_time_low')).toBeNull();
  });
});

describe('shares of the total', () => {
  it('are true percentages of the total', () => {
    expect(porcentajeDelTotal(93221, 166328)).toBeCloseTo(56.05, 1);
    expect(etiquetaDelTotal(93221, 166328)).toBe('56% del total');
    expect(etiquetaDelTotal(23201, 166328)).toBe('14% del total');
    expect(etiquetaDelTotal(10995, 166328)).toBe('7% del total');
  });

  it('never rounds a present signal down to nothing and abstains without a total', () => {
    expect(etiquetaDelTotal(3, 166328)).toBe('menos del 1% del total');
    expect(etiquetaDelTotal(5, undefined)).toBeNull();
    expect(etiquetaDelTotal(5, 0)).toBeNull();
    expect(porcentajeDelTotal(5, 0)).toBeNull();
  });
});
