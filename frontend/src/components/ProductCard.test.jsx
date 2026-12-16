import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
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

    expect(screen.getByText('$1.235')).toBeInTheDocument();
    expect(screen.queryByText(/1\.234\.567/)).not.toBeInTheDocument();
  });

  it('no renderiza precio original cuando precioOrig es null', () => {
    renderCard({ precioOrig: null });

    expect(screen.getByText('$30.000')).toBeInTheDocument();
    const origEl = document.querySelector('.card-price-orig');
    expect(origEl).toBeNull();
  });

  it('renderiza un precio original entero limpio', () => {
    renderCard({ precioOrig: 45000 });

    const origEl = document.querySelector('.card-price-orig');
    expect(origEl).not.toBeNull();
    expect(origEl.textContent).toBe('$45.000');
  });
});

describe('ProductCard — catStats se busca por categoria canónica, no por normCat', () => {
  it('la regla de precio aparece cuando catStats está keyeado con la categoria tal cual llega del backend (V16/DD6)', () => {
    render(
      <ProductCard
        product={{ ...baseProduct, categoria: 'Remera' }}
        catStats={{ Remera: { q1: 20000, median: 30000, q3: 40000, fence_low: 5000, fence_high: 70000 } }}
        isInComparar={false}
        isFavorito={false}
        onOpenDetail={vi.fn()}
        onToggleComparar={vi.fn()}
        onToggleFavorito={vi.fn()}
      />
    );

    expect(screen.getByRole('img', { name: 'Dentro de lo habitual' })).toBeInTheDocument();
  });

  it('sin q1 y q3 no hay regla: abstención, nunca "caro"', () => {
    renderCard();

    expect(screen.queryByRole('img', { name: /habitual/ })).not.toBeInTheDocument();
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

describe('ProductCard — sin stock', () => {
  it('sin_stock con fecha: etiqueta "Sin stock" sobre la foto y veredicto "Visto con stock el 3/11"', () => {
    renderCard({ stock: 'sin_stock', vistoEnStockAt: '2026-11-03T15:00:00Z' });

    expect(screen.getByText('Sin stock')).toHaveClass('card-etiqueta');
    expect(screen.getByText('Visto con stock el 3/11')).toBeInTheDocument();
    expect(document.querySelector('.card')).toHaveClass('card-sin-stock');
  });

  it('sin_stock sin fecha: sólo la etiqueta, sin veredicto', () => {
    renderCard({ stock: 'sin_stock', vistoEnStockAt: null });

    expect(screen.getByText('Sin stock')).toBeInTheDocument();
    expect(screen.queryByText(/Visto con stock/)).not.toBeInTheDocument();
  });

  it('sin stock la etiqueta reemplaza al descuento', () => {
    renderCard({ stock: 'sin_stock', precio: 10000, precioOrig: 40000, ml: { ofertaReal: true } });

    expect(screen.getByText('Sin stock')).toBeInTheDocument();
    expect(screen.queryByText('-75%')).not.toBeInTheDocument();
  });

  it.each(['en_stock', 'desconocido', undefined])('%s no muestra etiqueta ni apaga la card', (stock) => {
    renderCard({ stock, vistoEnStockAt: '2026-11-03T15:00:00Z' });

    expect(screen.queryByText(/Sin stock/)).not.toBeInTheDocument();
    expect(screen.queryByText(/Visto con stock/)).not.toBeInTheDocument();
    expect(document.querySelector('.card')).not.toHaveClass('card-sin-stock');
  });
});

describe('ProductCard — descuento sobre la foto', () => {
  it('con ofertaReal y precio original mayor muestra -69%', () => {
    renderCard({ precio: 31000, precioOrig: 100000, ml: { ofertaReal: true } });

    expect(screen.getByText('-69%')).toBeInTheDocument();
  });

  it('un descuento dudoso (sin ofertaReal) sólo muestra el precio tachado', () => {
    renderCard({ precio: 31000, precioOrig: 100000, ml: { ofertaReal: false } });

    expect(screen.queryByText(/^-\d+%$/)).not.toBeInTheDocument();
    expect(screen.getByText('$100.000')).toHaveClass('card-price-orig');
  });

  it('un precio original menor que el actual no inventa descuento', () => {
    renderCard({ precio: 31000, precioOrig: 20000, ml: { ofertaReal: true } });

    expect(screen.queryByText(/^-\d+%$/)).not.toBeInTheDocument();
  });
});

describe('ProductCard — qué ya no está', () => {
  it('no hay "Ver producto", borrar, ni sugerencia de detalle', () => {
    renderCard({ url: 'https://tienda.test/p/1', ml: { badges: ['trending'] } });

    expect(screen.queryByText(/Ver producto/)).not.toBeInTheDocument();
    expect(screen.queryByRole('link')).not.toBeInTheDocument();
    expect(screen.queryByTitle(/Eliminar/)).not.toBeInTheDocument();
    expect(screen.queryByText(/Ver detalle/)).not.toBeInTheDocument();
  });
});

describe('ProductCard — veredicto único', () => {
  it('muestra un solo veredicto sin emoji, con la prioridad de lib/veredicto', () => {
    renderCard({ ml: { badges: ['trending', 'below_market', 'above_market'] } });

    expect(screen.getByText('Caro vs. mercado')).toBeInTheDocument();
    expect(screen.queryByText(/Por debajo del mercado/)).not.toBeInTheDocument();
  });

  it('sin señal confiable ni badge no hay veredicto: abstención', () => {
    renderCard({ ml: {}, senal: { senal: 'sin_datos' } });

    expect(document.querySelector('.card-veredicto')).toBeNull();
  });
});

describe('ProductCard — favorito y comparar', () => {
  it('el favorito expone su estado y llama a onToggleFavorito', () => {
    const onToggleFavorito = vi.fn();
    render(
      <ProductCard product={baseProduct} catStats={{}} isInComparar={false} isFavorito
        onOpenDetail={vi.fn()} onToggleComparar={vi.fn()} onToggleFavorito={onToggleFavorito} />
    );

    const boton = screen.getByRole('button', { name: 'Quitar de favoritos' });
    expect(boton).toHaveAttribute('aria-pressed', 'true');
    fireEvent.click(boton);
    expect(onToggleFavorito).toHaveBeenCalledWith(baseProduct);
  });

  it('comparar no abre el detalle', () => {
    const onOpenDetail = vi.fn();
    const onToggleComparar = vi.fn();
    render(
      <ProductCard product={baseProduct} catStats={{}} isInComparar={false} isFavorito={false}
        onOpenDetail={onOpenDetail} onToggleComparar={onToggleComparar} onToggleFavorito={vi.fn()} />
    );

    fireEvent.click(screen.getByRole('button', { name: 'Comparar' }));

    expect(onToggleComparar).toHaveBeenCalledWith(baseProduct);
    expect(onOpenDetail).not.toHaveBeenCalled();
  });
});

describe('ProductCard — pack', () => {
  it('muestra la línea "$X c/u, xN"', () => {
    renderCard({ esPack: true, cantidadUnidades: 3, precio: 90000, precioUnitario: 30000 });

    expect(screen.getByText('$30.000 c/u, x3')).toBeInTheDocument();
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

  it('Enter y Espacio sobre la tarjeta abren el detalle, como el click', async () => {
    const onOpenDetail = vi.fn();
    renderWith(onOpenDetail);
    const card = screen.getByRole('button', { name: /Remera Oversize/ });

    const user = userEvent.setup();
    await user.tab();
    expect(card).toHaveFocus();
    await user.keyboard('{Enter}');
    await user.keyboard(' ');

    expect(onOpenDetail).toHaveBeenCalledTimes(2);
  });

  it('favorito y comparar son hermanos del botón de la tarjeta y no abren el detalle', async () => {
    const onOpenDetail = vi.fn();
    renderWith(onOpenDetail);
    const card = screen.getByRole('button', { name: /Remera Oversize/ });
    expect(card.querySelector('button')).toBeNull();

    const user = userEvent.setup();
    screen.getByRole('button', { name: 'Agregar a favoritos' }).focus();
    await user.keyboard('{Enter}');
    await user.click(screen.getByRole('button', { name: 'Comparar' }));

    expect(onOpenDetail).not.toHaveBeenCalled();
  });
});

describe('ProductCard — la regla compara contra el segmento del producto', () => {
  const segmento = { etiqueta: 'Remera · Compresión', q1: 70000, median: 85000, q3: 100000, fence_low: 40000, fence_high: 130000 };
  const categoria = { Remera: { q1: 10000, median: 20000, q3: 30000, fence_low: 0, fence_high: 50000 } };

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

  it('usa las stats del segmento, no las de la categoría', () => {
    renderCon({ catStats: categoria, segmentoStats: segmento });

    expect(screen.getByRole('img', { name: 'Debajo de lo habitual' })).toBeInTheDocument();
  });

  it('sin segmentoStats cae a la categoría', () => {
    renderCon({ catStats: categoria });

    expect(screen.getByRole('img', { name: 'Arriba de lo habitual' })).toBeInTheDocument();
  });

  it('un pack se mide por su precio unitario', () => {
    renderCon({ catStats: categoria, segmentoStats: segmento },
      { esPack: true, cantidadUnidades: 3, precio: 180000, precioUnitario: 85000 });

    expect(screen.getByRole('img', { name: 'Dentro de lo habitual' })).toBeInTheDocument();
  });
});

describe('ProductCard — señal de la sección', () => {
  const rebajado = {
    precio: 19900, precioOrig: 66900, ml: { ofertaReal: true, badges: ['all_time_low', 'below_market'] },
  };

  it('cierra con el ahorro cuando la oferta es real', () => {
    render(
      <ProductCard product={{ ...baseProduct, ...rebajado }} catStats={{}} onOpenDetail={vi.fn()} onToggleComparar={vi.fn()} senal="all_time_low" />
    );

    expect(screen.getByText('Ahorrás $47.000')).toBeInTheDocument();
  });

  it('sin ahorro nombra la otra señal, nunca la de la sección', () => {
    const product = { ...baseProduct, ml: { ofertaReal: false, badges: ['all_time_low', 'below_market'] } };
    render(<ProductCard product={product} catStats={{}} onOpenDetail={vi.fn()} onToggleComparar={vi.fn()} senal="all_time_low" />);

    expect(screen.getByText('Debajo del mercado')).toBeInTheDocument();
    expect(screen.queryByText('Mínimo histórico')).toBeNull();
  });

  it('sin la prop conserva el veredicto de siempre', () => {
    render(
      <ProductCard product={{ ...baseProduct, ...rebajado }} catStats={{}} onOpenDetail={vi.fn()} onToggleComparar={vi.fn()} />
    );

    expect(screen.queryByText(/Ahorrás/)).toBeNull();
    expect(screen.getByText('Mínimo histórico')).toBeInTheDocument();
  });
});
