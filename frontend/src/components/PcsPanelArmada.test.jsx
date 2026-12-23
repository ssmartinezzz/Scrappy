import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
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

const pick = (slot, nombre, specs = {}, extra = {}) => ({
  slot, sitio: 'rockethard', nombre, precio: 100000, url: `https://test/${nombre}`, img: '', marca: '', specs, ...extra,
});
const respuesta = (overrides = {}) => ({
  picks: [pick('ram', 'Kit 32', { capacidadGb: 32 })],
  sinStock: [],
  sinCompatible: [],
  presupuesto: 3000000,
  totalEstimado: 3186045,
  excedente: 186045,
  cambioMasBarato: { pick: pick('ram', 'Kit 16', { capacidadGb: 16 }), total: 2685245 },
  mensajes: {},
  ...overrides,
});
const enPresupuesto = { totalEstimado: 2000000, excedente: 0, cambioMasBarato: null };

const boton = nombre => screen.getByRole('button', { name: nombre });
const barra = () => screen.queryByTestId('barra-presupuesto');

async function armar(user, props) {
  render(<PcsPanel {...props} />);
  await user.click(boton('Armar la PC'));
  await screen.findByRole('heading', { name: 'Tu PC' });
}

beforeEach(() => {
  vi.resetAllMocks();
  fetchPcsBuilder.mockResolvedValue(respuesta());
  fetchPcPreferencia.mockResolvedValue(null);
  savePcPreferencia.mockResolvedValue(null);
  fetchIndices.mockResolvedValue({});
});

afterEach(() => vi.unstubAllGlobals());

describe('PcArmada — presupuesto', () => {
  it('te pasaste: aplica el cambio más barato sin pedir nada', async () => {
    const user = userEvent.setup();
    await armar(user);
    expect(screen.getByText('Te pasaste $186.045 de $3.000.000.')).toBeInTheDocument();
    expect(screen.getByText('Con 16 GB: $2.685.245')).toBeInTheDocument();

    await user.click(boton('Usar 16 GB'));

    expect(screen.getByRole('link', { name: 'Kit 16' })).toBeInTheDocument();
    expect(screen.getByText('$2.685.245')).toBeInTheDocument();
    expect(screen.getByText('Te quedan $314.755')).toBeInTheDocument();
    expect(screen.queryByText(/Te pasaste/)).not.toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Tu PC' })).toHaveFocus();
    expect(fetchPcsBuilder).toHaveBeenCalledTimes(1);

    await user.click(boton('Cambiar la memoria'));
    expect(fetchPcsBuilder.mock.calls[1][0].excluir)
      .toEqual(['https://test/Kit 32', 'https://test/Kit 16']);
  });

  it('sin cambio más barato sólo dice cuánto se pasó', async () => {
    fetchPcsBuilder.mockResolvedValue(respuesta({ cambioMasBarato: null }));
    const user = userEvent.setup();
    await armar(user);

    expect(screen.getByText('Te pasaste $186.045 de $3.000.000.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^Usar/ })).not.toBeInTheDocument();
    expect(barra()).toHaveClass('bg-danger');
  });

  it('sin presupuesto no hay barra ni saldo', async () => {
    fetchPcsBuilder.mockResolvedValue(respuesta({ ...enPresupuesto, presupuesto: 0 }));
    const user = userEvent.setup();
    await armar(user);

    expect(barra()).not.toBeInTheDocument();
    expect(screen.queryByText(/Te quedan|Te pasaste/)).not.toBeInTheDocument();
  });
});

describe('PcArmada — partes faltantes', () => {
  const sinGabinete = respuesta({ ...enPresupuesto, sinCompatible: ['gabinete'] });

  async function conGabineteMediano(user) {
    fetchPcsBuilder.mockResolvedValue(sinGabinete);
    render(<PcsPanel />);
    await user.click(boton('Mediano'));
    await user.click(boton('Armar la PC'));
    await screen.findByText('Sin gabinete');
  }

  it('saca el filtro y rearma sin salir del resultado', async () => {
    const user = userEvent.setup();
    await conGabineteMediano(user);
    let resolver;
    fetchPcsBuilder.mockReturnValue(new Promise(res => { resolver = res; }));

    await user.click(boton('Sacar el tamaño'));

    expect(fetchPcsBuilder.mock.calls[1][0]).toMatchObject({ tamanioGabinete: '', excluir: [] });
    expect(screen.getByRole('heading', { name: 'Tu PC' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Kit 32' })).toBeInTheDocument();
    expect(boton('Sacar el tamaño')).toBeDisabled();
    expect(boton('Armar otra')).toBeDisabled();
    resolver(respuesta({ ...enPresupuesto, picks: [pick('gabinete', 'Torre')] }));
    expect(await screen.findByRole('link', { name: 'Torre' })).toBeInTheDocument();
  });

  it('si el rearmado falla, queda el resultado con la alerta', async () => {
    const user = userEvent.setup();
    await conGabineteMediano(user);
    fetchPcsBuilder.mockRejectedValue(new Error('down'));

    await user.click(boton('Sacar el tamaño'));

    expect(await screen.findByRole('alert')).toHaveTextContent('Error al conectar con el servidor.');
    expect(screen.getByRole('link', { name: 'Kit 32' })).toBeInTheDocument();
    expect(screen.queryByText('No se encontró ningún componente.')).not.toBeInTheDocument();
  });

  it('sin nada pedido no ofrece sacar nada', async () => {
    fetchPcsBuilder.mockResolvedValue(sinGabinete);
    const user = userEvent.setup();
    await armar(user);

    expect(screen.queryByRole('button', { name: /^Sacar/ })).not.toBeInTheDocument();
  });

  it('sin picks no hay total ni guardar', async () => {
    fetchPcsBuilder.mockResolvedValue(respuesta({ picks: [], sinStock: ['cpu'], cambioMasBarato: null }));
    const user = userEvent.setup();
    await armar(user, { onSavePc: vi.fn() });

    expect(screen.getByText('Sin procesador')).toBeInTheDocument();
    expect(screen.queryByText('$3.186.045')).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Guardar/ })).not.toBeInTheDocument();
  });
});

describe('PcArmada — lista e ilustración', () => {
  it('sin foto dibuja la parte y una foto rota cae al dibujo', async () => {
    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [pick('ram', 'Sin foto'), pick('cpu', 'Con foto', {}, { img: 'https://test/a.jpg' })],
    }));
    const user = userEvent.setup();
    await armar(user);
    const filas = within(screen.getByRole('list', { name: 'Partes' })).getAllByRole('listitem');
    const [cpu, ram] = filas;

    expect(ram.querySelector('svg')).toBeInTheDocument();
    const foto = cpu.querySelector('img');
    expect(foto).toHaveAttribute('alt', '');
    fireEvent.error(foto);
    expect(foto).not.toBeVisible();
    expect(cpu.querySelector('svg').parentElement).not.toHaveStyle({ display: 'none' });
  });

  it('homelab muestra los dos discos y un solo disco en el dibujo', async () => {
    fetchPcsBuilder.mockResolvedValue(respuesta({ picks: [pick('sistema', 'SSD'), pick('datos', 'HDD')] }));
    const user = userEvent.setup();
    await armar(user);

    expect(screen.getByText('Disco de sistema')).toBeInTheDocument();
    expect(screen.getByText('Disco de datos')).toBeInTheDocument();
    expect(document.querySelector('svg [data-parte="bahia"]')).toBeInTheDocument();
  });

  it('el mini PC no lleva ilustración', async () => {
    fetchPcsBuilder.mockResolvedValue(respuesta({ picks: [pick('minipc', 'N100')] }));
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(boton('Mini PC'));
    await user.click(boton('Armar la PC'));
    await screen.findByRole('heading', { name: 'Tu PC' });

    expect(document.querySelector('svg [data-parte="bahia"]')).not.toBeInTheDocument();
  });

  it('la compatibilidad aparece sólo con datos que la prueban', async () => {
    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [pick('mother', 'M', { socket: 'AM5' }), pick('cpu', 'C', { socket: 'AM5' })],
    }));
    const user = userEvent.setup();
    await armar(user);

    const seccion = screen.getByRole('region', { name: 'Compatibilidad' });
    expect(within(seccion).getAllByRole('listitem').map(li => li.textContent)).toEqual(['Mother y procesadorAM5']);
  });

  it('sin evidencia no hay sección de compatibilidad', async () => {
    const user = userEvent.setup();
    await armar(user);

    expect(screen.queryByRole('region', { name: 'Compatibilidad' })).not.toBeInTheDocument();
  });
});

describe('PcArmada — guardar', () => {
  it('queda "PC guardada" hasta que cambia el armado', async () => {
    const user = userEvent.setup();
    await armar(user, { onSavePc: vi.fn().mockResolvedValue(true) });

    await user.click(boton('Guardar esta PC'));
    expect(boton('PC guardada')).toBeDisabled();

    await user.click(boton('Usar 16 GB'));
    expect(boton('Guardar esta PC')).toBeEnabled();
  });

  it.each([
    ['un false', () => Promise.resolve(false)],
    ['un rechazo', () => Promise.reject(new Error('down'))],
  ])('%s avisa y deja reintentar', async (_, respuestaDeGuardado) => {
    const user = userEvent.setup();
    await armar(user, { onSavePc: vi.fn(respuestaDeGuardado) });

    await user.click(boton('Guardar esta PC'));

    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo guardar la PC.');
    expect(boton('Guardar esta PC')).toBeEnabled();
  });
});

describe('PcArmada — mobile', () => {
  beforeEach(() => {
    vi.stubGlobal('matchMedia', query => ({
      matches: false, media: query, addEventListener: () => {}, removeEventListener: () => {},
    }));
  });

  it('barra inferior con total, saldo y guardar; Editar pedido vuelve', async () => {
    const user = userEvent.setup();
    await armar(user, { onSavePc: vi.fn() });

    expect(screen.getByText('$3.186.045')).toBeInTheDocument();
    expect(screen.getByText('Te pasaste $186.045', { selector: '.text-danger' })).toBeInTheDocument();
    expect(boton('Guardar PC')).toBeInTheDocument();
    expect(boton('Cambiar la memoria')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Armar otra' })).not.toBeInTheDocument();
    expect(document.querySelector('svg [data-parte="bahia"]')).not.toBeInTheDocument();

    await user.click(boton('Editar pedido'));
    await waitFor(() => expect(screen.getByRole('heading', { name: 'Armador de PCs' })).toHaveFocus());
  });

  it('sin presupuesto la barra muestra dólares', async () => {
    fetchPcsBuilder.mockResolvedValue(respuesta({ ...enPresupuesto, presupuesto: 0 }));
    fetchIndices.mockResolvedValue({ usd: { confianza: 'observado', ultimoValor: 2000 } });
    const user = userEvent.setup();
    await armar(user);

    expect(await screen.findByText('US$ 1.000')).toBeInTheDocument();
  });
});
