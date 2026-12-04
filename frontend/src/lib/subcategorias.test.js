import { describe, expect, it } from 'vitest';

import { chipPorSlug, subChipsDe } from './subcategorias';

const consola = {
  categoria: 'Consola',
  subCategorias: [
    { valor: 'playstation', etiqueta: 'PlayStation', count: 12 },
    { valor: 'nintendo switch', etiqueta: 'Nintendo Switch', count: 3 },
    { valor: 'pc portátil', etiqueta: 'PC portátil', count: 1 },
  ],
};

describe('subChipsDe', () => {
  it('turns the sub-categories the API sends for a category into chips, in the order received', () => {
    expect(subChipsDe(consola)).toEqual([
      { value: 'playstation', label: 'PlayStation' },
      { value: 'nintendo switch', label: 'Nintendo Switch' },
      { value: 'pc portátil', label: 'PC portátil' },
    ]);
  });

  it('gives no chips to a category the API sent without sub-categories, or to no category', () => {
    expect(subChipsDe({ categoria: 'Gabinete' })).toEqual([]);
    expect(subChipsDe({ categoria: 'Gabinete', subCategorias: [] })).toEqual([]);
    expect(subChipsDe(undefined)).toEqual([]);
  });
});

describe('chipPorSlug', () => {
  it('finds a chip from the slug of its stored value, accent included', () => {
    expect(chipPorSlug(subChipsDe(consola), 'pc-portatil')?.label).toBe('PC portátil');
    expect(chipPorSlug(subChipsDe(consola), 'nintendo-switch')?.value).toBe('nintendo switch');
  });

  it('finds nothing for an unknown slug or without chips', () => {
    expect(chipPorSlug(subChipsDe(consola), 'zzz')).toBeUndefined();
    expect(chipPorSlug(undefined, 'playstation')).toBeUndefined();
  });
});
