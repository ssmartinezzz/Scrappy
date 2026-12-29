import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { fetchHistorial, fetchRecomendacion } from '@/api';
import FavoritosPanel from '@/components/FavoritosPanel';

vi.mock('@/api', async original => ({ ...await original(), fetchHistorial: vi.fn(), fetchRecomendacion: vi.fn() }));

const outfit = (id, nombre = 'Outfit 1') => ({
  id, nombre, totalEstimado: 50000, createdAt: '2026-09-18T00:00:00Z',
  slots: [{ nombre: 'Remera negra', url: 'https://r', img: 'https://img/r.jpg', sitio: 'freres', precio: 25000 }],
});

const pc = (id, nombre = 'PC 1') => ({
  id, nombre, presupuesto: 0, conGpu: false, totalEstimado: 100000,
  createdAt: '2026-09-18T00:00:00Z',
  picks: [{ slot: 'mother', sitio: 'rockethard', nombre: 'B550M', precio: 100000, url: 'https://x', img: 'https://img/m.jpg' }],
});

const favorito = (url, nombre = 'Remera', extra = {}) => ({
  url, nombre, sitio: 'freres', precio: 25000, img: 'https://img/x.jpg', descontinuado: false, ...extra,
});

const GUARDADOS = { producto: ['favoritos', 'url'], outfit: ['savedOutfits', 'id'], pc: ['savedPcs', 'id'] };

function Pantalla({ favoritos = [], savedOutfits = [], savedPcs = [], ...props }) {
  const [listas, setListas] = useState({ favoritos, savedOutfits, savedPcs });
  const cambiar = (tipo, hacer) => setListas(previas => {
    const [coleccion, campo] = GUARDADOS[tipo];
    return { ...previas, [coleccion]: hacer(previas[coleccion], campo) };
  });
  return (
    <MemoryRouter>
      <FavoritosPanel {...listas} {...props}
        onSacar={e => cambiar(e.tipo, (lista, campo) => lista.filter(x => x[campo] !== e.id))}
        onDevolver={e => cambiar(e.tipo, lista => lista.toSpliced(e.indice, 0, e.item))} />
    </MemoryRouter>
  );
}

const pantalla = props => render(<Pantalla {...props} />);
const verLista = () => fireEvent.click(screen.getByLabelText('Vista lista'));
const lista = props => {
  const vista = pantalla(props);
  verLista();
  return vista;
};
const nombres = () => screen.getAllByRole('listitem').map(li => li.querySelector('.fav-abrir')?.textContent);
const tira = () => within(screen.getByRole('list', { name: 'Todos los guardados' })).getAllByRole('button').map(b => b.getAttribute('aria-label'));
const aviso = () => screen.queryByRole('region', { name: 'Aviso' });

beforeEach(() => {
  localStorage.clear();
  fetchHistorial.mockResolvedValue(null);
  fetchRecomendacion.mockResolvedValue(null);
});

describe('FavoritosPanel — slot de avisos', () => {
  it('muestra lo que le pasen, sin importar si hay favoritos', () => {
    pantalla({ avisos: <p>Preferencia de avisos</p> });

    expect(screen.getByText('Preferencia de avisos')).toBeInTheDocument();
  });
});

describe('FavoritosPanel — vacío', () => {
  it('ofrece los tres lugares donde se guarda algo y ningún control', () => {
    pantalla({});

    expect(screen.getByText('Sin favoritos')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Ir al catálogo' })).toHaveAttribute('href', '/catalogo');
    expect(screen.getByRole('link', { name: 'Armar un outfit' })).toHaveAttribute('href', '/outfits');
    expect(screen.getByRole('link', { name: 'Armar una PC' })).toHaveAttribute('href', '/pcs');
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  it('con outfits o PCs guardadas hay carrusel, aunque no haya un solo producto favorito', () => {
    pantalla({ savedOutfits: [outfit(1, 'Outfit A')], savedPcs: [pc(1, 'PC A')] });

    expect(screen.getByLabelText('Outfit A')).toBeInTheDocument();
    expect(screen.getByLabelText('PC A')).toBeInTheDocument();
  });
});

describe('FavoritosPanel — vista guardada', () => {
  it('recuerda la vista elegida', () => {
    const { unmount } = lista({ favoritos: [favorito('https://a')] });
    expect(localStorage.getItem('favoritos:viewMode')).toBe('list');
    unmount();

    pantalla({ favoritos: [favorito('https://a')] });

    expect(screen.getByLabelText('Vista lista')).toHaveAttribute('aria-pressed', 'true');
  });
});

describe('FavoritosPanel — carrusel', () => {
  const tres = () => [favorito('https://a', 'Remera A'), favorito('https://b', 'Remera B'), favorito('https://c', 'Remera C')];

  it('pone un slide por producto, por outfit y por PC', () => {
    pantalla({ favoritos: [favorito('https://a', 'Remera A')], savedOutfits: [outfit(1, 'Outfit A')], savedPcs: [pc(1, 'PC A')] });

    expect(tira()).toEqual(['Ir a Remera A', 'Ir a Outfit A', 'Ir a PC A']);
  });

  it('las flechas, el teclado y la tira cambian el centro; en los bordes no pasa nada', async () => {
    const user = userEvent.setup();
    pantalla({ favoritos: tres() });
    const centro = () => screen.getByRole('heading', { level: 2 }).textContent;

    await user.click(screen.getByLabelText('Anterior'));
    expect(centro()).toBe('Remera A');
    await user.click(screen.getByLabelText('Siguiente'));
    expect(centro()).toBe('Remera B');
    await user.keyboard('{ArrowRight}{ArrowRight}');
    expect(centro()).toBe('Remera C');
    await user.click(screen.getByLabelText('Ir a Remera A'));
    expect(centro()).toBe('Remera A');
  });

  it('deslizar cambia de producto; un gesto vertical no', () => {
    const { container } = pantalla({ favoritos: tres() });
    const escena = container.querySelector('.fav-escena');
    const gesto = (dx, dy) => {
      fireEvent.touchStart(escena, { touches: [{ clientX: 200, clientY: 200 }] });
      fireEvent.touchMove(escena, { touches: [{ clientX: 200 + dx, clientY: 200 + dy }] });
      fireEvent.touchEnd(escena, { touches: [] });
    };

    gesto(-20, 90);
    expect(screen.getByRole('heading', { level: 2 })).toHaveTextContent('Remera A');
    gesto(-90, 10);
    expect(screen.getByRole('heading', { level: 2 })).toHaveTextContent('Remera B');
  });

  it('tocar el centro o Ver detalle abre el producto', async () => {
    const user = userEvent.setup();
    const onOpenDetail = vi.fn();
    const [a, b] = tres();
    pantalla({ favoritos: [a, b], onOpenDetail });

    await user.click(screen.getByLabelText('Remera A'));
    await user.click(screen.getByRole('button', { name: 'Ver detalle' }));
    expect(onOpenDetail.mock.calls).toEqual([[a], [a]]);

    await user.click(screen.getByLabelText('Remera B'));
    expect(onOpenDetail).toHaveBeenCalledTimes(2);
  });

  it('una PC se abre como un outfit, y hay una sola colección abierta', async () => {
    const user = userEvent.setup();
    pantalla({ savedOutfits: [outfit(1, 'Outfit A')], savedPcs: [pc(1, 'PC A')] });

    const slideOutfit = screen.getByLabelText('Outfit A');
    expect(slideOutfit).toHaveAttribute('aria-expanded', 'false');
    await user.click(slideOutfit);
    expect(slideOutfit).toHaveAttribute('aria-expanded', 'true');

    const slidePc = screen.getByLabelText('PC A');
    await user.click(slidePc);
    await user.click(slidePc);

    expect(slidePc).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByRole('region', { name: /PC A/ })).toBeInTheDocument();
    expect(screen.getByText('B550M')).toBeInTheDocument();
    expect(screen.queryByRole('region', { name: /Outfit A/ })).not.toBeInTheDocument();
  });

  it('los slides sin stock van al final, conservando el orden relativo', () => {
    pantalla({ favoritos: [
      favorito('https://a', 'Agotado A', { stock: 'sin_stock' }),
      favorito('https://b', 'Disponible B'),
      favorito('https://c', 'Agotado C', { stock: 'sin_stock' }),
      favorito('https://d', 'Disponible D', { stock: 'en_stock' }),
    ] });

    expect(tira()).toEqual(['Ir a Disponible B', 'Ir a Disponible D', 'Ir a Agotado A', 'Ir a Agotado C']);
  });

  it('descontinuado y sin stock conviven, sin señal de compra', async () => {
    fetchRecomendacion.mockResolvedValue({ senal: 'comprar_ahora' });
    pantalla({ favoritos: [favorito('https://a', 'Ambos', { stock: 'sin_stock', descontinuado: true })] });

    expect(screen.getByText('Sin stock')).toBeInTheDocument();
    expect(screen.getByText('Descontinuado')).toBeInTheDocument();
    await waitFor(() => expect(fetchHistorial).toHaveBeenCalled());
    expect(fetchRecomendacion).not.toHaveBeenCalled();
  });

  it('pide señal e historial sólo del centro, y una vez por producto', async () => {
    const user = userEvent.setup();
    fetchHistorial.mockResolvedValue({ puntos: [{ precio: 30000 }, { precio: 25000 }] });
    fetchRecomendacion.mockResolvedValue({ senal: 'caro' });
    pantalla({ favoritos: tres() });

    expect(await screen.findByText('Caro')).toBeInTheDocument();
    expect(screen.getByRole('img', { name: 'Historial: de $30.000 a $25.000' })).toBeInTheDocument();
    expect(fetchHistorial.mock.calls).toEqual([['https://a']]);

    await user.click(screen.getByLabelText('Siguiente'));
    await user.click(screen.getByLabelText('Anterior'));
    expect(fetchHistorial.mock.calls).toEqual([['https://a'], ['https://b']]);
  });

  it('con un solo punto no hay línea, y sin datos no hay etiqueta', async () => {
    fetchHistorial.mockResolvedValue({ puntos: [{ precio: 30000 }] });
    fetchRecomendacion.mockResolvedValue({ senal: 'sin_datos' });
    const { container } = pantalla({ favoritos: [favorito('https://a')] });
    await act(async () => {});

    expect(screen.queryByRole('img')).not.toBeInTheDocument();
    expect(container.querySelector('.fav-pildora')).toBeNull();
  });
});

describe('FavoritosPanel — lista', () => {
  it('una fila por producto, outfit y PC, en sus tres grupos', () => {
    lista({ favoritos: [favorito('https://a', 'Remera A')], savedOutfits: [outfit(1, 'Outfit A'), outfit(2, 'Outfit B')], savedPcs: [pc(1, 'PC A')] });

    expect(nombres()).toEqual(['Remera A', 'Outfit A', 'Outfit B', 'PC A']);
    expect(screen.getAllByRole('heading', { level: 2 }).map(h => h.textContent)).toEqual(['Productos', 'Outfits', 'PCs']);
    expect(screen.getByText('Outfit, 1 prenda', { selector: '[data-clave="outfit:1"] *' })).toBeInTheDocument();
  });

  it('los filtros cuentan cada tipo y no ofrecen los que no hay', async () => {
    const user = userEvent.setup();
    lista({ favoritos: [favorito('https://a', 'Remera A')], savedOutfits: [outfit(1, 'Outfit A'), outfit(2, 'Outfit B')] });
    const filtros = within(screen.getByRole('group', { name: 'Filtrar' }));

    expect(filtros.getAllByRole('button').map(b => b.textContent)).toEqual(['Todos 3', 'Productos 1', 'Outfits 2']);
    await user.click(filtros.getByRole('button', { name: 'Outfits 2' }));
    expect(nombres()).toEqual(['Outfit A', 'Outfit B']);
  });

  it('ordena por precio', async () => {
    const user = userEvent.setup();
    lista({ favoritos: [favorito('https://a', 'Cara', { precio: 900 }), favorito('https://b', 'Barata', { precio: 100 })] });

    await user.selectOptions(screen.getByLabelText('Ordenar'), 'Menor precio');

    expect(nombres()).toEqual(['Barata', 'Cara']);
  });

  it('no pide señal ni historial de una fila que no se vio', async () => {
    const observados = [];
    vi.stubGlobal('IntersectionObserver', class {
      constructor(aviso) { this.aviso = aviso; }
      observe(nodo) { observados.push({ nodo, aviso: this.aviso }); }
      disconnect() {}
    });
    localStorage.setItem('favoritos:viewMode', 'list');
    pantalla({ favoritos: [favorito('https://a', 'Remera A'), favorito('https://b', 'Remera B')] });
    await act(async () => {});
    expect(fetchHistorial).not.toHaveBeenCalled();

    await act(async () => observados[1].aviso([{ isIntersecting: true }]));

    expect(fetchHistorial.mock.calls).toEqual([['https://b']]);
    expect(fetchRecomendacion.mock.calls).toEqual([['https://b']]);
    vi.unstubAllGlobals();
  });

  it.each([
    ['outfit', { savedOutfits: [outfit(7, 'Colección')] }, 'onRenameSavedOutfit'],
    ['PC', { savedPcs: [pc(7, 'Colección')] }, 'onRenameSavedPc'],
  ])('renombrar un %s: Enter guarda, Escape no', async (_tipo, props, callback) => {
    const user = userEvent.setup();
    const alRenombrar = vi.fn();
    lista({ ...props, [callback]: alRenombrar });

    await user.click(screen.getByRole('button', { name: 'Renombrar Colección' }));
    await user.keyboard('Otro{Escape}');
    expect(alRenombrar).not.toHaveBeenCalled();
    expect(screen.getByRole('button', { name: 'Renombrar Colección' })).toHaveFocus();

    await user.click(screen.getByRole('button', { name: 'Renombrar Colección' }));
    await user.keyboard('Nuevo nombre{Enter}');
    expect(alRenombrar).toHaveBeenCalledExactlyOnceWith(7, 'Nuevo nombre');
    expect(screen.queryByRole('textbox')).not.toBeInTheDocument();
  });
});

describe.each([['{Enter}'], [' ']])('FavoritosPanel — lista operable con teclado (tecla %j)', key => {
  it('abre el detalle de un favorito', async () => {
    const user = userEvent.setup();
    const onOpenDetail = vi.fn();
    const fav = favorito('https://a', 'Remera A');
    lista({ favoritos: [fav], onOpenDetail });

    screen.getByRole('button', { name: 'Remera A' }).focus();
    await user.keyboard(key);

    expect(onOpenDetail).toHaveBeenCalledWith(fav);
  });

  it('expande un outfit guardado', async () => {
    const user = userEvent.setup();
    lista({ savedOutfits: [outfit(1, 'Outfit A')] });
    const nombre = screen.getByRole('button', { name: 'Outfit A' });

    nombre.focus();
    await user.keyboard(key);

    expect(nombre).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByRole('button', { name: 'Ocultar' })).toBeInTheDocument();
  });
});

describe('FavoritosPanel — quitar y deshacer', () => {
  beforeEach(() => { vi.useFakeTimers(); });
  afterEach(() => { vi.useRealTimers(); });

  const quitar = nombre => fireEvent.click(screen.getByRole('button', { name: `Quitar ${nombre}` }));
  const pasar = ms => act(() => vi.advanceTimersByTimeAsync(ms));
  const dos = () => [favorito('https://a', 'Remera A'), favorito('https://b', 'Remera B')];

  it('la fila sale, el foco pasa a la siguiente y el borrado espera 6 segundos', async () => {
    const onDeleteFavorito = vi.fn().mockResolvedValue(true);
    const onOpenDetail = vi.fn();
    lista({ favoritos: dos(), onDeleteFavorito, onOpenDetail });

    quitar('Remera A');
    expect(nombres()).toEqual(['Remera B']);
    expect(aviso()).toHaveTextContent('QuitadoRemera ADeshacer');
    expect(screen.getByRole('status')).toHaveTextContent('Quitado: Remera A');
    expect(screen.getByRole('button', { name: 'Remera B' })).toHaveFocus();

    await pasar(5900);
    expect(onDeleteFavorito).not.toHaveBeenCalled();
    await pasar(200);
    expect(onDeleteFavorito).toHaveBeenCalledExactlyOnceWith('https://a', {});
    expect(aviso()).not.toBeInTheDocument();
    expect(onOpenDetail).not.toHaveBeenCalled();
  });

  it.each([
    ['el botón', () => fireEvent.click(screen.getByRole('button', { name: 'Deshacer' }))],
    ['Ctrl+Z', () => fireEvent.keyDown(document.body, { key: 'z', ctrlKey: true })],
  ])('%s devuelve la fila a su lugar, con el foco, y no borra nada', async (_como, deshacer) => {
    const onDeleteFavorito = vi.fn();
    lista({ favoritos: dos(), onDeleteFavorito });
    quitar('Remera A');

    deshacer();
    await pasar(7000);

    expect(nombres()).toEqual(['Remera A', 'Remera B']);
    expect(screen.getByRole('button', { name: 'Remera A' })).toHaveFocus();
    expect(onDeleteFavorito).not.toHaveBeenCalled();
    expect(aviso()).not.toBeInTheDocument();
  });

  it('Ctrl+Z dentro de un campo de texto es del campo', () => {
    lista({ favoritos: dos(), savedOutfits: [outfit(1, 'Outfit A')] });
    quitar('Remera A');
    fireEvent.click(screen.getByRole('button', { name: 'Renombrar Outfit A' }));

    fireEvent.keyDown(screen.getByRole('textbox'), { key: 'z', ctrlKey: true });

    expect(aviso()).toBeInTheDocument();
  });

  it('varios seguidos comparten un aviso que vuelve a contar', async () => {
    const onDeleteFavorito = vi.fn().mockResolvedValue(true);
    const onDeleteSavedOutfit = vi.fn().mockResolvedValue(true);
    const onDeleteSavedPc = vi.fn().mockResolvedValue(true);
    lista({ favoritos: dos(), savedOutfits: [outfit(7, 'Outfit A')], savedPcs: [pc(9, 'PC A')], onDeleteFavorito, onDeleteSavedOutfit, onDeleteSavedPc });

    quitar('Remera A');
    await pasar(4000);
    quitar('Outfit A');
    quitar('PC A');
    expect(aviso()).toHaveTextContent('3 quitados');

    await pasar(4000);
    expect(onDeleteFavorito).not.toHaveBeenCalled();
    await pasar(2100);
    expect(onDeleteFavorito).toHaveBeenCalledWith('https://a', {});
    expect(onDeleteSavedOutfit).toHaveBeenCalledWith(7, {});
    expect(onDeleteSavedPc).toHaveBeenCalledWith(9, {});
  });

  it('la cuenta se pausa con el foco en el aviso y sigue desde donde estaba', async () => {
    const onDeleteFavorito = vi.fn().mockResolvedValue(true);
    lista({ favoritos: dos(), onDeleteFavorito });
    quitar('Remera A');
    await pasar(4000);

    act(() => screen.getByRole('button', { name: 'Deshacer' }).focus());
    await pasar(20000);
    expect(onDeleteFavorito).not.toHaveBeenCalled();

    act(() => screen.getByRole('button', { name: 'Deshacer' }).blur());
    await pasar(1900);
    expect(onDeleteFavorito).not.toHaveBeenCalled();
    await pasar(200);
    expect(onDeleteFavorito).toHaveBeenCalledOnce();
  });

  it('si el servidor falla la fila vuelve, el error queda y Reintentar borra', async () => {
    const onDeleteFavorito = vi.fn().mockResolvedValueOnce(false).mockResolvedValue(true);
    lista({ favoritos: dos(), onDeleteFavorito });
    quitar('Remera A');
    await pasar(6100);

    expect(nombres()).toEqual(['Remera A', 'Remera B']);
    expect(aviso()).toHaveTextContent('No se pudo quitar');
    await pasar(60000);
    expect(aviso()).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }));
    await pasar(500);
    expect(nombres()).toEqual(['Remera B']);
    expect(onDeleteFavorito).toHaveBeenCalledTimes(2);
    expect(aviso()).not.toBeInTheDocument();
  });

  it('el error se cierra a mano y la fila queda', async () => {
    lista({ favoritos: dos(), onDeleteFavorito: vi.fn().mockResolvedValue(false) });
    quitar('Remera A');
    await pasar(6100);

    fireEvent.click(screen.getByRole('button', { name: 'Cerrar aviso' }));

    expect(aviso()).not.toBeInTheDocument();
    expect(nombres()).toEqual(['Remera A', 'Remera B']);
  });

  it('salir de la página borra lo pendiente', () => {
    const onDeleteFavorito = vi.fn().mockResolvedValue(true);
    const { unmount } = lista({ favoritos: dos(), onDeleteFavorito });
    quitar('Remera A');

    unmount();

    expect(onDeleteFavorito).toHaveBeenCalledExactlyOnceWith('https://a', { keepalive: true });
  });

  it('en el carrusel entra el siguiente, y deshacer vuelve a centrar el quitado', () => {
    pantalla({ favoritos: dos() });
    quitar('Remera A');
    expect(screen.getByRole('heading', { level: 2 })).toHaveTextContent('Remera B');

    fireEvent.click(screen.getByRole('button', { name: 'Deshacer' }));

    expect(screen.getByRole('heading', { level: 2 })).toHaveTextContent('Remera A');
    expect(screen.getByLabelText('Remera A')).toHaveFocus();
  });

  it('quitar el último deja el vacío con el aviso, y deshacer lo trae de vuelta', () => {
    lista({ favoritos: [favorito('https://a', 'Remera A')] });
    quitar('Remera A');
    expect(screen.getByText('Sin favoritos')).toBeInTheDocument();
    expect(screen.getByRole('heading', { level: 1 })).toHaveFocus();

    fireEvent.click(screen.getByRole('button', { name: 'Deshacer' }));

    expect(nombres()).toEqual(['Remera A']);
  });

  it('en el celular, deslizar más del 40% quita y menos vuelve', () => {
    vi.stubGlobal('matchMedia', () => ({ matches: false, addEventListener() {}, removeEventListener() {} }));
    vi.spyOn(HTMLElement.prototype, 'offsetWidth', 'get').mockReturnValue(390);
    lista({ favoritos: dos() });
    const deslizar = dx => {
      const fila = screen.getAllByRole('listitem')[0];
      fireEvent.touchStart(fila, { touches: [{ clientX: 300, clientY: 100 }] });
      fireEvent.touchMove(fila, { touches: [{ clientX: 300 + dx, clientY: 104 }] });
      fireEvent.touchEnd(fila, { touches: [] });
    };

    deslizar(-120);
    deslizar(200);
    expect(nombres()).toEqual(['Remera A', 'Remera B']);
    deslizar(-160);
    expect(nombres()).toEqual(['Remera B']);
    vi.unstubAllGlobals();
  });
});
