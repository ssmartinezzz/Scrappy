import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi, beforeEach } from 'vitest';

import DetailPanel from '@/components/DetailPanel';
import { fetchHistorial, fetchIndices, fetchProductoDetalle, fetchRecomendacion } from '@/api';

function renderPanel(product, catStats) {
  return render(
    <MemoryRouter>
      <DetailPanel product={product} catStats={catStats} onClose={vi.fn()} />
    </MemoryRouter>
  );
}

vi.mock('@/api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    fetchHistorial: vi.fn(),
    fetchProductoDetalle: vi.fn(() => Promise.resolve(null)),
    fetchRecomendacion: vi.fn(() => Promise.resolve(null)),
    fetchIndices: vi.fn(() => Promise.resolve(null)),
  };
});

describe('DetailPanel — catStats se busca por categoria canónica, no por normCat', () => {
  beforeEach(() => {
    fetchHistorial.mockResolvedValue(null);
  });

  it('la regla de precio aparece cuando catStats está keyeado con la categoria tal cual llega del backend', () => {
    const product = {
      url: 'https://tienda.test/p/1',
      nombre: 'Remera Oversize',
      sitio: 'Freres',
      precio: 20000,
      categoria: 'Remera',
      talles: [],
      cantidadUnidades: 1,
    };
    const catStats = { Remera: { n: 120, q1: 10000, median: 20000, q3: 30000, mean: 21000, mode: 19000, cv: 15, fence_low: 0, fence_high: 50000 } };

    renderPanel(product, catStats);

    expect(screen.getByRole('img', { name: 'Dentro de lo habitual' })).toBeInTheDocument();
    expect(screen.getByText('Lo habitual entre 120 productos de Remera')).toBeInTheDocument();
  });

  it('NO aparece la regla cuando catStats no tiene la categoria (sin datos, no crashea)', () => {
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

    expect(screen.queryByRole('img', { name: /habitual/ })).not.toBeInTheDocument();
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

    expect(await screen.findByText('Cómo pagar')).toBeInTheDocument();
    expect(screen.getByText('De descuento con Transferencia')).toBeInTheDocument();
    expect(screen.getByText('SSD 1TB')).toBeInTheDocument();
  });

  it('sin promos no hay sección', async () => {
    fetchProductoDetalle.mockResolvedValue({ producto: {}, promos: [] });

    renderPanel(base, {});

    await waitFor(() => expect(fetchProductoDetalle).toHaveBeenCalled());
    expect(screen.queryByText('Cómo pagar')).not.toBeInTheDocument();
  });

  it('si el detalle falla, el panel sigue sin sección y sin romper', async () => {
    fetchProductoDetalle.mockRejectedValue(new Error('boom'));

    renderPanel(base, {});

    await waitFor(() => expect(fetchProductoDetalle).toHaveBeenCalled());
    expect(screen.queryByText('Cómo pagar')).not.toBeInTheDocument();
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
  const catStats = { Remera: { n: 900, q1: 8000, median: 10000, q3: 12000, mean: 10500, mode: 9000, cv: 25, fence_low: 0, fence_high: 20000 } };
  const segmentoStats = {
    etiqueta: 'Remera · Compresión', n: 42,
    q1: 45000, median: 50000, q3: 58000, mean: 52000, mode: 50000, cv: 17.3, fence_low: 25500, fence_high: 77500,
  };

  beforeEach(() => {
    fetchHistorial.mockResolvedValue(null);
  });

  it('usa segmentoStats del detalle: la regla, su leyenda y la mediana nombran el segmento, no la categoría', async () => {
    fetchProductoDetalle.mockResolvedValue({ producto: {}, promos: [], segmentoStats });

    renderPanel(producto, catStats);

    expect(await screen.findByText('Lo habitual entre 42 productos de Remera · Compresión')).toBeInTheDocument();
    expect(screen.queryByText(/de Remera$/)).not.toBeInTheDocument();
    expect(screen.getByRole('img', { name: 'Arriba de lo habitual' })).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: /Cómo evaluamos este precio/ }));
    expect(screen.getByText('Mediana').nextSibling).toHaveTextContent('$50.000');
    expect(screen.getByText('Productos comparados').nextSibling).toHaveTextContent('42');
  });

  it('antes de que llegue el detalle, y si el detalle no trae segmento, usa la categoría', async () => {
    fetchProductoDetalle.mockResolvedValue({ producto: {}, promos: [] });

    renderPanel(producto, catStats);

    expect(screen.getByText('Lo habitual entre 900 productos de Remera')).toBeInTheDocument();
    await waitFor(() => expect(fetchProductoDetalle).toHaveBeenCalled());
    expect(screen.getByText('Lo habitual entre 900 productos de Remera')).toBeInTheDocument();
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

  it('sin catStats pero con segmentoStats igual dibuja la regla del segmento', async () => {
    fetchProductoDetalle.mockResolvedValue({ producto: {}, promos: [], segmentoStats });

    renderPanel(producto, {});

    expect(await screen.findByText('Lo habitual entre 42 productos de Remera · Compresión')).toBeInTheDocument();
  });
});

describe('DetailPanel — estructura y pie fijo', () => {
  beforeEach(() => {
    fetchHistorial.mockResolvedValue(null);
    fetchProductoDetalle.mockResolvedValue(null);
  });

  const product = {
    url: 'https://tienda.test/p/1', key: 'abcd1234abcd1234', nombre: 'SSD 1TB', sitio: 'Tienda',
    precio: 100000, precioOrig: 200000, categoria: 'SSD', img: 'https://tienda.test/a.jpg',
    talles: ['S', 'M'], ml: { ofertaReal: true },
  };

  it('el pie con "Ver en {sitio}" está fuera del contenedor que scrollea', () => {
    renderPanel(product, {});

    const enlace = screen.getByRole('link', { name: /Ver en Tienda/ });
    expect(enlace).toHaveAttribute('href', product.url);
    expect(enlace.closest('.detail-footer')).not.toBeNull();
    expect(enlace.closest('.detail-scroll')).toBeNull();
  });

  it('el enlace del pie avisa con onVer y sin onVer no rompe', async () => {
    const onVer = vi.fn();
    render(
      <MemoryRouter>
        <DetailPanel product={product} catStats={{}} onClose={vi.fn()} onVer={onVer} />
      </MemoryRouter>
    );

    await userEvent.click(screen.getByRole('link', { name: /Ver en Tienda/ }));

    expect(onVer).toHaveBeenCalledTimes(1);
  });

  it('la foto lleva data-detalle-foto, el título es el nombre completo y el precio sin ARS', () => {
    renderPanel(product, {});

    expect(document.querySelector('img[data-detalle-foto]')).toHaveAttribute('src', product.img);
    expect(screen.getByRole('heading', { name: 'SSD 1TB', level: 2 })).toBeInTheDocument();
    expect(screen.getByText('$100.000')).toBeInTheDocument();
    expect(screen.getByText('$200.000')).toBeInTheDocument();
    expect(screen.getByText('-50%')).toBeInTheDocument();
    expect(document.body.textContent).not.toContain('ARS');
  });

  it('lista los talles como chips', () => {
    renderPanel(product, {});

    const talles = screen.getByRole('heading', { name: 'Talles' }).parentElement;
    expect(within(talles).getAllByRole('listitem').map(li => li.textContent)).toEqual(['S', 'M']);
  });

  it('Escape cierra y el botón Cerrar también', async () => {
    const onClose = vi.fn();
    render(
      <MemoryRouter>
        <DetailPanel product={product} catStats={{}} onClose={onClose} />
      </MemoryRouter>
    );

    await userEvent.click(screen.getByRole('button', { name: 'Cerrar' }));
    expect(onClose).toHaveBeenCalledTimes(1);
    await userEvent.keyboard('{Escape}');
    expect(onClose.mock.calls.length).toBeGreaterThanOrEqual(2);
  });

  it('sin onDelete no hay botón de eliminar; con onDelete confirma antes de borrar', async () => {
    const { unmount } = render(
      <MemoryRouter><DetailPanel product={product} catStats={{}} onClose={vi.fn()} /></MemoryRouter>
    );
    expect(screen.queryByRole('button', { name: /Eliminar del catálogo/ })).not.toBeInTheDocument();
    unmount();

    const onDelete = vi.fn();
    const confirm = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true);
    render(
      <MemoryRouter><DetailPanel product={product} catStats={{}} onClose={vi.fn()} onDelete={onDelete} /></MemoryRouter>
    );
    const boton = screen.getByRole('button', { name: /Eliminar del catálogo/ });

    await userEvent.click(boton);
    expect(onDelete).not.toHaveBeenCalled();
    await userEvent.click(boton);
    expect(confirm).toHaveBeenCalledTimes(2);
    expect(onDelete).toHaveBeenCalledWith(expect.objectContaining({ url: product.url }));
  });
});

describe('DetailPanel — veredicto', () => {
  beforeEach(() => {
    fetchHistorial.mockResolvedValue(null);
    fetchProductoDetalle.mockResolvedValue(null);
    fetchIndices.mockResolvedValue({ ipc: { variacionMensual: 2.4, variacionInteranual: 40 } });
  });

  const product = {
    url: 'https://tienda.test/p/1', nombre: 'SSD 1TB', sitio: 'Tienda', precio: 100000, categoria: 'SSD',
    ml: { badges: ['trending'] },
  };
  const senal = {
    senal: 'buen_momento', scoreCompra: 82, mensaje: 'Está por debajo de su precio habitual de los últimos meses',
    puntosHistorial: 6, cambioReal: -12, precioMin: 90000, precioMax: 130000, indice: 'IPC', confianza: 'observado',
  };

  it('con señal: título sin emoji y frase de la recomendación, números dentro del desplegable', async () => {
    fetchRecomendacion.mockResolvedValue(senal);

    renderPanel(product, {});

    expect(await screen.findByRole('heading', { name: 'Buen momento' })).toBeInTheDocument();
    expect(screen.getByText(senal.mensaje)).toBeInTheDocument();
    expect(screen.queryByText('Cambio real')).not.toBeInTheDocument();
    const boton = screen.getByRole('button', { name: /Cómo evaluamos este precio/ });
    expect(boton).toHaveAttribute('aria-expanded', 'false');

    await userEvent.click(boton);

    expect(boton).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByText('Cambio real').nextSibling).toHaveTextContent('-12% (ajustado por inflación)');
    expect(screen.getByText('IPC').nextSibling).toHaveTextContent('2.4% por mes, 40% anual');
    expect(screen.getByText('Confianza').nextSibling).toHaveTextContent('observada');
    expect(screen.getByText('Rango histórico').nextSibling).toHaveTextContent('$90.000 a $130.000');
  });

  it('sin datos de señal: frase neutral y, como respaldo, el veredicto de la card como título', async () => {
    fetchRecomendacion.mockResolvedValue({ senal: 'sin_datos' });

    renderPanel(product, {});

    expect(await screen.findByText('Todavía no hay historial suficiente para recomendar')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'En demanda' })).toBeInTheDocument();
  });

  it('si la recomendación falla no se rompe y muestra la frase neutral', async () => {
    fetchRecomendacion.mockRejectedValue(new Error('boom'));

    renderPanel(product, {});

    expect(await screen.findByText('Todavía no hay historial suficiente para recomendar')).toBeInTheDocument();
  });
});

function toque(y) {
  const punto = { clientX: 0, clientY: y };
  return { touches: [punto], changedTouches: [punto] };
}

describe('DetailPanel — arrastre hacia abajo para cerrar', () => {
  beforeEach(() => {
    fetchHistorial.mockResolvedValue(null);
    fetchProductoDetalle.mockResolvedValue(null);
    fetchRecomendacion.mockResolvedValue(null);
  });

  afterEach(() => {
    delete window.matchMedia;
  });

  const product = { url: 'https://tienda.test/p/1', nombre: 'SSD 1TB', sitio: 'Tienda', precio: 100000, categoria: 'SSD' };

  function arrastrar({ dy, ms, scrollTop = 0 }) {
    const onClose = vi.fn();
    render(<MemoryRouter><DetailPanel product={product} catStats={{}} onClose={onClose} /></MemoryRouter>);
    const zona = document.querySelector('.detail-foto-zona');
    Object.defineProperty(document.querySelector('.detail-scroll'), 'scrollTop', { value: scrollTop, configurable: true });
    const ahora = vi.spyOn(performance, 'now');
    ahora.mockReturnValue(0);
    fireEvent.touchStart(zona, toque(100));
    fireEvent.touchMove(zona, toque(100 + dy));
    ahora.mockReturnValue(ms);
    fireEvent.touchEnd(zona, toque(100 + dy));
    return { onClose, panel: document.querySelector('.detail-panel') };
  }

  it('sigue el dedo con translateY', () => {
    const onClose = vi.fn();
    render(<MemoryRouter><DetailPanel product={product} catStats={{}} onClose={onClose} /></MemoryRouter>);
    const zona = document.querySelector('.detail-foto-zona');

    fireEvent.touchStart(zona, toque(100));
    fireEvent.touchMove(zona, toque(140));

    expect(document.querySelector('.detail-panel').style.transform).toBe('translateY(40px)');
  });

  it('cierra al pasar el 25% de la altura del panel', () => {
    const { onClose } = arrastrar({ dy: 100, ms: 2000 });

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('cierra con un envión rápido aunque sea corto', () => {
    const { onClose } = arrastrar({ dy: 30, ms: 20 });

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('un arrastre corto y lento vuelve a su lugar', () => {
    const { onClose, panel } = arrastrar({ dy: 30, ms: 3000 });

    expect(onClose).not.toHaveBeenCalled();
    expect(panel.style.transform).toBe('translateY(0)');
  });

  it('con el contenido scrolleado no arrastra', () => {
    const { onClose, panel } = arrastrar({ dy: 200, ms: 20, scrollTop: 50 });

    expect(onClose).not.toHaveBeenCalled();
    expect(panel.style.transform).toBe('');
  });

  it('en escritorio no hay arrastre', () => {
    window.matchMedia = vi.fn(() => ({ matches: true }));

    const { onClose } = arrastrar({ dy: 200, ms: 20 });

    expect(onClose).not.toHaveBeenCalled();
  });
});
