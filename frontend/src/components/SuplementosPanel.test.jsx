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

describe('SuplementosPanel — Regenerar', () => {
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

  it('Regenerar manda lo ya mostrado, para que el servidor ofrezca otro', async () => {
    const user = userEvent.setup();
    render(<SuplementosPanel />);
    await armar(user);

    fetchSuplementosBuilder.mockResolvedValue({
      picks: [pick('Proteína en Polvo', 'Whey B')],
      sinStock: [],
    });
    await user.click(screen.getByRole('button', { name: 'Regenerar' }));
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(2));

    expect(excluirDeLaLlamada(1)).toEqual(['https://test/Whey A']);
  });

  it('Regenerar acumula a lo largo de varios clicks', async () => {
    const user = userEvent.setup();
    render(<SuplementosPanel />);
    await armar(user);

    for (const nombre of ['Whey B', 'Whey C']) {
      fetchSuplementosBuilder.mockResolvedValue({
        picks: [pick('Proteína en Polvo', nombre)], sinStock: [],
      });
      await user.click(screen.getByRole('button', { name: 'Regenerar' }));
    }
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(3));

    expect(excluirDeLaLlamada(2))
      .toEqual(['https://test/Whey A', 'https://test/Whey B']);
  });

  it('Armar arranca de cero aunque ya se haya regenerado', async () => {
    const user = userEvent.setup();
    render(<SuplementosPanel />);
    await armar(user);
    await user.click(screen.getByRole('button', { name: 'Regenerar' }));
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

    await user.click(screen.getByRole('button', { name: 'Regenerar' }));
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(2));

    await user.click(screen.getByRole('button', { name: 'Regenerar' }));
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
    await user.click(screen.getByRole('button', { name: 'Regenerar' }));
    await waitFor(() => expect(fetchSuplementosBuilder).toHaveBeenCalledTimes(2));

    await user.click(screen.getByRole('button', { name: 'Regenerar' }));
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
    await user.click(await screen.findByRole('button', { name: 'Regenerar' }));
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
