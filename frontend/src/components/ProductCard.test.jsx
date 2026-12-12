import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';

import ProductCard from '@/components/ProductCard';

const baseProduct = {
  url: 'https://tienda.test/p/1',
  nombre: 'Remera Oversize',
  sitio: 'Freres',
  precio: 30000,
  precioOrig: null,
  categoria: 'Remera',
  talles: [],
  cantidadUnidades: 1,
};

function renderCard(overrides = {}) {
  return render(
    <ProductCard
      product={{ ...baseProduct, ...overrides }}
      catStats={{}}
      isInComparar={false}
      isFavorito={false}
      onOpenDetail={vi.fn()}
      onToggleComparar={vi.fn()}
      onToggleFavorito={vi.fn()}
    />
  );
}

describe('ProductCard — precioOrig numérico', () => {
  it('renderiza el precio original a partir de un NÚMERO, sin parsearlo como string', () => {
    renderCard({ precioOrig: 1234.567 });

    expect(screen.getByText('ARS $1.235')).toBeInTheDocument();
    expect(screen.queryByText(/1\.234\.567/)).not.toBeInTheDocument();
  });

  it('no renderiza precio original cuando precioOrig es null', () => {
    renderCard({ precioOrig: null });

    expect(screen.getByText(/^ARS \$/)).toBeInTheDocument();
    const origEl = document.querySelector('.card-price-orig');
    expect(origEl).toBeNull();
  });

  it('renderiza un precio original entero limpio', () => {
    renderCard({ precioOrig: 45000 });

    const origEl = document.querySelector('.card-price-orig');
    expect(origEl).not.toBeNull();
    expect(origEl.textContent).toBe('ARS $45.000');
  });
});

describe('ProductCard — catStats se busca por categoria canónica, no por normCat', () => {
  it('la barra de precio aparece cuando catStats está keyeado con la categoria tal cual llega del backend (V16/DD6)', () => {
    render(
      <ProductCard
        product={{ ...baseProduct, categoria: 'Remera' }}
        catStats={{ Remera: { median: 20000, fence_high: 50000 } }}
        isInComparar={false}
        isFavorito={false}
        onOpenDetail={vi.fn()}
        onToggleComparar={vi.fn()}
        onToggleFavorito={vi.fn()}
      />
    );

    expect(document.querySelector('.card-price-bar')).not.toBeNull();
  });
});

describe('ProductCard — thumbnail del tamaño de la card', () => {
  const SHOPIFY = 'https://cdn.shopify.com/s/files/1/a.jpg?v=1';

  it('pide al CDN una miniatura y deja elegir el ancho al browser', () => {
    renderCard({ img: SHOPIFY });

    const img = screen.getByAltText('Remera Oversize');
    expect(img.getAttribute('src')).toBe(`${SHOPIFY}&width=480`);
    expect(img.getAttribute('srcset')).toContain(`${SHOPIFY}&width=240 240w`);
    expect(img.getAttribute('srcset')).toContain(`${SHOPIFY}&width=720 720w`);
    expect(img.getAttribute('sizes')).toBeTruthy();
    expect(img.getAttribute('decoding')).toBe('async');
  });

  it('usa la imagen original cuando el host no sabe redimensionar', () => {
    renderCard({ img: 'https://fullh4rd.com.ar/img/a.jpg' });

    const img = screen.getByAltText('Remera Oversize');
    expect(img.getAttribute('src')).toBe('https://fullh4rd.com.ar/img/a.jpg');
    expect(img.hasAttribute('srcset')).toBe(false);
  });

  it('si la miniatura falla, vuelve a la original antes de mostrar el placeholder', () => {
    renderCard({ img: SHOPIFY });

    const img = screen.getByAltText('Remera Oversize');
    fireEvent.error(img);
    expect(img.getAttribute('src')).toBe(SHOPIFY);
    expect(img.hasAttribute('srcset')).toBe(false);
    expect(img.style.display).not.toBe('none');

    fireEvent.error(img);
    expect(img.style.display).toBe('none');
    expect(document.querySelector('.card-img-placeholder').style.display).toBe('');
  });
});

describe('ProductCard — badge de stock (stock-por-tienda)', () => {
  it('sin_stock con fecha: "Sin stock · visto el 3/11"', () => {
    renderCard({ stock: 'sin_stock', vistoEnStockAt: '2026-11-03T15:00:00Z' });

    expect(screen.getByText('Sin stock · visto el 3/11')).toBeInTheDocument();
    expect(document.querySelector('.card')).toHaveClass('card-sin-stock');
  });

  it('sin_stock sin fecha: sólo "Sin stock"', () => {
    renderCard({ stock: 'sin_stock', vistoEnStockAt: null });

    expect(screen.getByText('Sin stock')).toBeInTheDocument();
    expect(screen.queryByText(/visto el/)).not.toBeInTheDocument();
  });

  it.each(['en_stock', 'desconocido', undefined])('%s no muestra badge ni apaga la card', (stock) => {
    renderCard({ stock, vistoEnStockAt: '2026-11-03T15:00:00Z' });

    expect(screen.queryByText(/Sin stock/)).not.toBeInTheDocument();
    expect(document.querySelector('.card')).not.toHaveClass('card-sin-stock');
  });
});

describe('ProductCard — badge de stock como overlay', () => {
  it('el badge sin stock vive sobre la imagen, no en el footer de badges', () => {
    renderCard({ stock: 'sin_stock', vistoEnStockAt: null });

    const badge = screen.getByText('Sin stock');
    expect(badge).toHaveClass('badge-sin-stock');
    expect(badge.closest('.card-img-wrap')).not.toBeNull();
    expect(badge.closest('.card-stock-overlay')).not.toBeNull();
    expect(document.querySelector('.card-badges-footer .badge-sin-stock')).toBeNull();
  });

  it('en stock no renderiza overlay', () => {
    renderCard({ stock: 'en_stock' });

    expect(document.querySelector('.card-stock-overlay')).toBeNull();
  });
});

describe('ProductCard — teclado', () => {
  function renderWith(onOpenDetail) {
    return render(
      <ProductCard
        product={baseProduct}
        catStats={{}}
        isInComparar={false}
        isFavorito={false}
        onOpenDetail={onOpenDetail}
        onToggleComparar={vi.fn()}
        onToggleFavorito={vi.fn()}
      />
    );
  }

  it('Enter y Espacio sobre la tarjeta abren el detalle, como el click', () => {
    const onOpenDetail = vi.fn();
    renderWith(onOpenDetail);
    const card = screen.getByRole('button', { name: /Remera Oversize/ });

    fireEvent.keyDown(card, { key: 'Enter' });
    fireEvent.keyDown(card, { key: ' ' });

    expect(onOpenDetail).toHaveBeenCalledTimes(2);
    expect(card).toHaveAttribute('tabindex', '0');
  });

  it('una tecla sobre un botón interno no abre el detalle', () => {
    const onOpenDetail = vi.fn();
    renderWith(onOpenDetail);
    const card = screen.getByRole('button', { name: /Remera Oversize/ });

    fireEvent.keyDown(card.querySelector('.card-fav-btn'), { key: 'Enter' });

    expect(onOpenDetail).not.toHaveBeenCalled();
  });
});

describe('ProductCard — la barra y el pack comparan contra el segmento del producto', () => {
  const segmento = { etiqueta: 'Remera · Compresión', median: 100000, fence_high: 120000 };
  const categoria = { Remera: { median: 20000, fence_high: 50000 } };

  function renderCon(props, producto = {}) {
    return render(
      <ProductCard
        product={{ ...baseProduct, precio: 60000, ...producto }}
        isInComparar={false}
        isFavorito={false}
        onOpenDetail={vi.fn()}
        onToggleComparar={vi.fn()}
        onToggleFavorito={vi.fn()}
        {...props}
      />
    );
  }

  it('la barra se llena contra el fence del segmento, no el de la categoría', () => {
    renderCon({ catStats: categoria, segmentoStats: segmento });

    expect(document.querySelector('.card-price-bar-fill').style.width).toBe('50%');
  });

  it('sin segmentoStats la barra cae al fence de la categoría', () => {
    renderCon({ catStats: categoria });

    expect(document.querySelector('.card-price-bar-fill').style.width).toBe('100%');
  });

  it('el ahorro del pack se mide contra la mediana del segmento y lo nombra', () => {
    renderCon({ catStats: categoria, segmentoStats: segmento },
      { esPack: true, cantidadUnidades: 3, precioUnitario: 50000 });

    expect(screen.getByTitle(/50% más barato que la mediana de Remera · Compresión/)).toBeInTheDocument();
  });
});
