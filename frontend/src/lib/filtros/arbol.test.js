import { describe, expect, it } from 'vitest';
import { agrupar, armarArbol, buscarEnArbol, nombresDeCategorias, subcategoriasDe } from './arbol';
import { sugerencias } from './texto';
import { FACETS } from '../../test/filtrosFixtures';

const arbol = armarArbol(FACETS);
const rubro = clave => arbol.find(r => r.rubro === clave);

describe('armarArbol', () => {
  it('groups by rubro, ordered by products', () => {
    expect(arbol.map(r => r.rubro)).toEqual(['indumentaria', 'hogar', 'construccion', 'deporte']);
    expect(rubro('construccion').categorias.map(c => c.categoria)).toEqual(['Herramienta manual']);
  });

  it('keeps a category under each rubro that has it, with its own count', () => {
    expect(rubro('indumentaria').categorias.find(c => c.categoria === 'Mochila').n).toBe(100);
    expect(rubro('deporte').categorias).toEqual([{ categoria: 'Mochila', rubro: 'deporte', n: 30, subs: [] }]);
  });

  it('falls back to the flat facet when the tree is missing, and survives no facets', () => {
    expect(armarArbol({ categorias: { Remera: 2 } })[0]).toMatchObject({ rubro: 'indumentaria', n: 2 });
    expect(armarArbol({ arbolCategorias: [], categorias: { Remera: 2 } })).toHaveLength(1);
    expect(armarArbol(undefined)).toEqual([]);
  });

  it('defaults a blank rubro to indumentaria', () => {
    expect(armarArbol({ arbolCategorias: [{ categoria: 'X', rubro: '', n: 1 }] })[0].rubro).toBe('indumentaria');
  });
});

describe('agrupar', () => {
  it('splits indumentaria and keeps the unmatched in Otras, losing nothing', () => {
    const categorias = rubro('indumentaria').categorias;
    const grupos = agrupar('indumentaria', categorias);

    expect(grupos.map(g => g.grupo)).toEqual(['Calzado', 'Parte de arriba', 'Parte de abajo', 'Accesorios', 'Otras']);
    expect(grupos.at(-1).categorias.map(c => c.categoria)).toEqual(['Vestido']);
    expect(grupos.flatMap(g => g.categorias)).toHaveLength(categorias.length);
  });

  it.each([
    ['Pañuelo', 'Accesorios'], ['Cinturón', 'Accesorios'], ['Baggy', 'Parte de abajo'], ['Casaca', 'Parte de arriba'],
  ])('puts %s under %s', (categoria, grupo) => {
    expect(agrupar('indumentaria', [{ categoria }]).map(g => g.grupo)).toEqual([grupo]);
  });

  it('reads Spanish plurals', () => {
    const [calzado] = agrupar('indumentaria', [{ categoria: 'Botines' }, { categoria: 'Ojotas' }]);

    expect(calzado).toMatchObject({ grupo: 'Calzado', categorias: [{ categoria: 'Botines' }, { categoria: 'Ojotas' }] });
  });

  it('keeps other rubros in one group', () => {
    expect(agrupar('hogar', rubro('hogar').categorias)).toHaveLength(1);
  });
});

describe('search', () => {
  it('ignores accents and case, over categories and subcategories', () => {
    expect(buscarEnArbol(arbol, 'PANTALON').categorias.map(c => c.categoria)).toEqual(['Pantalón']);
    expect(buscarEnArbol(arbol, 'basica').subs).toEqual([{ valor: 'Básica', n: 90, categoria: 'Remera' }]);
  });

  it('adds up a category found in two rubros and can be limited to one', () => {
    expect(buscarEnArbol(arbol, 'mochila').categorias).toEqual([{ categoria: 'Mochila', n: 130 }]);
    expect(buscarEnArbol(arbol, 'mochila', 'deporte').categorias).toEqual([{ categoria: 'Mochila', n: 30 }]);
  });

  it('suggests close names for a typo and nothing for noise', () => {
    expect(sugerencias(nombresDeCategorias(arbol), 'zapatlla')).toEqual(['Zapatilla', 'Zapatilla Urbana']);
    expect(sugerencias(nombresDeCategorias(arbol), 'qqqq')).toEqual([]);
  });

  it('lists the subcategories of one category', () => {
    expect(subcategoriasDe(arbol, 'Remera').map(s => s.valor)).toEqual(['Básica', 'Oversize']);
  });
});
