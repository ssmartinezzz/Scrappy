import { describe, expect, it } from 'vitest';

import { appLayoutReducer } from './AppLayout';

const estado = { prods: [], totalProds: 0, meta: null, pag: 1 };
const pagina = (urls, segmentosStats) => ({
  type: 'APPEND_PRODS',
  payload: { prods: urls.map(url => ({ url })), total: 4, meta: { segmentosStats } },
});

describe('AppLayout reducer — APPEND_PRODS keeps the segment stats of earlier pages', () => {
  it('merges meta.segmentosStats across pages so a card from page 1 still finds its segment', () => {
    const uno = appLayoutReducer(estado, pagina(['a'], { 'almacenamiento/nvme': { n: 12 } }));
    const dos = appLayoutReducer(uno, pagina(['b'], { 'ram/ddr5': { n: 30 } }));

    expect(Object.keys(dos.meta.segmentosStats).sort()).toEqual(['almacenamiento/nvme', 'ram/ddr5']);
  });

  it('lets a later page refresh the stats of a segment both pages carry', () => {
    const uno = appLayoutReducer(estado, pagina(['a'], { 'ram/ddr5': { n: 30 } }));
    const dos = appLayoutReducer(uno, pagina(['b'], { 'ram/ddr5': { n: 31 } }));

    expect(dos.meta.segmentosStats['ram/ddr5'].n).toBe(31);
  });

  it('keeps the previous meta when a page arrives without one', () => {
    const uno = appLayoutReducer(estado, pagina(['a'], { 'ram/ddr5': { n: 30 } }));
    const dos = appLayoutReducer(uno, { type: 'APPEND_PRODS', payload: { prods: [{ url: 'b' }], total: 4 } });

    expect(dos.meta.segmentosStats['ram/ddr5'].n).toBe(30);
  });
});
