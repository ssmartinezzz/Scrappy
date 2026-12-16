import { render } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';

import ProductGrid from '@/components/ProductGrid';

vi.mock('@/api', async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, addFavorito: vi.fn(), removeFavorito: vi.fn() };
});

const SEGMENTO = 'remera/compresion';

function producto(url, ml) {
  return {
    url,
    nombre: `Producto ${url}`,
    sitio: 'Freres',
    precio: 60000,
    precioOrig: null,
    categoria: 'Remera',
    talles: [],
    cantidadUnidades: 1,
    ml,
  };
}

function renderGrid(prods, meta) {
  return render(
    <ProductGrid
      prods={prods}
      view="grid"
      meta={meta}
      catStats={{ Remera: { q1: 10000, median: 20000, q3: 30000, fence_low: 0, fence_high: 50000 } }}
      hasMore={false}
      total={prods.length}
      comparar={[]}
      favoritos={[]}
      onOpenDetail={() => {}}
      onToggleComparar={() => {}}
      onToggleFavorito={() => {}}
      onLoadMore={() => {}}
    />
  );
}

describe('ProductGrid — cada tarjeta compara contra el segmento con el que se puntuó', () => {
  const meta = { segmentosStats: { [SEGMENTO]: { etiqueta: 'Remera · Compresión', q1: 70000, median: 85000, q3: 100000, fence_low: 40000, fence_high: 130000 } } };

  it('la regla de la tarjeta usa las stats de meta.segmentosStats[ml.segmento]', () => {
    const { container } = renderGrid([producto('https://t.test/a', { segmento: SEGMENTO })], meta);

    const reglas = container.querySelectorAll('.regla-pista');
    expect(reglas).toHaveLength(1);
    expect(reglas[0]).toHaveAttribute('aria-label', 'Debajo de lo habitual');
  });

  it('una tarjeta sin ml.segmento, o con uno sin stats, cae a la categoría', () => {
    const { container } = renderGrid([
      producto('https://t.test/b', {}),
      producto('https://t.test/c', { segmento: 'otro/segmento' }),
    ], meta);

    const reglas = container.querySelectorAll('.regla-pista');
    expect(reglas).toHaveLength(2);
    reglas.forEach(r => expect(r).toHaveAttribute('aria-label', 'Arriba de lo habitual'));
  });
});
