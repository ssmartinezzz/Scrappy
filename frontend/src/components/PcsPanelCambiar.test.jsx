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

const url = nombre => `https://test/${nombre}`;
const pick = (slot, nombre, specs = {}, precio = 100000) => ({
  slot, sitio: 'rockethard', nombre, precio, url: url(nombre), img: '', marca: '', specs,
});
const respuesta = (picks, overrides = {}) => ({
  picks,
  sinStock: [],
  sinCompatible: [],
  presupuesto: 3000000,
  totalEstimado: 2000000,
  excedente: 0,
  cambioMasBarato: null,
  mensajes: {},
  ...overrides,
});

const MOTHER = pick('mother', 'Mother A', { socket: 'AM5', ddr: 'DDR5' });
const CPU = pick('cpu', 'Ryzen A', { socket: 'AM5' });
const COOLER = pick('cooler', 'Cooler A');
const RAM = pick('ram', 'Kit 32', { capacidadGb: 32, ddr: 'DDR5' });
const FUENTE = pick('fuente', 'Fuente A', { watts: 650 });
const PC = [MOTHER, CPU, COOLER, RAM, FUENTE];

const OTRA_RAM = pick('ram', 'Kit 16', { capacidadGb: 16, ddr: 'DDR5' });
const con = (picks, nuevo) => picks.map(p => (p.slot === nuevo.slot ? nuevo : p));
const sin = (...slots) => PC.filter(p => !slots.includes(p.slot));
const armada = (picks = PC, overrides = {}) => respuesta(picks, overrides);
const cambiada = () => respuesta(con(PC, OTRA_RAM), { totalEstimado: 1499200 });

const boton = nombre => screen.getByRole('button', { name: nombre });
const fila = nombre => screen.getByRole('link', { name: nombre }).closest('li');
const llamada = n => fetchPcsBuilder.mock.calls[n][0];
const senal = n => fetchPcsBuilder.mock.calls[n][1].signal;

function pendiente() {
  let resolver;
  const promesa = new Promise(resolve => { resolver = resolve; });
  return { promesa, resolver };
}

function enMobile() {
  vi.stubGlobal('matchMedia', query => ({
    matches: false, media: query, addEventListener: () => {}, removeEventListener: () => {},
  }));
}

async function armar(user, props) {
  const vista = render(<PcsPanel {...props} />);
  await user.click(boton('Armar la PC'));
  await screen.findByRole('heading', { name: 'Tu PC' });
  return vista;
}

beforeEach(() => {
  vi.resetAllMocks();
  fetchPcsBuilder.mockResolvedValue(armada());
  fetchPcPreferencia.mockResolvedValue(null);
  savePcPreferencia.mockResolvedValue(null);
  fetchIndices.mockResolvedValue({});
});

afterEach(() => vi.unstubAllGlobals());

describe('PcsPanel — Cambiar una parte', () => {
  it('fija las demás, excluye la actual y no guarda la preferencia', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(boton('Media'));
    await user.click(boton('Armar la PC'));
    await screen.findByRole('heading', { name: 'Tu PC' });
    savePcPreferencia.mockClear();
    fetchPcsBuilder.mockResolvedValue(cambiada());

    await user.click(boton('Cambiar la memoria'));

    expect(await screen.findByRole('link', { name: 'Kit 16' })).toBeInTheDocument();
    expect(llamada(1).fijar).toEqual(sin('ram').map(p => ({ slot: p.slot, url: p.url })));
    expect(llamada(1).excluir).toEqual([url('Kit 32')]);
    expect(llamada(1).excluirSocket).toBe('');
    expect(llamada(1).gama).toBe(llamada(0).gama);
    expect(savePcPreferencia).not.toHaveBeenCalled();
    expect(boton('Cambiar la memoria')).toHaveFocus();
  });

  it('en homelab el disco de sistema y el de datos se piden por separado', async () => {
    const sistema = pick('sistema', 'SSD');
    const datos = pick('datos', 'HDD');
    fetchPcsBuilder.mockResolvedValue(armada([sistema, datos]));
    const user = userEvent.setup();
    await armar(user);
    fetchPcsBuilder.mockResolvedValue(armada([sistema, pick('datos', 'HDD 2')]));

    await user.click(boton('Cambiar el disco de datos'));
    await screen.findByRole('link', { name: 'HDD 2' });
    fetchPcsBuilder.mockResolvedValue(armada([pick('sistema', 'SSD 2'), pick('datos', 'HDD 2')]));
    await user.click(boton('Cambiar el disco de sistema'));
    await screen.findByRole('link', { name: 'SSD 2' });

    expect(llamada(1).fijar).toEqual([{ slot: 'sistema', url: url('SSD') }]);
    expect(llamada(1).excluir).toEqual([url('HDD')]);
    expect(llamada(2).fijar).toEqual([{ slot: 'datos', url: url('HDD 2') }]);
    expect(llamada(2).excluir).toEqual([url('SSD')]);
  });

  it('el historial acumula por slot y Armar la PC lo reinicia', async () => {
    const user = userEvent.setup();
    await armar(user);
    fetchPcsBuilder.mockResolvedValue(cambiada());
    await user.click(boton('Cambiar la memoria'));
    await screen.findByRole('link', { name: 'Kit 16' });
    const tercera = pick('ram', 'Kit 64', { capacidadGb: 64 });
    fetchPcsBuilder.mockResolvedValue(armada(con(PC, tercera)));
    await user.click(boton('Cambiar la memoria'));
    await screen.findByRole('link', { name: 'Kit 64' });

    expect(llamada(2).excluir).toEqual([url('Kit 32'), url('Kit 16')]);

    await user.click(boton('Armar otra'));
    fetchPcsBuilder.mockResolvedValue(armada());
    await user.click(boton('Armar la PC'));
    await screen.findByRole('link', { name: 'Kit 32' });

    expect(llamada(3).excluir).toEqual([]);
    expect(screen.queryByRole('button', { name: /^Volver a/ })).not.toBeInTheDocument();
  });

  it('el historial tiene tope de 8', async () => {
    const soloRam = i => armada([pick('ram', `R${i}`)]);
    fetchPcsBuilder.mockResolvedValue(soloRam(0));
    const user = userEvent.setup();
    await armar(user);

    for (let i = 1; i <= 10; i++) {
      fetchPcsBuilder.mockResolvedValue(soloRam(i));
      await user.click(boton('Cambiar la memoria'));
      await screen.findByRole('link', { name: `R${i}` });
    }

    expect(llamada(10).excluir).toEqual([2, 3, 4, 5, 6, 7, 8, 9].map(i => url(`R${i}`)));
  });

  it('sin más opciones reintenta excluyendo sólo la actual y recicla el historial', async () => {
    const user = userEvent.setup();
    await armar(user);
    fetchPcsBuilder.mockResolvedValue(cambiada());
    await user.click(boton('Cambiar la memoria'));
    await screen.findByRole('link', { name: 'Kit 16' });
    fetchPcsBuilder
      .mockResolvedValueOnce(armada(sin('ram'), { sinStock: ['ram'] }))
      .mockResolvedValue(armada());

    await user.click(boton('Cambiar la memoria'));

    expect(await screen.findByRole('link', { name: 'Kit 32' })).toBeInTheDocument();
    expect(llamada(2).excluir).toEqual([url('Kit 32'), url('Kit 16')]);
    expect(llamada(3).excluir).toEqual([url('Kit 16')]);
    fetchPcsBuilder.mockResolvedValue(cambiada());
    await user.click(boton('Cambiar la memoria'));
    await screen.findByRole('link', { name: 'Kit 16' });
    expect(llamada(4).excluir).toEqual([url('Kit 16'), url('Kit 32')]);
  });

  it('sin otra opción avisa en la fila y deja la PC como estaba', async () => {
    const user = userEvent.setup();
    await armar(user);
    fetchPcsBuilder.mockResolvedValue(armada(sin('ram'), { sinStock: ['ram'] }));

    await user.click(boton('Cambiar la memoria'));

    expect(await within(fila('Kit 32')).findByRole('status')).toHaveTextContent('No hay otra memoria compatible');
    expect(fetchPcsBuilder).toHaveBeenCalledTimes(2);
    expect(screen.queryByRole('button', { name: /^Volver a/ })).not.toBeInTheDocument();

    fetchPcsBuilder.mockResolvedValue(armada(con(PC, pick('fuente', 'Fuente B', { watts: 750 }))));
    await user.click(boton('Cambiar la fuente'));
    await screen.findByRole('link', { name: 'Fuente B' });
    expect(screen.queryByText('No hay otra memoria compatible')).not.toBeInTheDocument();
  });

  it('si la que falta es una fijada, muestra el mensaje del servidor', async () => {
    const user = userEvent.setup();
    await armar(user);
    fetchPcsBuilder.mockResolvedValue(armada(con(sin('fuente'), OTRA_RAM), {
      sinStock: ['fuente'], mensajes: { fuente: 'la fuente ya no está en stock' },
    }));

    await user.click(boton('Cambiar la memoria'));

    expect(await within(fila('Kit 32')).findByRole('status')).toHaveTextContent('La fuente ya no está en stock');
    expect(screen.getByRole('link', { name: 'Fuente A' })).toBeInTheDocument();
  });

  it.each([
    ['null', () => fetchPcsBuilder.mockResolvedValue(null), 'No se pudo armar la PC.'],
    ['un rechazo', () => fetchPcsBuilder.mockRejectedValue(new Error('down')), 'Error al conectar con el servidor.'],
  ])('con %s avisa y no toca la PC', async (_, fallar, texto) => {
    const user = userEvent.setup();
    await armar(user);
    fallar();

    await user.click(boton('Cambiar la memoria'));

    expect(await screen.findByRole('alert')).toHaveTextContent(texto);
    expect(screen.getByRole('link', { name: 'Kit 32' })).toBeInTheDocument();
    expect(boton('Cambiar la memoria')).toBeEnabled();
  });

  it('sólo la fila queda ocupada, no se puede guardar y otro cambio aborta el anterior', async () => {
    const primero = pendiente();
    const segundo = pendiente();
    const user = userEvent.setup();
    await armar(user, { onSavePc: vi.fn() });
    fetchPcsBuilder.mockReturnValueOnce(primero.promesa).mockReturnValueOnce(segundo.promesa);

    await user.click(boton('Cambiar la memoria'));

    const ocupado = boton('Buscando...');
    expect(ocupado).toHaveAttribute('aria-disabled', 'true');
    expect(ocupado.closest('[aria-busy="true"]')).toHaveTextContent('Kit 32');
    expect(boton('Guardar esta PC')).toBeDisabled();
    expect(boton('Cambiar la fuente')).toBeEnabled();

    await user.click(boton('Cambiar la fuente'));
    expect(senal(1).aborted).toBe(true);
    await act(async () => primero.resolver(cambiada()));

    expect(screen.getByRole('link', { name: 'Kit 32' })).toBeInTheDocument();
    expect(boton('Buscando...').closest('li')).toHaveTextContent('Fuente A');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();

    await act(async () => segundo.resolver(armada(con(PC, pick('fuente', 'Fuente B', { watts: 750 })))));

    expect(screen.getByRole('link', { name: 'Fuente B' })).toBeInTheDocument();
    expect(boton('Guardar esta PC')).toBeEnabled();
  });

  it.each([
    ['Armar otra', async user => user.click(boton('Armar otra'))],
    ['desmontar', async (_, vista) => vista.unmount()],
  ])('%s aborta el pedido en curso', async (_, salir) => {
    const user = userEvent.setup();
    const vista = await armar(user);
    fetchPcsBuilder.mockReturnValue(pendiente().promesa);
    await user.click(boton('Cambiar la memoria'));

    await salir(user, vista);

    expect(senal(1).aborted).toBe(true);
  });
});

describe('PcsPanel — deshacer', () => {
  it('muestra la diferencia, restaura sin pedir y devuelve el foco a la fila', async () => {
    const user = userEvent.setup();
    await armar(user);
    fetchPcsBuilder.mockResolvedValue(cambiada());
    await user.click(boton('Cambiar la memoria'));
    await screen.findByRole('link', { name: 'Kit 16' });

    expect(within(fila('Kit 16')).getByRole('status')).toHaveTextContent('Pagás $500.800 menos');
    await user.click(boton('Volver a 32 GB'));

    expect(screen.getByRole('link', { name: 'Kit 32' })).toBeInTheDocument();
    expect(fetchPcsBuilder).toHaveBeenCalledTimes(2);
    expect(screen.queryByRole('button', { name: /^Volver a/ })).not.toBeInTheDocument();
    expect(boton('Cambiar la memoria')).toHaveFocus();
  });

  it.each([
    [2020000, 'Pagás $20.000 más'],
    [2000000, 'Mismo precio'],
  ])('con total %s dice "%s" y sin dato distintivo ofrece Deshacer', async (totalEstimado, texto) => {
    const user = userEvent.setup();
    await armar(user);
    const otra = pick('fuente', 'Fuente B', { watts: 650 });
    fetchPcsBuilder.mockResolvedValue(armada(con(PC, otra), { totalEstimado }));

    await user.click(boton('Cambiar la fuente'));

    expect(await screen.findByText(texto)).toBeInTheDocument();
    expect(boton('Deshacer')).toBeInTheDocument();
  });

  it('también deshace "Usar"', async () => {
    fetchPcsBuilder.mockResolvedValue(armada(PC, {
      totalEstimado: 3186045, excedente: 186045, cambioMasBarato: { pick: OTRA_RAM, total: 2685245 },
    }));
    const user = userEvent.setup();
    await armar(user);
    await user.click(boton('Usar 16 GB'));

    expect(screen.getByText('Pagás $500.800 menos')).toBeInTheDocument();
    await user.click(boton('Volver a 32 GB'));

    expect(screen.getByRole('link', { name: 'Kit 32' })).toBeInTheDocument();
    expect(screen.getByText('Te pasaste $186.045 de $3.000.000.')).toBeInTheDocument();
    expect(fetchPcsBuilder).toHaveBeenCalledTimes(1);
  });
});

describe('PcsPanel — mother y procesador', () => {
  const OTRA = [
    pick('mother', 'Mother I', { socket: 'LGA1700', ddr: 'DDR5' }),
    pick('cpu', 'Intel I', { socket: 'LGA1700' }),
    pick('ram', 'Kit I', { capacidadGb: 32 }),
    FUENTE,
  ];

  it('el selector nombra lo que cambia y Escape devuelve el foco sin pedir', async () => {
    const user = userEvent.setup();
    await armar(user);

    await user.click(boton('Cambiar la mother'));

    const dialogo = screen.getByRole('dialog', { name: 'Cambiar la mother' });
    expect(within(dialogo).getByRole('button', { name: /^Sólo la mother/ })).toHaveTextContent('AM5, DDR5');
    expect(within(dialogo).getByRole('button', { name: /^Otra plataforma/ }))
      .toHaveTextContent('Mother, procesador, cooler y memoria');
    await user.keyboard('{Escape}');

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(boton('Cambiar la mother')).toHaveFocus();
    expect(fetchPcsBuilder).toHaveBeenCalledTimes(1);
  });

  it('Sólo el procesador fija el resto', async () => {
    const user = userEvent.setup();
    await armar(user);
    fetchPcsBuilder.mockResolvedValue(armada(con(PC, pick('cpu', 'Ryzen B', { socket: 'AM5' }))));

    await user.click(boton('Cambiar el procesador'));
    await user.click(boton(/^Sólo el procesador/));

    expect(await screen.findByRole('link', { name: 'Ryzen B' })).toBeInTheDocument();
    expect(llamada(1).fijar).toEqual(sin('cpu').map(p => ({ slot: p.slot, url: p.url })));
    expect(llamada(1).excluir).toEqual([url('Ryzen A')]);
    expect(boton('Cambiar el procesador')).toHaveFocus();
  });

  it('Otra plataforma excluye el socket, admite quedarse sin cooler y se deshace', async () => {
    const user = userEvent.setup();
    await armar(user);
    fetchPcsBuilder.mockResolvedValue(armada(OTRA, { totalEstimado: 2100000 }));

    await user.click(boton('Cambiar el procesador'));
    await user.click(boton(/^Otra plataforma/));

    expect(await screen.findByRole('link', { name: 'Mother I' })).toBeInTheDocument();
    expect(llamada(1).fijar).toEqual([{ slot: 'fuente', url: FUENTE.url }]);
    expect(llamada(1).excluir).toEqual([]);
    expect(llamada(1).excluirSocket).toBe('AM5');
    expect(within(fila('Mother I')).getByRole('status')).toHaveTextContent('Pagás $100.000 más');

    await user.click(boton('Deshacer'));

    expect(screen.getByRole('link', { name: 'Cooler A' })).toBeInTheDocument();
    expect(boton('Cambiar la mother')).toHaveFocus();
    expect(fetchPcsBuilder).toHaveBeenCalledTimes(2);
  });

  it('sin otra plataforma lo dice bajo la mother y no reintenta', async () => {
    const user = userEvent.setup();
    await armar(user);
    fetchPcsBuilder.mockResolvedValue(armada([FUENTE], { sinStock: ['mother', 'cpu', 'ram'] }));

    await user.click(boton('Cambiar la mother'));
    await user.click(boton(/^Otra plataforma/));

    expect(await within(fila('Mother A')).findByRole('status')).toHaveTextContent('No hay otra plataforma compatible');
    expect(fetchPcsBuilder).toHaveBeenCalledTimes(2);
  });

  it('sin socket conocido cambia directo', async () => {
    const mother = pick('mother', 'Mother X');
    fetchPcsBuilder.mockResolvedValue(armada([mother]));
    const user = userEvent.setup();
    await armar(user);
    fetchPcsBuilder.mockResolvedValue(armada([pick('mother', 'Mother Y')]));

    await user.click(boton('Cambiar la mother'));

    expect(await screen.findByRole('link', { name: 'Mother Y' })).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(llamada(1).excluirSocket).toBe('');
  });

  it('en mobile es una hoja con asa', async () => {
    enMobile();
    const user = userEvent.setup();
    await armar(user);

    await user.click(boton('Cambiar la mother'));

    expect(within(screen.getByRole('dialog')).getByTestId('asa')).toBeInTheDocument();
  });
});
