import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi, beforeEach } from 'vitest';

import DetailPanel from '@/components/DetailPanel';
import { fetchHistorial, fetchProductoDetalle } from '@/api';

function renderPanel(product, catStats) {
  return render(
    <MemoryRouter>
      <DetailPanel product={product} catStats={catStats} onClose={vi.fn()} />
    </MemoryRouter>
  );
}

vi.mock('@/api', async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, fetchHistorial: vi.fn(), fetchProductoDetalle: vi.fn(() => Promise.resolve(null)) };
});

describe('DetailPanel — catStats se busca por categoria canónica, no por normCat', () => {
  beforeEach(() => {
    fetchHistorial.mockResolvedValue(null);
  });

  it('el box plot de distribución aparece cuando catStats está keyeado con la categoria tal cual llega del backend', () => {
    const product = {
      url: 'https://tienda.test/p/1',
      nombre: 'Remera Oversize',
      sitio: 'Freres',
      precio: 20000,
      categoria: 'Remera',
      talles: [],
      cantidadUnidades: 1,
    };
    const catStats = { Remera: { q1: 10000, median: 20000, q3: 30000, mean: 21000, mode: 19000, cv: 15, fence_low: 0, fence_high: 50000 } };

    renderPanel(product, catStats);

    expect(screen.getByText('Distribución en Remera')).toBeInTheDocument();
  });

  it('NO aparece el box plot cuando catStats no tiene la categoria (sin datos, no crashea)', () => {
    const product = {
      url: 'https://tienda.test/p/2',
      nombre: 'Zapatilla Running',
      sitio: 'Freres',
      precio: 20000,
      categoria: 'Zapatilla Running',
      talles: [],
      cantidadUnidades: 1,
    };

    renderPanel(product, {});

    expect(screen.queryByText(/^Distribución en/)).not.toBeInTheDocument();
  });
});

describe('DetailPanel — link a la vista de historial', () => {
  const base = {
    url: 'https://tienda.test/p/1',
    nombre: 'Remera Oversize',
    sitio: 'Freres',
    precio: 20000,
    categoria: 'Remera',
    talles: [],
    cantidadUnidades: 1,
  };

  beforeEach(() => {
    fetchHistorial.mockResolvedValue(null);
  });

  it('linkea a /historial con el handle corto, no con la url', () => {
    renderPanel({ ...base, key: 'a1b2c3d4e5f60718', url: 'https://site.com/a b?x=1&y=2' }, {});

    const link = screen.getByRole('link', { name: /Ver historial completo/ });
    expect(link).toHaveAttribute('href', '/historial/a1b2c3d4e5f60718');
    expect(link.getAttribute('href')).not.toContain('site.com');
  });

  it('sin handle no ofrece el link', () => {
    renderPanel({ ...base, key: undefined }, {});

    expect(screen.queryByRole('link', { name: /Ver historial completo/ })).not.toBeInTheDocument();
  });
});

describe('DetailPanel — sparkline del historial', () => {
  const product = {
    url: 'https://tienda.test/p/9', nombre: 'Buzo', sitio: 'Freres',
    precio: 30000, categoria: 'Buzo', talles: [], cantidadUnidades: 1,
  };

  it('un precio que nunca cambió igual dibuja la línea', async () => {
    fetchHistorial.mockResolvedValue({ puntos: [{ fecha: '2026-05-20', precio: 30000 }] });

    const { container } = renderPanel(product, {});

    await waitFor(() => expect(container.querySelector('.recharts-area-curve')).toBeInTheDocument());
    expect(screen.queryByText('Sin historial aún')).not.toBeInTheDocument();
  });

  it('sin registros sigue diciendo que no hay historial', async () => {
    fetchHistorial.mockResolvedValue(null);

    renderPanel(product, {});

    expect(await screen.findByText('Sin historial aún')).toBeInTheDocument();
  });
});

describe('DetailPanel — badge de stock (mismo componente que la card)', () => {
  beforeEach(() => {
    fetchHistorial.mockResolvedValue(null);
  });

  const base = { url: 'https://tienda.test/p/1', nombre: 'SSD 1TB', sitio: 'Tienda', precio: 100000, categoria: 'SSD' };

  it('sin_stock muestra "Sin stock · visto el 3/11"', () => {
    renderPanel({ ...base, stock: 'sin_stock', vistoEnStockAt: '2026-11-03T15:00:00Z' }, {});

    expect(screen.getByText('Sin stock · visto el 3/11')).toBeInTheDocument();
  });

  it('en_stock no muestra badge', () => {
    renderPanel({ ...base, stock: 'en_stock' }, {});

    expect(screen.queryByText(/Sin stock/)).not.toBeInTheDocument();
  });
});

describe('DetailPanel — promos y medios de pago', () => {
  beforeEach(() => {
    fetchHistorial.mockResolvedValue(null);
    fetchProductoDetalle.mockReset();
  });

  const base = { url: 'https://tienda.test/p/1', key: 'abcd1234abcd1234', nombre: 'SSD 1TB', sitio: 'Tienda',
    precio: 100000, categoria: 'SSD', ml: {} };
  const promo = { sitio: 'Tienda', medio: { nombre: 'Transferencia', tipo: 'medio' }, red: null,
    tipo: 'descuento', cuotas: null, pct: 15, alcance: 'sitio', vigenciaDesde: null, vigenciaHasta: null,
    textoFuente: 't', vistoAt: '2026-11-10T10:00:00Z' };

  it('trae las promos del detalle aunque la fila ya traiga ml, y pinta la sección', async () => {
    fetchProductoDetalle.mockResolvedValue({ producto: { nombre: 'otro' }, promos: [promo] });

    renderPanel(base, {});

    expect(await screen.findByText('Promos y medios de pago')).toBeInTheDocument();
    expect(screen.getByText('15% de descuento')).toBeInTheDocument();
    expect(screen.getByText('SSD 1TB')).toBeInTheDocument();
  });

  it('sin promos no hay sección', async () => {
    fetchProductoDetalle.mockResolvedValue({ producto: {}, promos: [] });

    renderPanel(base, {});

    await waitFor(() => expect(fetchProductoDetalle).toHaveBeenCalled());
    expect(screen.queryByText('Promos y medios de pago')).not.toBeInTheDocument();
  });

  it('si el detalle falla, el panel sigue sin sección y sin romper', async () => {
    fetchProductoDetalle.mockRejectedValue(new Error('boom'));

    renderPanel(base, {});

    await waitFor(() => expect(fetchProductoDetalle).toHaveBeenCalled());
    expect(screen.queryByText('Promos y medios de pago')).not.toBeInTheDocument();
    expect(screen.getByText('SSD 1TB')).toBeInTheDocument();
  });
});

describe('DetailPanel — acciones de favorito y comparador', () => {
  beforeEach(() => {
    fetchHistorial.mockResolvedValue(null);
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new Error('sin red'));
  });

  afterEach(async () => {
    await act(async () => { await new Promise(r => setTimeout(r, 0)); });
    vi.restoreAllMocks();
  });

  const product = { url: 'https://tienda.test/p/1', nombre: 'SSD 1TB', sitio: 'Tienda', precio: 100000, categoria: 'SSD' };

  function renderActions(extra = {}) {
    const props = { onToggleFavorito: vi.fn(), onToggleComparar: vi.fn(), ...extra };
    render(
      <MemoryRouter>
        <DetailPanel product={product} catStats={{}} onClose={vi.fn()} {...props} />
      </MemoryRouter>
    );
    return props;
  }

  it('Agregar a favoritos llama al toggle con el producto original', async () => {
    const props = renderActions();

    await userEvent.click(screen.getByRole('button', { name: 'Agregar a favoritos' }));

    expect(props.onToggleFavorito).toHaveBeenCalledWith(product);
  });

  it('con isFavorito el botón dice Quitar de favoritos y está presionado', () => {
    renderActions({ isFavorito: true });

    expect(screen.getByRole('button', { name: 'Quitar de favoritos' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('Comparar llama al toggle con el producto original', async () => {
    const props = renderActions();

    await userEvent.click(screen.getByRole('button', { name: 'Comparar' }));

    expect(props.onToggleComparar).toHaveBeenCalledWith(product);
  });

  it('con el comparador lleno y el producto afuera, Comparar está deshabilitado', async () => {
    const props = renderActions({ compararLleno: true });
    const boton = screen.getByRole('button', { name: 'Comparar' });

    expect(boton).toBeDisabled();
    await userEvent.click(boton);
    expect(props.onToggleComparar).not.toHaveBeenCalled();
  });

  it('con el comparador lleno pero el producto adentro, se puede quitar', async () => {
    const props = renderActions({ compararLleno: true, isInComparar: true });
    const boton = screen.getByRole('button', { name: 'Quitar del comparador' });

    expect(boton).toBeEnabled();
    await userEvent.click(boton);
    expect(props.onToggleComparar).toHaveBeenCalledWith(product);
  });

  it('sin handlers no hay botones de acción', () => {
    renderPanel(product, {});

    expect(screen.queryByRole('button', { name: /favoritos/ })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Comparar' })).not.toBeInTheDocument();
  });
});

describe('DetailPanel — compara contra el segmento con el que se puntuó', () => {
  const producto = {
    key: 'abc1234567890def',
    url: 'https://tienda.test/p/compresion',
    nombre: 'Remera Compresion',
    sitio: 'Gymrat',
    precio: 60000,
    categoria: 'Remera',
    talles: [],
    cantidadUnidades: 1,
    ml: { pctil: 70, zScore: 0.4, badges: [] },
  };
  const catStats = { Remera: { q1: 8000, median: 10000, q3: 12000, mean: 10500, mode: 9000, cv: 25, fence_low: 0, fence_high: 20000 } };
  const segmentoStats = {
    etiqueta: 'Remera · Compresión',
    q1: 45000, median: 50000, q3: 58000, mean: 52000, mode: 50000, cv: 17.3, fence_low: 25500, fence_high: 77500,
  };

  beforeEach(() => {
    fetchHistorial.mockResolvedValue(null);
  });

  it('usa segmentoStats del detalle: título, mediana y textos nombran el segmento, no la categoría', async () => {
    fetchProductoDetalle.mockResolvedValue({ producto: {}, promos: [], segmentoStats });

    renderPanel(producto, catStats);

    expect(await screen.findByText('Distribución en Remera · Compresión')).toBeInTheDocument();
    expect(screen.queryByText('Distribución en Remera')).not.toBeInTheDocument();
    expect(document.body.textContent).toContain('de la mediana ($50.000) de Remera · Compresión');
    expect(screen.getByText('Percentil segmento')).toBeInTheDocument();
  });

  it('antes de que llegue el detalle, y si el detalle no trae segmento, usa la categoría', async () => {
    fetchProductoDetalle.mockResolvedValue({ producto: {}, promos: [] });

    renderPanel(producto, catStats);

    expect(screen.getByText('Distribución en Remera')).toBeInTheDocument();
    await waitFor(() => expect(fetchProductoDetalle).toHaveBeenCalled());
    expect(screen.getByText('Distribución en Remera')).toBeInTheDocument();
    expect(screen.getByText('Percentil cat.')).toBeInTheDocument();
  });

  it('muestra la etiqueta del segmento del producto con su ruta de raíz a hoja', async () => {
    fetchProductoDetalle.mockResolvedValue({ producto: {}, promos: [] });
    const segmento = {
      slug: 'remera/compresion',
      etiqueta: 'Remera · Compresión',
      ruta: [{ slug: 'remera', etiqueta: 'Remera' }, { slug: 'remera/compresion', etiqueta: 'Remera · Compresión' }],
    };

    renderPanel({ ...producto, segmento }, catStats);

    const linea = screen.getByText('Remera · Compresión', { selector: 'div[title]' });
    expect(linea).toHaveAttribute('title', 'Remera › Remera · Compresión');
    await waitFor(() => expect(fetchProductoDetalle).toHaveBeenCalled());
  });

  it('sin segmento no dibuja la línea del segmento', async () => {
    fetchProductoDetalle.mockResolvedValue({ producto: {}, promos: [] });

    renderPanel(producto, catStats);

    expect(document.querySelector('div[title*="›"]')).toBeNull();
    await waitFor(() => expect(fetchProductoDetalle).toHaveBeenCalled());
  });

  it('sin catStats pero con segmentoStats igual dibuja la distribución del segmento', async () => {
    fetchProductoDetalle.mockResolvedValue({ producto: {}, promos: [], segmentoStats });

    renderPanel(producto, {});

    expect(await screen.findByText('Distribución en Remera · Compresión')).toBeInTheDocument();
  });
});
