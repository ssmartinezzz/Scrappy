import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import SuplementosPanel from '@/components/SuplementosPanel';
import { fetchSuplementosBuilder, fetchSuplementosTipos } from '@/api';

vi.mock('@/api', async importOriginal => ({
  ...(await importOriginal()),
  fetchSuplementosTipos: vi.fn(),
  fetchSuplementosBuilder: vi.fn(),
}));

const TIPOS = [
  { tipo: 'Proteína en Polvo', grupo: 'Proteína' },
  { tipo: 'Creatina', grupo: null },
];

const pick = (tipo, nombre) => ({
  tipo, nombre, sitio: 'entreno', precio: 50000,
  url: `https://test/${nombre}`, img: '', marca: 'ENA',
});

function excluirDeLaLlamada(n) {
  return fetchSuplementosBuilder.mock.calls[n][0].excluir ?? [];
}

beforeEach(() => {
  vi.resetAllMocks();
  fetchSuplementosTipos.mockResolvedValue(TIPOS);
  fetchSuplementosBuilder.mockResolvedValue({
    picks: [pick('Proteína en Polvo', 'Whey A')],
    sinStock: [],
  });
});

describe('SuplementosPanel — Cambiar todo', () => {
  async function armar(user) {
    await user.click(await screen.findByRole('button', { name: /^Armar stack con/ }));
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(1));
  }

  it('el primer armado no excluye nada', async () => {
    const user = userEvent.setup();
    render(<SuplementosPanel />);
    await armar(user);

    expect(excluirDeLaLlamada(0)).toEqual([]);
  });

  it('Cambiar todo manda lo ya mostrado, para que el servidor ofrezca otro', async () => {
    const user = userEvent.setup();
    render(<SuplementosPanel />);
    await armar(user);

    fetchSuplementosBuilder.mockResolvedValue({
      picks: [pick('Proteína en Polvo', 'Whey B')],
      sinStock: [],
    });
    await user.click(screen.getByRole('button', { name: 'Cambiar todo el stack' }));
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(2));

    expect(excluirDeLaLlamada(1)).toEqual(['https://test/Whey A']);
  });

  it('Cambiar todo acumula a lo largo de varios clicks', async () => {
    const user = userEvent.setup();
    render(<SuplementosPanel />);
    await armar(user);

    for (const nombre of ['Whey B', 'Whey C']) {
      fetchSuplementosBuilder.mockResolvedValue({
        picks: [pick('Proteína en Polvo', nombre)], sinStock: [],
      });
      await user.click(screen.getByRole('button', { name: 'Cambiar todo el stack' }));
    }
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(3));

    expect(excluirDeLaLlamada(2))
      .toEqual(['https://test/Whey A', 'https://test/Whey B']);
  });

  it('Armar arranca de cero aunque ya se haya cambiado todo', async () => {
    const user = userEvent.setup();
    render(<SuplementosPanel />);
    await armar(user);
    await user.click(screen.getByRole('button', { name: 'Cambiar todo el stack' }));
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(2));

    await user.click(screen.getByRole('button', { name: 'Editar la lista' }));
    await user.click(screen.getByRole('button', { name: /^Armar stack con/ }));
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(3));

    expect(excluirDeLaLlamada(2)).toEqual([]);
  });

  it('cuando el servidor recicla el pool, la lista de vistos se reinicia', async () => {
    const user = userEvent.setup();
    render(<SuplementosPanel />);
    await armar(user);

    await user.click(screen.getByRole('button', { name: 'Cambiar todo el stack' }));
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(2));

    await user.click(screen.getByRole('button', { name: 'Cambiar todo el stack' }));
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(3));

    expect(excluirDeLaLlamada(2)).toEqual(['https://test/Whey A']);
  });

  it('un subtipo con un solo candidato no borra el historial de los demás', async () => {
    const user = userEvent.setup();
    render(<SuplementosPanel />);

    fetchSuplementosBuilder.mockResolvedValue({
      picks: [pick('Proteína en Polvo', 'Whey A'), pick('Creatina', 'Crea Única')],
      sinStock: [],
    });
    await armar(user);

    fetchSuplementosBuilder.mockResolvedValue({
      picks: [pick('Proteína en Polvo', 'Whey B'), pick('Creatina', 'Crea Única')],
      sinStock: [],
    });
    await user.click(screen.getByRole('button', { name: 'Cambiar todo el stack' }));
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(2));

    await user.click(screen.getByRole('button', { name: 'Cambiar todo el stack' }));
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(3));

    expect(excluirDeLaLlamada(2)).toEqual(expect.arrayContaining([
      'https://test/Whey A', 'https://test/Whey B',
    ]));
  });
});

const CATALOGO = [
  { tipo: 'Proteína en Polvo', grupo: 'Proteína', cantidad: 201 },
  { tipo: 'Proteína Vegana', grupo: 'Proteína', cantidad: 0 },
  { tipo: 'Creatina', grupo: 'Fuerza', cantidad: null },
  { tipo: 'Magnesio', grupo: 'Recuperación', cantidad: 43 },
  { tipo: 'Hongos', grupo: null, cantidad: 2 },
];

const boton = nombre => screen.getByRole('button', { name: nombre });
const estante = () => within(screen.getByRole('list', { name: 'Elegidos' }));

async function abrir() {
  fetchSuplementosTipos.mockResolvedValue(CATALOGO);
  const user = userEvent.setup();
  const vista = render(<SuplementosPanel />);
  await screen.findByRole('button', { name: 'Armar stack con 3' });
  return { user, ...vista };
}

function mobile() {
  vi.stubGlobal('matchMedia', consulta => ({
    matches: false, media: consulta, addEventListener() {}, removeEventListener() {},
  }));
}

afterEach(() => vi.unstubAllGlobals());

describe('SuplementosPanel — elegir', () => {
  it('tocar una etiqueta la suma al estante y Quitar la desmarca', async () => {
    const { user } = await abrir();

    await user.click(boton('Hongos, 2'));
    expect(boton('Hongos, 2')).toHaveAttribute('aria-pressed', 'true');
    expect(estante().getByText('Hongos')).toBeInTheDocument();
    expect(boton('Armar stack con 4')).toBeEnabled();

    await user.click(boton('Quitar Hongos'));
    expect(boton('Hongos, 2')).toHaveAttribute('aria-pressed', 'false');
    expect(estante().queryByText('Hongos')).not.toBeInTheDocument();
  });

  it('el estante sigue el orden en que se tocó', async () => {
    const { user } = await abrir();

    await user.click(boton('Proteína en polvo, 201'));
    await user.click(boton('Proteína en polvo, 201'));

    expect(estante().getAllByRole('button').map(b => b.getAttribute('aria-label')))
      .toEqual(['Quitar Creatina', 'Quitar Magnesio', 'Quitar Proteína en polvo']);
  });

  it('Quitar pasa el foco al vecino y, sin elegidos, al estante', async () => {
    const { user } = await abrir();

    await user.click(boton('Quitar Creatina'));
    expect(boton('Quitar Magnesio')).toHaveFocus();
    await user.click(boton('Quitar Magnesio'));
    expect(boton('Quitar Proteína en polvo')).toHaveFocus();
    await user.click(boton('Quitar Proteína en polvo'));

    expect(screen.getByTestId('estante')).toHaveFocus();
    expect(boton('Armar stack')).toBeDisabled();
  });

  it('no ofrece los tipos sin productos y no inventa la cantidad desconocida', async () => {
    await abrir();

    expect(screen.queryByRole('button', { name: /Proteína vegana/ })).not.toBeInTheDocument();
    expect(boton('Creatina')).toHaveTextContent(/^✓Creatina$/);
    expect(screen.getAllByRole('group').map(g => g.querySelector('p').textContent))
      .toEqual(['Proteína', 'Fuerza', 'Recuperación', 'Otros']);
  });

  it('un tipo elegido por defecto sin productos queda fuera del armado', async () => {
    fetchSuplementosTipos.mockResolvedValue([
      { tipo: 'Creatina', grupo: 'Fuerza', cantidad: 0 },
      { tipo: 'Magnesio', grupo: 'Recuperación', cantidad: 4 },
    ]);
    const user = userEvent.setup();
    render(<SuplementosPanel />);

    await user.click(await screen.findByRole('button', { name: 'Armar stack con 1' }));

    expect(fetchSuplementosBuilder.mock.calls[0][0].tipos).toEqual(['Magnesio']);
  });

  it('Enter en el presupuesto arma con los tipos y el monto', async () => {
    const { user } = await abrir();

    await user.type(screen.getByLabelText(/Presupuesto total/), '400000{Enter}');

    expect(fetchSuplementosBuilder.mock.calls[0][0]).toMatchObject({
      tipos: ['Proteína en Polvo', 'Creatina', 'Magnesio'], presupuesto: 400000,
    });
  });

  it('Editar la lista vuelve con lo elegido y el presupuesto, con foco en el título', async () => {
    const { user } = await abrir();
    await user.click(boton('Hongos, 2'));
    await user.type(screen.getByLabelText(/Presupuesto total/), '90000');
    await user.click(boton('Armar stack con 4'));
    await user.click(await screen.findByRole('button', { name: 'Editar la lista' }));

    expect(screen.getByLabelText(/Presupuesto total/)).toHaveValue('90.000');
    expect(boton('Hongos, 2')).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByRole('heading', { name: 'Stack de suplementos' })).toHaveFocus();
  });

  it('una respuesta nula deja la lista y avisa', async () => {
    const { user } = await abrir();
    fetchSuplementosBuilder.mockResolvedValue(null);

    await user.click(boton('Armar stack con 3'));

    expect(await screen.findByRole('status')).toHaveTextContent('No se encontraron suplementos.');
    expect(boton('Armar stack con 3')).toBeEnabled();
  });

  it('un armado nuevo aborta el anterior', async () => {
    const { user } = await abrir();
    await user.click(boton('Armar stack con 3'));
    fetchSuplementosBuilder.mockReturnValue(new Promise(() => {}));
    await user.click(await screen.findByRole('button', { name: 'Cambiar todo el stack' }));
    await user.click(boton('Editar la lista'));
    await user.click(boton('Armar stack con 3'));

    expect(fetchSuplementosBuilder.mock.calls[1][1].signal.aborted).toBe(true);
    expect(fetchSuplementosBuilder.mock.calls[2][1].signal.aborted).toBe(false);
    expect(boton('Armando...')).toBeDisabled();
  });

  it('desmontar aborta el pedido en curso', async () => {
    const { user, unmount } = await abrir();
    fetchSuplementosBuilder.mockReturnValue(new Promise(() => {}));
    await user.click(boton('Armar stack con 3'));

    unmount();

    expect(fetchSuplementosBuilder.mock.calls[0][1].signal.aborted).toBe(true);
  });

  it.each([
    ['rechaza', () => Promise.reject(new Error('red'))],
    ['llega vacío', () => Promise.resolve([])],
  ])('si el pedido de tipos %s, avisa y Reintentar lo vuelve a pedir', async (_caso, falla) => {
    fetchSuplementosTipos.mockImplementationOnce(falla).mockResolvedValue(CATALOGO);
    const user = userEvent.setup();
    render(<SuplementosPanel />);

    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudieron cargar los suplementos.');
    expect(boton('Armar stack')).toBeDisabled();

    await user.click(boton('Reintentar'));

    expect(await screen.findByRole('button', { name: 'Armar stack con 3' })).toBeEnabled();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(fetchSuplementosTipos).toHaveBeenCalledTimes(2);
  });
});

describe('SuplementosPanel — mobile', () => {
  it('lista por grupo, sin Quitar, y la lista sincroniza el estante', async () => {
    mobile();
    const { user } = await abrir();

    expect(screen.queryByRole('button', { name: /^Quitar/ })).not.toBeInTheDocument();
    expect(estante().getByText('Proteína')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Otros' })).toBeInTheDocument();

    await user.click(boton('Creatina'));

    expect(boton('Creatina')).toHaveAttribute('aria-pressed', 'false');
    expect(estante().queryByText('Creatina')).not.toBeInTheDocument();
    expect(boton('Armar stack con 2')).toBeEnabled();
  });

  it('tocar una pestaña desplaza el panel debajo de la cabecera y la marca', async () => {
    mobile();
    const { user } = await abrir();
    const panel = screen.getByRole('heading', { name: 'Stack de suplementos' }).parentElement;
    const seccion = screen.getByRole('region', { name: 'Recuperación' });
    vi.spyOn(seccion, 'getBoundingClientRect').mockReturnValue({ top: 900, height: 100 });
    vi.spyOn(screen.getByTestId('cabecera'), 'getBoundingClientRect').mockReturnValue({ top: 0, height: 200 });
    vi.spyOn(panel, 'getBoundingClientRect').mockReturnValue({ top: 0, height: 600 });
    const grupos = within(screen.getByRole('navigation', { name: 'Grupos' }));
    expect(grupos.getByRole('button', { name: 'Proteína' })).toHaveAttribute('aria-current', 'true');

    await user.click(grupos.getByRole('button', { name: 'Recuperación' }));

    expect(panel.scrollTop).toBe(700);
    expect(grupos.getByRole('button', { name: 'Recuperación' })).toHaveAttribute('aria-current', 'true');
  });

  it('al desplazar a mano marca el grupo que está a la vista', async () => {
    mobile();
    await abrir();
    const panel = screen.getByRole('heading', { name: 'Stack de suplementos' }).parentElement;
    const tops = { 'Proteína': -300, 'Fuerza': 10, 'Recuperación': 400, 'Otros': 700 };
    for (const [nombre, top] of Object.entries(tops)) {
      vi.spyOn(screen.getByRole('region', { name: nombre }), 'getBoundingClientRect').mockReturnValue({ top });
    }
    vi.spyOn(screen.getByTestId('cabecera'), 'getBoundingClientRect').mockReturnValue({ height: 200 });
    vi.spyOn(panel, 'getBoundingClientRect').mockReturnValue({ top: 0 });

    Object.defineProperty(panel, 'scrollHeight', { value: 2000 });
    panel.scrollTop = 500;
    fireEvent.scroll(panel);

    const grupos = within(screen.getByRole('navigation', { name: 'Grupos' }));
    expect(grupos.getByRole('button', { name: 'Fuerza' })).toHaveAttribute('aria-current', 'true');

    panel.scrollTop = 2000;
    fireEvent.scroll(panel);

    expect(grupos.getByRole('button', { name: 'Otros' })).toHaveAttribute('aria-current', 'true');
  });
});

const producto = (tipo, nombre, precio, extra = {}) => ({ ...pick(tipo, nombre), precio, ...extra });
const PROTE = producto('Proteína en Polvo', 'Whey A', 200000);
const CREA = producto('Creatina', 'Crea A', 70000);
const MAGNE = producto('Magnesio', 'Magnesio A', 10000);
const stack = (picks = [PROTE, CREA, MAGNE], sinStock = []) => ({ picks, sinStock });
const pedido = n => fetchSuplementosBuilder.mock.calls[n][0];
const items = () => within(screen.getByRole('list', { name: 'Stack' })).getAllByRole('listitem');

async function armado({ presupuesto = '', respuesta = stack(), catalogo = CATALOGO } = {}) {
  fetchSuplementosTipos.mockResolvedValue(catalogo);
  fetchSuplementosBuilder.mockResolvedValue(respuesta);
  const user = userEvent.setup();
  const vista = render(<SuplementosPanel />);
  const armar = await screen.findByRole('button', { name: /^Armar stack con/ });
  if (presupuesto) await user.type(screen.getByLabelText(/Presupuesto/), presupuesto);
  await user.click(armar);
  await screen.findByRole('button', { name: /^Editar/ });
  return { user, ...vista };
}

const responder = (...picks) => fetchSuplementosBuilder.mockResolvedValueOnce(stack(picks));

describe('SuplementosPanel — cambiar uno', () => {
  it.each([
    ['sin presupuesto', '', 0],
    ['con saldo', '400000', 190000],
    ['ya pasado', '1000', 1],
  ])('%s pide sólo ese tipo con lo que queda', async (_caso, presupuesto, esperado) => {
    const { user } = await armado({ presupuesto, respuesta: stack([PROTE, CREA, MAGNE]) });
    responder(producto('Creatina', 'Crea B', 20000));

    await user.click(boton('Cambiar Creatina'));

    expect(pedido(1)).toMatchObject({
      tipos: ['Creatina'], presupuesto: esperado, excluir: [CREA.url],
    });
  });

  it('reemplaza en el mismo lugar y muestra la diferencia', async () => {
    const { user } = await armado();
    responder(producto('Creatina', 'Crea B', 20000));

    await user.click(boton('Cambiar Creatina'));

    expect(items().map(li => li.textContent)).toEqual([
      expect.stringContaining('Whey A'), expect.stringContaining('Crea B'), expect.stringContaining('Magnesio A'),
    ]);
    expect(screen.getByText('Pagás $50.000 menos')).toBeInTheDocument();
    expect(screen.getByText('$230.000')).toBeInTheDocument();
  });

  it('si el servidor recicla y repite, reintenta excluyendo sólo el actual', async () => {
    const { user } = await armado();
    responder(producto('Creatina', 'Crea B', 70000));
    await user.click(boton('Cambiar Creatina'));
    expect(screen.getByText('Mismo precio')).toBeInTheDocument();
    responder(producto('Creatina', 'Crea B', 70000));
    responder(CREA);

    await user.click(boton('Cambiar Creatina'));

    expect(pedido(2).excluir).toEqual([CREA.url, 'https://test/Crea B']);
    expect(pedido(3).excluir).toEqual(['https://test/Crea B']);
    expect(screen.getByText('Crea A')).toBeInTheDocument();
  });

  it('sin otra opción deja el stack y avisa en el ítem', async () => {
    const { user } = await armado();
    responder(CREA);

    await user.click(boton('Cambiar Creatina'));

    expect(within(items()[1]).getByRole('status')).toHaveTextContent('No hay otra opción');
    expect(screen.getByText('Crea A')).toBeInTheDocument();
    expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(2);
  });

  it.each([
    ['rechazado', () => Promise.reject(new Error('red'))],
    ['sin respuesta', () => Promise.resolve(null)],
  ])('un pedido %s deja el stack y avisa', async (_caso, falla) => {
    const { user } = await armado();
    fetchSuplementosBuilder.mockImplementationOnce(falla);

    await user.click(boton('Cambiar Creatina'));

    expect(screen.getByRole('alert')).toHaveTextContent('Error al conectar con el servidor.');
    expect(screen.getByText('Crea A')).toBeInTheDocument();
  });

  it('Volver a la anterior la restaura y devuelve el foco a su Cambiar', async () => {
    const { user } = await armado();
    responder(producto('Creatina', 'Crea B', 90000));
    await user.click(boton('Cambiar Creatina'));
    expect(screen.getByText('Pagás $20.000 más')).toBeInTheDocument();

    await user.click(boton('Volver a la anterior'));

    expect(screen.getByText('Crea A')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Volver a la anterior' })).not.toBeInTheDocument();
    expect(boton('Cambiar Creatina')).toHaveFocus();
  });

  it.each([
    ['otro cambio', 'Cambiar Magnesio'],
    ['sumar', 'Sumar Hongos'],
    ['cambiar todo', 'Cambiar todo el stack'],
  ])('%s borra la vuelta', async (_caso, accion) => {
    const { user } = await armado();
    responder(producto('Creatina', 'Crea B', 20000));
    await user.click(boton('Cambiar Creatina'));
    fetchSuplementosBuilder.mockReturnValue(new Promise(() => {}));

    await user.click(boton(accion));

    expect(screen.queryByRole('button', { name: 'Volver a la anterior' })).not.toBeInTheDocument();
  });

  it('editar la lista también borra la vuelta', async () => {
    const { user } = await armado();
    responder(producto('Creatina', 'Crea B', 20000));
    await user.click(boton('Cambiar Creatina'));

    await user.click(boton('Editar la lista'));
    await user.click(boton('Armar stack con 3'));

    expect(screen.queryByRole('button', { name: 'Volver a la anterior' })).not.toBeInTheDocument();
  });

  it('el último toque gana: aborta el anterior y muestra Buscando en el ocupado', async () => {
    const { user } = await armado();
    fetchSuplementosBuilder.mockReturnValue(new Promise(() => {}));

    await user.click(boton('Cambiar Creatina'));
    const ocupado = within(items()[1]).getByRole('button', { name: 'Buscando...' });
    expect(ocupado).toHaveAttribute('aria-disabled', 'true');
    expect(items()[1]).toHaveAttribute('aria-busy', 'true');
    await user.click(ocupado);
    expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(2);

    await user.click(boton('Cambiar Magnesio'));

    expect(fetchSuplementosBuilder.mock.calls[1][1].signal.aborted).toBe(true);
    expect(fetchSuplementosBuilder.mock.calls[2][1].signal.aborted).toBe(false);
    expect(items()[1]).toHaveAttribute('aria-busy', 'false');
  });
});

describe('SuplementosPanel — sumar', () => {
  it('pide sólo ese tipo con el saldo, lo agrega al final, enfoca y queda elegido', async () => {
    const { user } = await armado({ presupuesto: '400000' });
    responder(producto('Hongos', 'Melena', 5000));

    await user.click(boton('Sumar Hongos'));

    expect(pedido(1)).toMatchObject({ tipos: ['Hongos'], presupuesto: 120000, excluir: [] });
    expect(items()).toHaveLength(4);
    expect(items()[3]).toHaveTextContent('Melena');
    expect(boton('Cambiar Hongos')).toHaveFocus();
    expect(screen.queryByRole('heading', { name: 'Sumar' })).not.toBeInTheDocument();

    await user.click(boton('Editar la lista'));
    expect(boton('Hongos, 2')).toHaveAttribute('aria-pressed', 'true');
  });

  it('sin respuesta de producto avisa y no cambia nada', async () => {
    const { user } = await armado();
    responder();

    await user.click(boton('Sumar Hongos'));

    expect(screen.getByRole('status')).toHaveTextContent('Sin stock');
    expect(items()).toHaveLength(3);
    expect(boton('Sumar Hongos')).not.toHaveAttribute('aria-pressed');
  });

  it('ofrece hasta 7, por prioridad, sin los del stack ni los vacíos', async () => {
    const tipos = [
      'Zinc', 'Creatina', 'Magnesio', 'Foco', 'Hidratación', 'Glutamina', 'Omega 3', 'Pasta de Maní',
      'Maple / Sirope', 'Alfajor Proteico', 'Barra Proteica',
    ].map(tipo => ({ tipo, grupo: null, cantidad: 3 }));
    await armado({ respuesta: stack([CREA], ['Magnesio']), catalogo: [...tipos, { tipo: 'BCAA', cantidad: 0 }] });

    const chips = within(screen.getByRole('region', { name: 'Sumar' })).getAllByRole('button');

    expect(chips.map(c => c.getAttribute('aria-label'))).toEqual([
      'Sumar Barras', 'Sumar Alfajores', 'Sumar Maple y siropes', 'Sumar Pasta de maní', 'Sumar Omega 3',
      'Sumar Glutamina', 'Sumar Hidratación',
    ]);
  });
});

describe('SuplementosPanel — resultado', () => {
  it.each([
    ['400000', 'Te quedan $120.000 de $400.000'],
    ['100000', 'Te pasaste $180.000 de $100.000'],
  ])('con presupuesto %s muestra el saldo', async (presupuesto, texto) => {
    await armado({ presupuesto });

    expect(screen.getByText(texto)).toBeInTheDocument();
  });

  it('sin presupuesto no hay línea de saldo', async () => {
    await armado();

    expect(screen.queryByText(/Te (quedan|pasaste)/)).not.toBeInTheDocument();
    expect(screen.getByText('$280.000')).toHaveAttribute('aria-live', 'polite');
  });

  it('muestra precio por unidad y de dónde sale', async () => {
    await armado({ respuesta: stack([
      { ...PROTE, precioUnitario: { valor: 22545, cada: 100, unidad: 'g' } },
      { ...CREA, marca: '', precioUnitario: { valor: 229, cada: 1, unidad: 'cápsula' } },
      { ...MAGNE, precioUnitario: null },
    ]) });

    expect(screen.getByText('$22.545 cada 100 g')).toBeInTheDocument();
    expect(screen.getByText('$229 por cápsula')).toBeInTheDocument();
    expect(screen.getByText('En Entreno')).toBeInTheDocument();
    expect(screen.getAllByText('ENA, en Entreno')).toHaveLength(2);
    expect(items()[2]).not.toHaveTextContent(/cada|por/);
  });

  it('sin foto dibuja el envase del tipo', async () => {
    const { container } = await armado();

    expect([...container.querySelectorAll('[data-envase]')].map(e => e.dataset.envase))
      .toEqual(['pote', 'doypack', 'frasco']);
  });

  it('sólo sin stock: envase vacío, sin total ni Cambiar todo', async () => {
    const { container } = await armado({ respuesta: stack([], ['Creatina']) });

    expect(items()).toHaveLength(1);
    expect(items()[0]).toHaveTextContent('CreatinaSin stock');
    expect(container.querySelector('[data-envase]').dataset.envase).toBe('vacio');
    expect(screen.queryByRole('button', { name: /Cambiar todo/ })).not.toBeInTheDocument();
    expect(screen.queryByText(/\$/)).not.toBeInTheDocument();
  });

  it('en mobile: Tu stack, barra con saldo y el nombre lleva a la tienda', async () => {
    mobile();
    await armado({ presupuesto: '100000' });

    expect(screen.getByRole('heading', { name: 'Tu stack' })).toHaveFocus();
    expect(boton('Editar lista')).toBeInTheDocument();
    expect(boton('Cambiar todo')).toBeInTheDocument();
    expect(screen.getByText('Te pasaste $180.000')).toHaveClass('text-danger');
    expect(screen.getByRole('link', { name: 'Whey A' })).toHaveAttribute('href', PROTE.url);
  });
});
