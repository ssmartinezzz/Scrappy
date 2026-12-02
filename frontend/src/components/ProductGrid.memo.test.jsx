import { useCallback, useReducer } from 'react';
import { fireEvent, render } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import ProductGrid from '@/components/ProductGrid';
import ProductCardMemo from '@/components/ProductCard';

vi.mock('@/api', async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, addFavorito: vi.fn(), removeFavorito: vi.fn() };
});

const EMPTY_CAT_STATS = {};
const EMPTY_META = {};
const EMPTY_COMPARAR = [];

function buildProducts(n) {
  return Array.from({ length: n }, (_, i) => ({
    url: `https://tienda.test/p/${i}`,
    nombre: `Producto ${i}`,
    sitio: 'Freres',
    precio: 10000 + i,
    precioOrig: null,
    categoria: 'Remera',
    talles: [],
    cantidadUnidades: 1,
  }));
}

function harnessReducer(state, action) {
  if (action.type !== 'TOGGLE_FAVORITO') return state;
  const exists = state.favoritos.some(f => f.url === action.prod.url);
  return {
    ...state,
    favoritos: exists
      ? state.favoritos.filter(f => f.url !== action.prod.url)
      : [...state.favoritos, { url: action.prod.url }],
  };
}

function CatalogHarness({ prods }) {
  const [state, dispatch] = useReducer(harnessReducer, { favoritos: [] });
  const onOpenDetail      = useCallback(prod => dispatch({ type: 'OPEN_DETAIL', prod }), [dispatch]);
  const onToggleComparar  = useCallback(prod => dispatch({ type: 'TOGGLE_COMPARAR', prod }), [dispatch]);
  const onToggleFavorito  = useCallback(prod => dispatch({ type: 'TOGGLE_FAVORITO', prod }), [dispatch]);
  const onDeleteProducto  = useCallback(() => {}, []);
  return (
    <ProductGrid
      prods={prods}
      view="grid"
      meta={EMPTY_META}
      catStats={EMPTY_CAT_STATS}
      hasMore={false}
      total={prods.length}
      comparar={EMPTY_COMPARAR}
      favoritos={state.favoritos}
      onOpenDetail={onOpenDetail}
      onToggleComparar={onToggleComparar}
      onToggleFavorito={onToggleFavorito}
      onLoadMore={() => {}}
      onDeleteProducto={onDeleteProducto}
    />
  );
}

describe('ProductGrid — ProductCard memo containment', () => {
  let renderCounts;
  let originalType;

  beforeEach(() => {
    renderCounts = {};
    originalType = ProductCardMemo.type;
    ProductCardMemo.type = function CountedProductCard(props) {
      renderCounts[props.product.url] = (renderCounts[props.product.url] || 0) + 1;
      return originalType(props);
    };
  });

  afterEach(() => {
    ProductCardMemo.type = originalType;
  });

  it('re-renders only the card whose favorito changed, not the other N-1 cards', () => {
    const prods = buildProducts(5);
    const { container } = render(<CatalogHarness prods={prods} />);

    Object.values(renderCounts).forEach(count => expect(count).toBe(1));

    const target = prods[2];
    const cards = container.querySelectorAll('.card');
    fireEvent.click(cards[2].querySelector('.card-fav-btn'));

    expect(renderCounts[target.url]).toBe(2);
    prods
      .filter(p => p.url !== target.url)
      .forEach(p => expect(renderCounts[p.url]).toBe(1));
  });
});
