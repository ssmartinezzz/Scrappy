import { act, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import PcsPanel from '@/components/PcsPanel';
import { fetchIndices, fetchPcPreferencia, fetchPcsBuilder, savePcPreferencia } from '@/api';

vi.mock('@/api', async importOriginal => ({
  ...(await importOriginal()),
  fetchPcsBuilder: vi.fn(),
  fetchPcPreferencia: vi.fn(),
  savePcPreferencia: vi.fn(),
  fetchIndices: vi.fn(),
}));

const pick = (slot, nombre, specs = {}) => ({
  slot, sitio: 'rockethard', nombre, precio: 100000, url: `https://test/${nombre}`, img: '', marca: '', specs,
});
const respuesta = picks => ({
  picks, sinStock: [], sinCompatible: [], presupuesto: 0, totalEstimado: 100000, excedente: 0,
  cambioMasBarato: null, mensajes: {},
});
const PC = [pick('mother', 'Mother A', { socket: 'AM5' }), pick('cpu', 'Ryzen A'), pick('ram', 'Kit A')];

const boton = nombre => screen.getByRole('button', { name: nombre });
const entran = () => [...document.querySelectorAll('svg [data-entra]')].map(n => n.dataset.entra);

let cambiarAncho;
function conAncho() {
  const oyentes = new Set();
  let escritorio = true;
  vi.stubGlobal('matchMedia', query => ({
    get matches() { return escritorio; },
    media: query,
    addEventListener: (_, fn) => oyentes.add(fn),
    removeEventListener: (_, fn) => oyentes.delete(fn),
  }));
  cambiarAncho = valor => act(() => {
    escritorio = valor;
    oyentes.forEach(fn => fn({ matches: valor }));
  });
}

async function armar(user) {
  await user.click(boton('Armar la PC'));
  await screen.findByRole('heading', { name: 'Tu PC' });
}

beforeEach(() => {
  vi.resetAllMocks();
  fetchPcsBuilder.mockResolvedValue(respuesta(PC));
  fetchPcPreferencia.mockResolvedValue(null);
  savePcPreferencia.mockResolvedValue(null);
  fetchIndices.mockResolvedValue({});
});

afterEach(() => vi.unstubAllGlobals());

describe('PcsPanel — movimiento al elegir', () => {
  it('tocar marca la pieza que entra, tocar de nuevo la saca', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);

    await user.click(boton('AMD'));
    expect(entran()).toEqual(['cpu']);
    await user.click(boton('NVIDIA'));
    expect(entran()).toEqual(['cpu', 'gpu']);
    await user.click(boton('AMD'));
    expect(entran()).toEqual(['gpu']);
    await user.click(boton('AMD'));
    expect(entran()).toEqual(['cpu', 'gpu']);
  });

  it('lo que restaura la preferencia no se anima', async () => {
    fetchPcPreferencia.mockResolvedValue({ marcaCpu: 'amd' });
    render(<PcsPanel />);

    await waitFor(() => expect(boton('AMD')).toHaveAttribute('aria-pressed', 'true'));
    expect(document.querySelector('svg [data-parte="cpu"]')).not.toBeNull();
    expect(entran()).toEqual([]);
  });

  it('cruzar los 900px no repite la entrada', async () => {
    conAncho();
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(boton('AMD'));

    cambiarAncho(false);
    expect(entran()).toEqual([]);
    cambiarAncho(true);
    expect(entran()).toEqual([]);
  });
});

describe('PcsPanel — movimiento del armado', () => {
  it('armar marca cada pieza; cambiar, deshacer y volver no', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);
    expect(entran()).toEqual(['mother', 'cpu', 'ram']);

    fetchPcsBuilder.mockResolvedValue(respuesta([PC[0], PC[1], pick('ram', 'Kit B')]));
    await user.click(boton('Cambiar la memoria'));
    await screen.findByRole('link', { name: 'Kit B' });
    expect(entran()).toEqual([]);

    await user.click(boton('Deshacer'));
    expect(entran()).toEqual([]);

    await user.click(boton('Armar otra'));
    expect(document.querySelector('svg')).not.toBeNull();
    expect(entran()).toEqual([]);
  });

  it('cruzar los 900px después de armar no repite la entrada', async () => {
    conAncho();
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    cambiarAncho(false);
    cambiarAncho(true);

    expect(document.querySelector('svg')).not.toBeNull();
    expect(entran()).toEqual([]);
  });
});

describe('PcsPanel — selector al cerrar', () => {
  let estilo;

  beforeEach(() => {
    estilo = document.head.appendChild(document.createElement('style'));
    estilo.textContent = '[role="dialog"][data-state="open"] { animation-name: enter } '
      + '[role="dialog"][data-state="closed"] { animation-name: exit }';
  });

  afterEach(() => estilo.remove());

  function terminarSalida(dialogo) {
    const evento = new Event('animationend', { bubbles: true });
    evento.animationName = 'exit';
    act(() => { dialogo.dispatchEvent(evento); });
  }

  it.each([
    ['Escape', user => user.keyboard('{Escape}'), 1],
    ['elegir', user => user.click(boton(/^Sólo la mother/)), 2],
  ])('tras %s conserva el contenido hasta que termina y devuelve el foco', async (_, salir, pedidos) => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);
    const origen = boton('Cambiar la mother');
    await user.click(origen);
    const dialogo = screen.getByRole('dialog');
    fetchPcsBuilder.mockReturnValue(new Promise(() => {}));

    await salir(user);

    expect(fetchPcsBuilder).toHaveBeenCalledTimes(pedidos);
    expect(dialogo).toHaveAttribute('data-state', 'closed');
    expect(within(dialogo).getByText('Cambiar la mother')).toBeInTheDocument();
    expect(within(dialogo).getByText('Otra plataforma')).toBeInTheDocument();

    terminarSalida(dialogo);

    expect(dialogo).not.toBeInTheDocument();
    await waitFor(() => expect(origen).toHaveFocus());
  });
});
