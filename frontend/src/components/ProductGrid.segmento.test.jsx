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
      catStats={{ Remera: { median: 20000, fence_high: 50000 } }}
      hasMore={false}
      total={prods.length}
      comparar={[]}
      favoritos={[]}
      onOpenDetail={() => {}}
      onToggleComparar={() => {}}
      onToggleFavorito={() => {}}
      onLoadMore={() => {}}
      onDeleteProducto={() => {}}
    />
  );
}

describe('ProductGrid — cada tarjeta compara contra el segmento con el que se puntuó', () => {
  const meta = { segmentosStats: { [SEGMENTO]: { etiqueta: 'Remera · Compresión', median: 100000, fence_high: 120000 } } };

  it('la barra de la tarjeta usa las stats de meta.segmentosStats[ml.segmento]', () => {
    const { container } = renderGrid([producto('https://t.test/a', { segmento: SEGMENTO })], meta);

    expect(container.querySelector('.card-price-bar-fill').style.width).toBe('50%');
  });

  it('una tarjeta sin ml.segmento, o con uno sin stats, cae a la categoría', () => {
    const { container } = renderGrid([
      producto('https://t.test/b', {}),
      producto('https://t.test/c', { segmento: 'otro/segmento' }),
    ], meta);

    const barras = container.querySelectorAll('.card-price-bar-fill');
    expect(barras).toHaveLength(2);
    barras.forEach(b => expect(b.style.width).toBe('100%'));
  });
});
