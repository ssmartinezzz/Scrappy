import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import PcsPanel from '@/components/PcsPanel';
import { fetchPcPreferencia, fetchPcsBuilder, fmt, savePcPreferencia } from '@/api';
import { sitioLabel } from '@/lib/sitios';

vi.mock('@/api', async importOriginal => ({
  ...(await importOriginal()),
  fetchPcsBuilder: vi.fn(),
  fetchPcPreferencia: vi.fn(),
  savePcPreferencia: vi.fn(),
}));

const pick = (slot, nombre, extra = {}) => ({
  slot,
  sitio: 'rockethard',
  nombre,
  precio: 100000,
  url: `https://test/${nombre}`,
  img: '',
  marca: 'Gigabyte',
  specs: { socket: '', ddr: '', formFactor: '', watts: 0, capacidadGb: 0, tipoMemoria: '' },
  ...extra,
});

function respuesta(overrides = {}) {
  return {
    picks: [pick('mother', 'B550M')],
    sinStock: [],
    sinCompatible: [],
    presupuesto: 0,
    totalEstimado: 100000,
    mensajes: {},
    ...overrides,
  };
}

const linea = (...specs) => [...specs, `en ${sitioLabel('rockethard')}`].join(', ');

function llamada(n) {
  return fetchPcsBuilder.mock.calls[n][0];
}

beforeEach(() => {
  vi.clearAllMocks();
  fetchPcsBuilder.mockResolvedValue(respuesta());
  fetchPcPreferencia.mockResolvedValue(null);
  savePcPreferencia.mockResolvedValue(null);
});

async function armar(user) {
  await user.click(screen.getByRole('button', { name: 'Armar la PC' }));
  await waitFor(() => expect(fetchPcsBuilder).toHaveBeenCalledTimes(1));
}

function grupo(nombre) {
  return within(screen.getByRole('group', { name: nombre }));
}

describe('PcsPanel — Regenerar', () => {
  it('el primer armado no excluye nada', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    expect(llamada(0).excluir).toEqual([]);
  });

  it('Regenerar manda lo ya mostrado, para que el servidor ofrezca otro', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    fetchPcsBuilder.mockResolvedValue(respuesta({ picks: [pick('mother', 'B550M-2')] }));
    await user.click(screen.getByRole('button', { name: 'Regenerar' }));
    await waitFor(() => expect(fetchPcsBuilder).toHaveBeenCalledTimes(2));

    expect(llamada(1).excluir).toEqual(['https://test/B550M']);
  });

  it('Regenerar acumula a lo largo de varios clicks, entre slots', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [pick('mother', 'B550M'), pick('cpu', 'Ryzen 5')],
    }));
    await armar(user);

    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [pick('mother', 'B550M-2'), pick('cpu', 'Ryzen 7')],
    }));
    await user.click(screen.getByRole('button', { name: 'Regenerar' }));
    await waitFor(() => expect(fetchPcsBuilder).toHaveBeenCalledTimes(2));

    expect(llamada(1).excluir).toEqual(expect.arrayContaining([
      'https://test/B550M', 'https://test/Ryzen 5',
    ]));
  });

  it('Armar arranca de cero aunque ya se haya regenerado', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);
    await user.click(screen.getByRole('button', { name: 'Regenerar' }));
    await waitFor(() => expect(fetchPcsBuilder).toHaveBeenCalledTimes(2));

    await user.click(screen.getByRole('button', { name: 'Armar otra' }));
    await user.click(screen.getByRole('button', { name: 'Armar la PC' }));
    await waitFor(() => expect(fetchPcsBuilder).toHaveBeenCalledTimes(3));

    expect(llamada(2).excluir).toEqual([]);
  });

  it('cuando el servidor recicla el pool de UN slot, solo ese slot reinicia su historial', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [pick('mother', 'B550M'), pick('cpu', 'Ryzen 5')],
    }));
    await armar(user);

    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [pick('mother', 'B550M-2'), pick('cpu', 'Ryzen 5')],
    }));
    await user.click(screen.getByRole('button', { name: 'Regenerar' }));
    await waitFor(() => expect(fetchPcsBuilder).toHaveBeenCalledTimes(2));

    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [pick('mother', 'B550M-3'), pick('cpu', 'Ryzen 5')],
    }));
    await user.click(screen.getByRole('button', { name: 'Regenerar' }));
    await waitFor(() => expect(fetchPcsBuilder).toHaveBeenCalledTimes(3));

    expect(llamada(2).excluir).toEqual(expect.arrayContaining([
      'https://test/B550M', 'https://test/B550M-2', 'https://test/Ryzen 5',
    ]));
    expect(llamada(2).excluir).toHaveLength(3);
  });

  it('el historial de cada slot tiene tope, para que la URL no supere el límite del servidor', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    fetchPcsBuilder.mockResolvedValue(respuesta({ picks: [pick('mother', 'M0')] }));
    await armar(user);

    for (let i = 1; i <= 6; i++) {
      fetchPcsBuilder.mockResolvedValue(respuesta({ picks: [pick('mother', `M${i}`)] }));
      await user.click(screen.getByRole('button', { name: 'Regenerar' }));
      await waitFor(() => expect(fetchPcsBuilder).toHaveBeenCalledTimes(i + 1));
    }

    expect(llamada(6).excluir).toEqual([
      'https://test/M2', 'https://test/M3', 'https://test/M4', 'https://test/M5',
    ]);
  });
});

describe('PcsPanel — conGpu', () => {
  it('la etiqueta "Sumar placa" se manda como conGpu', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(screen.getByRole('button', { name: 'Sumar placa' }));
    await armar(user);

    expect(llamada(0).conGpu).toBe(true);
  });

  it('sin marcar, conGpu no se manda en true', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    expect(llamada(0).conGpu).toBe(false);
  });
});

describe('PcsPanel — placeholders y specs', () => {
  it('sinStock y sinCompatible muestran textos distintos', async () => {
    const user = userEvent.setup();
    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [pick('mother', 'B550M')],
      sinStock: ['cpu'],
      sinCompatible: ['gpu'],
    }));
    render(<PcsPanel />);
    await armar(user);

    expect(screen.getByText('Sin procesador')).toBeInTheDocument();
    expect(screen.getByText('Sin stock')).toBeInTheDocument();
    expect(screen.getByText('Sin placa de video')).toBeInTheDocument();
    expect(screen.getByText(/ninguna opción compatible con la mother elegida/i)).toBeInTheDocument();
  });

  it('la línea de specs omite los campos vacíos o en cero', async () => {
    const user = userEvent.setup();
    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [pick('mother', 'B550M', {
        specs: { socket: 'AM4', ddr: 'DDR4', formFactor: '', watts: 650, capacidadGb: 0, tipoMemoria: '' },
      })],
    }));
    render(<PcsPanel />);
    await armar(user);

    expect(screen.getByText(linea('AM4', 'DDR4'))).toBeInTheDocument();
  });

  it('el total muestra totalEstimado', async () => {
    const user = userEvent.setup();
    fetchPcsBuilder.mockResolvedValue(respuesta({ totalEstimado: 550000 }));
    render(<PcsPanel />);
    await armar(user);

    expect(screen.getByText('$550.000')).toBeInTheDocument();
  });
});

describe('PcsPanel — Guardar', () => {
  it('no muestra el botón sin onSavePc', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    expect(screen.queryByRole('button', { name: /Guardar/ })).not.toBeInTheDocument();
  });

  it('no muestra el botón sin picks', () => {
    render(<PcsPanel onSavePc={vi.fn()} />);

    expect(screen.queryByRole('button', { name: /Guardar/ })).not.toBeInTheDocument();
  });

  it('clickear Guardar llama a onSavePc una vez con picks, presupuesto, conGpu y total', async () => {
    const user = userEvent.setup();
    const onSavePc = vi.fn().mockResolvedValue({ ok: true, id: 1, nombre: 'PC', totalEstimado: 100000 });
    render(<PcsPanel onSavePc={onSavePc} />);
    await armar(user);

    await user.click(screen.getByRole('button', { name: /Guardar/ }));

    expect(onSavePc).toHaveBeenCalledTimes(1);
    expect(onSavePc).toHaveBeenCalledWith({
      nombre: `PC $${fmt(100000)}`,
      picks: respuesta().picks,
      presupuesto: 0,
      conGpu: false,
      gama: null,
      totalEstimado: 100000,
    });
  });

  it('el payload de Guardar lleva la gama elegida', async () => {
    const user = userEvent.setup();
    const onSavePc = vi.fn().mockResolvedValue({ ok: true });
    render(<PcsPanel onSavePc={onSavePc} />);
    await user.click(screen.getByRole('button', { name: 'Alta' }));
    await armar(user);

    await user.click(screen.getByRole('button', { name: /Guardar/ }));

    expect(onSavePc.mock.calls[0][0].gama).toBe('alta');
  });

  it('el botón se deshabilita mientras guarda', async () => {
    const user = userEvent.setup();
    let resolveSave;
    const onSavePc = vi.fn(() => new Promise(res => { resolveSave = res; }));
    render(<PcsPanel onSavePc={onSavePc} />);
    await armar(user);

    await user.click(screen.getByRole('button', { name: /Guardar/ }));

    expect(screen.getByRole('button', { name: /Guardando/ })).toBeDisabled();
    resolveSave({ ok: true });
  });
});

describe('PcsPanel — gama', () => {
  it('sin elegir gama, no se manda ninguna', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    for (const boton of grupo('Potencia').getAllByRole('button')) {
      expect(boton).toHaveAttribute('aria-pressed', 'false');
    }
    await armar(user);

    expect(llamada(0).gama).toBe('');
  });

  it('los chips son excluyentes y la gama elegida viaja como gama=', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(screen.getByRole('button', { name: 'Económica' }));
    await user.click(screen.getByRole('button', { name: 'Alta' }));
    await armar(user);

    expect(llamada(0).gama).toBe('alta');
    await user.click(screen.getByRole('button', { name: 'Armar otra' }));
    expect(screen.getByRole('button', { name: 'Alta' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByRole('button', { name: 'Económica' })).toHaveAttribute('aria-pressed', 'false');
  });

  it('Armar con una gama guarda la preferencia con presupuesto y conGpu', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(screen.getByRole('button', { name: 'Media' }));
    await user.click(screen.getByRole('button', { name: 'Sumar placa' }));
    await armar(user);

    expect(savePcPreferencia).toHaveBeenCalledTimes(1);
    expect(savePcPreferencia).toHaveBeenCalledWith({
      gama: 'media', presupuesto: null, conGpu: true,
      ddr: null, marcaCpu: null, marcaGpu: null, tipoAlmacenamiento: null,
      ramDual: false, wifi: false,
      tamanioGabinete: null, tipoCooler: null, capacidadMinimaGb: null, wattsMinimos: null,
    });
  });

  it('Generar sin gama no guarda preferencia (el PUT la exige)', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    expect(savePcPreferencia).not.toHaveBeenCalled();
  });

  it('la preferencia guardada precarga gama, presupuesto y conGpu — pero no arma sola', async () => {
    fetchPcPreferencia.mockResolvedValue({ gama: 'alta', presupuesto: 900000, conGpu: true });
    render(<PcsPanel />);

    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Alta' })).toHaveAttribute('aria-pressed', 'true')
    );
    expect(screen.getByRole('button', { name: 'Sumar placa' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByLabelText(/Presupuesto/)).toHaveValue('900.000');
    expect(fetchPcsBuilder).not.toHaveBeenCalled();
  });

  it('un presupuesto null en la preferencia deja el campo vacío', async () => {
    fetchPcPreferencia.mockResolvedValue({ gama: 'media', presupuesto: null, conGpu: false });
    render(<PcsPanel />);

    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Media' })).toHaveAttribute('aria-pressed', 'true')
    );
    expect(screen.getByLabelText(/Presupuesto/)).toHaveValue('');
  });

  it('si leer la preferencia falla, el panel sigue usable con los defaults', async () => {
    fetchPcPreferencia.mockRejectedValue(new Error('down'));
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    expect(llamada(0).gama).toBe('');
  });
});

describe('PcsPanel — mensajes por slot', () => {
  it('un slot vacío muestra el motivo que manda el servidor', async () => {
    const user = userEvent.setup();
    fetchPcsBuilder.mockResolvedValue(respuesta({
      sinStock: ['cooler'],
      sinCompatible: ['cpu'],
      mensajes: {
        cooler: 'no hay productos en la categoría Cooler',
        cpu: 'ningún CPU de gama alta compatible con el socket AM4',
      },
    }));
    render(<PcsPanel />);
    await armar(user);

    expect(screen.getByText('No hay productos en la categoría Cooler')).toBeInTheDocument();
    expect(screen.getByText('Ningún CPU de gama alta compatible con el socket AM4')).toBeInTheDocument();
    expect(screen.getByText('Sin cooler')).toBeInTheDocument();
  });

  it('sin motivo del servidor, sinCompatible cae al texto genérico', async () => {
    const user = userEvent.setup();
    fetchPcsBuilder.mockResolvedValue(respuesta({ sinCompatible: ['gpu'], mensajes: {} }));
    render(<PcsPanel />);
    await armar(user);

    expect(screen.getByText(/ninguna opción compatible con la mother elegida/i)).toBeInTheDocument();
  });
});

describe('PcsPanel — preferencias técnicas', () => {
  it('sin elegir nada, ninguno de los seis parámetros técnicos se manda', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    expect(llamada(0)).toMatchObject({
      ddr: '', marcaCpu: '', marcaGpu: '', tipoAlmacenamiento: '', ramDual: false, wifi: false,
    });
  });

  it('DDR5 + Intel + RAM dual + WiFi + M.2 NVMe se mandan como esos seis parámetros', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(grupo('Memoria').getByRole('button', { name: 'DDR5' }));
    await user.click(grupo('Procesador').getByRole('button', { name: 'Intel' }));
    await user.click(grupo('Disco').getByRole('button', { name: 'NVMe' }));
    await user.click(screen.getByRole('button', { name: 'Dos módulos' }));
    await user.click(screen.getByRole('button', { name: 'Con WiFi' }));
    await armar(user);

    expect(llamada(0)).toMatchObject({
      ddr: 'ddr5', marcaCpu: 'intel', marcaGpu: '', tipoAlmacenamiento: 'nvme', ramDual: true, wifi: true,
    });
  });

  it('sacar la placa resetea la marca elegida', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(grupo('Placa de video').getByRole('button', { name: 'NVIDIA' }));
    await user.click(grupo('Placa de video').getByRole('button', { name: 'NVIDIA' }));
    await user.click(grupo('Placa de video').getByRole('button', { name: 'Sumar placa' }));
    await armar(user);

    expect(llamada(0).conGpu).toBe(true);
    expect(llamada(0).marcaGpu).toBe('');
  });

  it('la preferencia guardada precarga los seis chips técnicos', async () => {
    fetchPcPreferencia.mockResolvedValue({
      gama: 'alta', presupuesto: 900000, conGpu: true,
      ddr: 'ddr5', marcaCpu: 'intel', marcaGpu: 'nvidia', tipoAlmacenamiento: 'nvme',
      ramDual: true, wifi: true,
    });
    render(<PcsPanel />);

    await waitFor(() =>
      expect(grupo('Memoria').getByRole('button', { name: 'DDR5' })).toHaveAttribute('aria-pressed', 'true')
    );
    expect(grupo('Procesador').getByRole('button', { name: 'Intel' })).toHaveAttribute('aria-pressed', 'true');
    expect(grupo('Placa de video').getByRole('button', { name: 'NVIDIA' })).toHaveAttribute('aria-pressed', 'true');
    expect(grupo('Disco').getByRole('button', { name: 'NVMe' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByRole('button', { name: 'Dos módulos' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByRole('button', { name: 'Con WiFi' })).toHaveAttribute('aria-pressed', 'true');
  });
});

describe('PcsPanel — resumenSpecs de los ejes profundos', () => {
  it('CPU Intel muestra marca y generación como "gen N"', async () => {
    const user = userEvent.setup();
    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [pick('cpu', 'Core i7 14700F', {
        specs: {
          socket: 'LGA1700', ddr: '', formFactor: '', watts: 0, capacidadGb: 0, tipoMemoria: '',
          marcaChip: 'INTEL', generacion: 14, tierChipset: 0, modulos: 0, wifi: false, tipoCooler: 'DESCONOCIDO',
        },
      })],
    }));
    render(<PcsPanel />);
    await armar(user);

    expect(screen.getByText(linea('LGA1700', 'gen 14'))).toBeInTheDocument();
  });

  it('CPU AMD muestra la generación como "serie N000"', async () => {
    const user = userEvent.setup();
    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [pick('cpu', 'Ryzen 5 9600', {
        specs: {
          socket: 'AM5', ddr: '', formFactor: '', watts: 0, capacidadGb: 0, tipoMemoria: '',
          marcaChip: 'AMD', generacion: 9, tierChipset: 0, modulos: 0, wifi: false, tipoCooler: 'DESCONOCIDO',
        },
      })],
    }));
    render(<PcsPanel />);
    await armar(user);

    expect(screen.getByText(linea('AM5', 'serie 9000'))).toBeInTheDocument();
  });

  it('Motherboard muestra el tier de chipset y wifi=true, sin generación', async () => {
    const user = userEvent.setup();
    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [pick('mother', 'B850M Pro A Wifi', {
        specs: {
          socket: 'AM5', ddr: 'DDR5', formFactor: '', watts: 0, capacidadGb: 0, tipoMemoria: '',
          marcaChip: 'AMD', generacion: 0, tierChipset: 2, modulos: 0, wifi: true, tipoCooler: 'DESCONOCIDO',
        },
      })],
    }));
    render(<PcsPanel />);
    await armar(user);

    expect(screen.getByText(linea('AM5', 'DDR5', 'WiFi'))).toBeInTheDocument();
  });

  it('RAM muestra los módulos y el cooler líquido como "Líquida"', async () => {
    const user = userEvent.setup();
    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [
        pick('ram', 'Team DDR5 32GB', {
          specs: {
            socket: '', ddr: 'DDR5', formFactor: '', watts: 0, capacidadGb: 0, tipoMemoria: '',
            marcaChip: '', generacion: 0, tierChipset: 0, modulos: 2, wifi: false, tipoCooler: 'DESCONOCIDO',
          },
        }),
        pick('cooler', 'Water Cooler 240mm', {
          specs: {
            socket: '', ddr: '', formFactor: '', watts: 0, capacidadGb: 0, tipoMemoria: '',
            marcaChip: '', generacion: 0, tierChipset: 0, modulos: 0, wifi: false, tipoCooler: 'LIQUIDO',
          },
        }),
      ],
    }));
    render(<PcsPanel />);
    await armar(user);

    expect(screen.getByText(linea('DDR5', '2 módulos'))).toBeInTheDocument();
    expect(screen.getByText(linea('Líquida'))).toBeInTheDocument();
  });

  it('cooler de aire muestra "aire", y abstención total no agrega nada a la línea', async () => {
    const user = userEvent.setup();
    fetchPcsBuilder.mockResolvedValue(respuesta({
      picks: [
        pick('cooler', 'Cooler Master Hyper 212', {
          specs: {
            socket: '', ddr: '', formFactor: '', watts: 0, capacidadGb: 0, tipoMemoria: '',
            marcaChip: '', generacion: 0, tierChipset: 0, modulos: 0, wifi: false, tipoCooler: 'AIRE',
          },
        }),
        pick('gpu', 'Placa de video genérica', {
          specs: {
            socket: '', ddr: '', formFactor: '', watts: 0, capacidadGb: 0, tipoMemoria: '',
            marcaChip: '', generacion: 0, tierChipset: 0, modulos: 0, wifi: false, tipoCooler: 'DESCONOCIDO',
          },
        }),
      ],
    }));
    render(<PcsPanel />);
    await armar(user);

    expect(screen.getByText(linea('Aire'))).toBeInTheDocument();
    expect(screen.getByText(linea())).toBeInTheDocument();
    expect(screen.queryByText(/gen \d|serie \d|Líquida ·|X\/Z/)).not.toBeInTheDocument();
  });
});

describe('PcsPanel — gráfico de rendimiento', () => {
  it('dibuja las referencias del armado bajo los picks', async () => {
    const user = userEvent.setup();
    fetchPcsBuilder.mockResolvedValue(respuesta({
      referencias: {
        cpu: {
          escala: 'gaming',
          pick: { modelo: 'ryzen-7-9800x3d', puntaje: 970 },
          mejorDeGama: { modelo: 'ryzen-7-9850x3d', puntaje: 1000, gama: 'ALTA' },
          mejorDelCatalogo: { modelo: 'ryzen-7-9850x3d', puntaje: 1000 },
        },
      },
    }));
    render(<PcsPanel />);
    await armar(user);

    const grafico = await screen.findByRole('region', { name: 'Rendimiento' });
    expect(within(grafico).getByRole('meter', { name: 'Procesador: Ryzen 7 9800X3D' })).toBeInTheDocument();
  });

  it('una respuesta sin referencias no dibuja el gráfico', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    expect(screen.queryByRole('region', { name: 'Rendimiento' })).not.toBeInTheDocument();
  });
});

describe('PcsPanel — modo de presupuesto', () => {
  it('por defecto no pide gastar todo', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await armar(user);

    expect(llamada(0).modo || '').toBe('');
    await user.click(screen.getByRole('button', { name: 'Armar otra' }));
    expect(grupo('Si sobra plata').getByRole('button', { name: 'Ahorrarla' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('elegir Gastar todo viaja como modo=gastar en Generar y en Regenerar', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(grupo('Si sobra plata').getByRole('button', { name: 'Mejorar la mother' }));
    await armar(user);
    expect(llamada(0).modo).toBe('gastar');

    await user.click(await screen.findByRole('button', { name: 'Regenerar' }));
    await waitFor(() => expect(fetchPcsBuilder).toHaveBeenCalledTimes(2));
    expect(llamada(1).modo).toBe('gastar');
  });

  it('se guarda en la preferencia como gastarTodo, no como modo', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(grupo('Si sobra plata').getByRole('button', { name: 'Mejorar la mother' }));
    await user.click(grupo('Potencia').getByRole('button', { name: 'Alta' }));
    await armar(user);

    expect(savePcPreferencia).toHaveBeenCalled();
    expect(savePcPreferencia.mock.calls[0][0]).not.toHaveProperty('modo');
  });
});

describe('PcsPanel — Gastar todo persistido', () => {
  it('guardar la preferencia manda gastarTodo sólo si se eligió Gastar todo', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(grupo('Si sobra plata').getByRole('button', { name: 'Mejorar la mother' }));
    await user.click(grupo('Potencia').getByRole('button', { name: 'Alta' }));
    await armar(user);

    expect(savePcPreferencia.mock.calls[0][0].gastarTodo).toBe(true);
  });

  it('con Ahorrar el payload no trae la clave gastarTodo', async () => {
    const user = userEvent.setup();
    render(<PcsPanel />);
    await user.click(grupo('Potencia').getByRole('button', { name: 'Alta' }));
    await armar(user);

    expect(savePcPreferencia.mock.calls[0][0]).not.toHaveProperty('gastarTodo');
  });

  it('una preferencia con gastarTodo restaura el chip Gastar todo', async () => {
    fetchPcPreferencia.mockResolvedValue({ gama: 'alta', presupuesto: 900000, conGpu: false, gastarTodo: true });
    render(<PcsPanel />);

    await waitFor(() =>
      expect(grupo('Si sobra plata').getByRole('button', { name: 'Mejorar la mother' })).toHaveAttribute('aria-pressed', 'true')
    );
  });

  it('una preferencia sin gastarTodo deja Ahorrar', async () => {
    fetchPcPreferencia.mockResolvedValue({ gama: 'alta', presupuesto: 900000, conGpu: false });
    render(<PcsPanel />);

    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Alta' })).toHaveAttribute('aria-pressed', 'true')
    );
    expect(grupo('Si sobra plata').getByRole('button', { name: 'Ahorrarla' })).toHaveAttribute('aria-pressed', 'true');
  });
});
