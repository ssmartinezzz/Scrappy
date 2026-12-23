import { render, screen, waitFor, within } from '@testing-library/react';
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

const pick = {
  slot: 'mother', sitio: 'rockethard', nombre: 'B550M', precio: 100000,
  url: 'https://test/B550M', img: '', marca: 'Gigabyte', specs: null,
};
const respuesta = (overrides = {}) => ({
  picks: [pick], sinStock: [], sinCompatible: [], totalEstimado: 100000, mensajes: {}, ...overrides,
});

const grupo = nombre => within(screen.getByRole('group', { name: nombre }));
const boton = nombre => screen.getByRole('button', { name: nombre });
const llamada = n => fetchPcsBuilder.mock.calls[n][0];
const armar = user => user.click(boton('Armar la PC'));

beforeEach(() => {
  vi.resetAllMocks();
  fetchPcsBuilder.mockResolvedValue(respuesta());
  fetchPcPreferencia.mockResolvedValue(null);
  savePcPreferencia.mockResolvedValue(null);
  fetchIndices.mockResolvedValue({});
});

afterEach(() => vi.unstubAllGlobals());

describe('PcsPanel — etiquetas', () => {
  it('tocar de nuevo una etiqueta opcional la saca', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    for (const nombre of ['Alta', 'AMD', 'DDR5', '32 GB o más', 'NVMe', '750 W o más', 'Con WiFi', 'Dos módulos']) {
      await user.click(boton(nombre));
      expect(boton(nombre)).toHaveAttribute('aria-pressed', 'true');
      await user.click(boton(nombre));
      expect(boton(nombre)).toHaveAttribute('aria-pressed', 'false');
    }
    await armar(user);

    expect(llamada(0)).toMatchObject({
      gama: '', marcaCpu: '', ddr: '', ramMinimaGb: 0, tipoAlmacenamiento: '',
      wattsMinimos: 0, wifi: false, ramDual: false,
    });
  });

  it('el mínimo dice "o más" sólo cuando está elegido', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    const minimo = boton('32 GB o más');
    expect(minimo).toHaveTextContent(/^32 GB$/);

    await user.click(minimo);

    expect(minimo).toHaveTextContent('32 GB o más');
  });

  it('una sola etiqueta de placa a la vez, y una marca implica conGpu', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(boton('Sumar placa'));
    await user.click(boton('NVIDIA'));
    await user.click(boton('AMD Radeon'));

    const activas = grupo('Placa de video').getAllByRole('button', { pressed: true });
    expect(activas).toEqual([boton('AMD Radeon')]);
    await armar(user);
    expect(llamada(0)).toMatchObject({ conGpu: true, marcaGpu: 'amd' });
  });

  it('Servidor en casa esconde la placa, no la manda y la recupera al volver a Jugar', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(boton('Media'));
    await user.click(boton('NVIDIA'));
    await user.click(boton('Servidor en casa'));
    expect(screen.queryByRole('group', { name: 'Placa de video' })).not.toBeInTheDocument();

    await armar(user);
    expect(llamada(0)).toMatchObject({ conGpu: false, marcaGpu: '' });
    expect(savePcPreferencia.mock.calls[0][0]).toMatchObject({ conGpu: false, marcaGpu: null });

    await user.click(await screen.findByRole('button', { name: 'Armar otra' }));
    await user.click(boton('Jugar'));
    expect(boton('NVIDIA')).toHaveAttribute('aria-pressed', 'true');
  });

  it('Mini PC muestra sólo uso, potencia, sobrante y disco', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(boton('Mini PC'));

    const nombres = screen.getAllByRole('group').map(g => g.querySelector('p').textContent);
    expect(nombres).toEqual(['¿Para qué?', 'Potencia', 'Si sobra plata', 'Disco']);
  });

  it('elegir Servidor en casa con gabinete Mini lo limpia', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(boton('Mini'));
    await user.click(boton('Servidor en casa'));
    await armar(user);

    expect(llamada(0).tamanioGabinete).toBe('');
  });
});

describe('PcsPanel — cambio de pantalla', () => {
  it('Enter en el presupuesto arma', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.type(screen.getByLabelText('Presupuesto total'), '900000{Enter}');

    await waitFor(() => expect(fetchPcsBuilder).toHaveBeenCalledTimes(1));
    expect(llamada(0).presupuesto).toBe(900000);
  });

  it('mientras arma el botón queda deshabilitado', async () => {
    fetchPcsBuilder.mockReturnValue(new Promise(() => {}));
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    expect(boton('Armando...')).toBeDisabled();
  });

  it('"Armar otra" vuelve con todo lo elegido', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(boton('Intel'));
    await user.type(screen.getByLabelText('Presupuesto total'), '900000');
    await armar(user);
    await user.click(await screen.findByRole('button', { name: 'Armar otra' }));

    expect(boton('Intel')).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByLabelText('Presupuesto total')).toHaveValue('900.000');
  });

  it('el foco va al título al cambiar de pantalla, no al montar', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    expect(document.body).toHaveFocus();

    await armar(user);
    await waitFor(() => expect(screen.getByRole('heading', { name: 'Tu PC' })).toHaveFocus());

    await user.click(boton('Armar otra'));
    expect(screen.getByRole('heading', { name: 'Armador de PCs' })).toHaveFocus();
  });

  it('una respuesta vacía deja en la elección y lo dice', async () => {
    fetchPcsBuilder.mockResolvedValue(respuesta({ picks: [] }));
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    expect(await screen.findByRole('status')).toHaveTextContent('No se encontró ningún componente.');
    expect(screen.getByRole('heading', { name: 'Armador de PCs' })).toBeInTheDocument();
  });

  it('un error al armar queda en la elección', async () => {
    fetchPcsBuilder.mockRejectedValue(new Error('down'));
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    expect(await screen.findByRole('alert')).toHaveTextContent('Error al conectar con el servidor.');
    expect(screen.getByRole('heading', { name: 'Armador de PCs' })).toBeInTheDocument();
  });

  it('si el servidor responde con error, lo dice y no pierde el resultado anterior', async () => {
    fetchPcsBuilder.mockResolvedValueOnce(null);
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);
    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo armar la PC.');

    await armar(user);
    fetchPcsBuilder.mockResolvedValueOnce(null);
    await user.click(await screen.findByRole('button', { name: 'Regenerar' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo armar la PC.');
    expect(screen.getByRole('heading', { name: 'Tu PC' })).toBeInTheDocument();
  });

  it('un error al regenerar se ve en el resultado', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);
    fetchPcsBuilder.mockRejectedValue(new Error('down'));
    await user.click(await screen.findByRole('button', { name: 'Regenerar' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Error al conectar con el servidor.');
    expect(screen.getByRole('heading', { name: 'Tu PC' })).toBeInTheDocument();
  });
});

describe('PcsPanel — mobile', () => {
  beforeEach(() => {
    vi.stubGlobal('matchMedia', query => ({
      matches: false, media: query, addEventListener: () => {}, removeEventListener: () => {},
    }));
  });

  it('un solo campo de presupuesto, "Radeon" corto y sin "Pediste" si no se pidió nada', () => {
    render(<PcsPanel />);

    expect(screen.getAllByLabelText('Presupuesto')).toHaveLength(1);
    expect(screen.queryByLabelText('Presupuesto total')).not.toBeInTheDocument();
    expect(boton('Radeon')).toBeInTheDocument();
    expect(screen.queryByText('Pediste')).not.toBeInTheDocument();
  });

  it('"Pediste" lista lo pedido', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    for (const nombre of ['AMD', 'NVIDIA', 'DDR5', '32 GB o más', 'NVMe', '1 TB o más']) {
      await user.click(boton(nombre));
    }

    const lista = screen.getByText('Pediste').parentElement;
    expect(within(lista).getAllByRole('listitem').map(li => li.textContent))
      .toEqual(['AMD', 'NVIDIA', 'DDR5, 32 GB o más', 'NVMe, 1 TB o más']);
  });
});
