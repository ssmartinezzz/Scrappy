import { describe, expect, it } from 'vitest';
import { atajosDe, buscarCategorias, buscarEnRubros, fotoDeCategoria, losQueEntran, ordenarCategorias, resumenDeRubro } from './picks';

const cat = (categoria, count, resto = {}) => ({ categoria, count, mediana: 1000, picks: [], ...resto });
const tipo = (etiqueta, count) => ({ valor: etiqueta.toLowerCase(), etiqueta, count });
const nombres = cats => cats.map(c => c.categoria);

const notebook = cat('Notebook', 30, { subCategorias: [tipo('Gamer', 10), tipo('Oficina', 20)] });
const teclado = cat('Teclado', 50, { subCategorias: [tipo('Inalámbrico', 5), tipo('Gamer', 8)] });
const cats = [cat('Otros', 900), notebook, teclado, cat('Álbum', 1)];

describe('ordenarCategorias', () => {
  it('puts the biggest first and Otros last', () => {
    expect(nombres(ordenarCategorias(cats, 'productos'))).toEqual(['Teclado', 'Notebook', 'Álbum', 'Otros']);
  });
  it('sorts by name ignoring accents, with Otros last', () => {
    expect(nombres(ordenarCategorias(cats, 'nombre'))).toEqual(['Álbum', 'Notebook', 'Teclado', 'Otros']);
  });
});

describe('buscarCategorias', () => {
  it('returns every category for a blank search', () => {
    expect(buscarCategorias(cats, '  ')).toHaveLength(4);
  });
  it('ignores accents and case in names and types', () => {
    expect(nombres(buscarCategorias(cats, 'ALBUM').map(r => r.cat))).toEqual(['Álbum']);
    expect(buscarCategorias(cats, 'inalambrico')[0].tipos).toEqual(['inalámbrico']);
  });
  it('matches a category plus a type in the same search', () => {
    expect(buscarCategorias(cats, 'notebook gamer')).toEqual([{ cat: notebook, tipos: ['gamer'] }]);
  });
  it('matches from the start of a word, not inside it', () => {
    const pintura = cat('Pintura', 9, { subCategorias: [tipo('Enduido y Masilla', 3)] });
    expect(buscarCategorias([pintura], 'silla')).toEqual([]);
    expect(buscarCategorias([pintura], 'masilla')).toHaveLength(1);
  });
  it('returns nothing without a match', () => {
    expect(buscarCategorias(cats, 'zzz')).toEqual([]);
  });
  it('ignores types when they cannot be opened', () => {
    expect(buscarCategorias(cats, 'gamer', { conSubs: false })).toEqual([]);
  });
});

describe('buscarEnRubros', () => {
  it('finds categories of every rubro given, biggest first', () => {
    const rubros = [{ key: 'hogar', label: 'Hogar' }, { key: 'oficina', label: 'Oficina' }];
    const byRubro = { hogar: [cat('Silla', 4)], oficina: [cat('Silla', 9)] };
    expect(buscarEnRubros(rubros, byRubro, 'silla').map(r => r.rubro.key)).toEqual(['oficina', 'hogar']);
    expect(buscarEnRubros(rubros, byRubro, '')).toEqual([]);
  });
});

describe('fotoDeCategoria', () => {
  const picks = [{ img: 'barato', precio: 10 }, { img: 'medio', precio: 1100 }, { img: '', precio: 1000 }];
  it('takes the pick with a photo priced closest to the median', () => {
    expect(fotoDeCategoria(cat('X', 1, { picks }))).toBe('medio');
  });
  it('compares a pack by its unit price', () => {
    const pack = { img: 'pack', precio: 5000, precioUnitario: 1000 };
    expect(fotoDeCategoria(cat('X', 1, { picks: [...picks, pack] }))).toBe('pack');
  });
  it('falls back to the category image', () => {
    expect(fotoDeCategoria(cat('X', 1, { imgCat: 'propia' }))).toBe('propia');
  });
});

describe('resumenDeRubro', () => {
  const con = (nombre, count) => cat(nombre, count, { picks: [{ img: nombre, precio: 1000 }] });
  it('uses the chosen category for the photo and leaves Otros out of the shortcuts', () => {
    const r = resumenDeRubro('tecnologia', [con('Otros', 99), con('Teclado', 50), con('Notebook', 3)]);
    expect(r).toMatchObject({ img: 'Notebook', categorias: 3, productos: 152 });
    expect(nombres(r.principales)).toEqual(['Teclado', 'Notebook']);
  });
  it('falls back to the biggest category that is not Otros', () => {
    expect(resumenDeRubro('tecnologia', [con('Otros', 99), con('Mouse', 2), con('Teclado', 50)]).img).toBe('Teclado');
  });
});

describe('shortcuts', () => {
  it('puts the matching types first, then the biggest', () => {
    expect(atajosDe(notebook.subCategorias, ['gamer']).map(s => s.valor)).toEqual(['gamer', 'oficina']);
    expect(atajosDe(notebook.subCategorias).map(s => s.valor)).toEqual(['oficina', 'gamer']);
  });
  it('always shows at least one and stops when the row is full', () => {
    expect(losQueEntran(['Un nombre larguísimo que no entra en la fila', 'B'], 230)).toBe(1);
    expect(losQueEntran(['Corto', 'Corto'], 230)).toBe(2);
    expect(losQueEntran([], 230)).toBe(0);
  });
});
