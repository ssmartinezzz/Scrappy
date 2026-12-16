import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';

import IndicadorIndices from './IndicadorIndices';

const IPC = {
  indice: 'IPC', ultimoValor: 12936.0626, ultimaFecha: '2026-11-30', variacionMensual: 1.4999996900718358,
  variacionInteranual: 31.864990067564356, variacion3m: 5.7039265648240045, confianza: 'observado',
  ultimos: [
    ['2025-11-30', 9810.0812], ['2025-12-31', 10084.7635], ['2026-01-31', 10377.2216], ['2026-02-28', 10678.161],
    ['2026-03-31', 11041.2185], ['2026-04-30', 11328.2902], ['2026-05-31', 11566.1843], ['2026-06-30', 11785.9418],
    ['2026-07-31', 12033.4466], ['2026-08-31', 12238.0152], ['2026-09-30', 12470.5374], ['2026-10-31', 12744.8893],
    ['2026-11-30', 12936.0626],
  ].map(([fecha, valor]) => ({ fecha, valor })),
};

const USD = {
  indice: 'USD_OFICIAL', ultimoValor: 1650, ultimaFecha: '2026-12-16', variacionMensual: 4.761904761904762,
  variacionInteranual: 11.486486486486488, variacion3m: 7.491856677524431, confianza: 'observado',
  ultimos: [1645, 1645, 1645, 1645, 1645, 1650, 1650, 1655, 1655, 1655, 1655, 1655, 1650]
    .map((valor, i) => ({ fecha: `2026-12-${String(i + 4).padStart(2, '0')}`, valor })),
};

const NOMBRE_COMPLETO = 'Inflación de noviembre 1,5%, dólar oficial $1.650, subió 4,8% en un mes. Ver detalle';

afterEach(() => {
  delete window.matchMedia;
});

function mostrarComoCelular() {
  window.matchMedia = vi.fn(() => ({ matches: false, addEventListener: vi.fn(), removeEventListener: vi.fn() }));
}

describe('IndicadorIndices', () => {
  it('shows the observed inflation and the dollar with a name that says it in words', () => {
    render(<IndicadorIndices indices={{ ipc: IPC, usd: USD }} />);

    const boton = screen.getByRole('button', { name: NOMBRE_COMPLETO });
    expect(within(boton).getByText('1,5%')).toBeInTheDocument();
    expect(within(boton).getByText('Inflación nov')).toBeInTheDocument();
    expect(within(boton).getByText('$1.650')).toBeInTheDocument();
    expect(within(boton).getByText('Dólar +4,8%')).toBeInTheDocument();
    expect(boton).not.toHaveClass('idx-estimado');
  });

  it('marks an estimated inflation with the approximation sign, the estimate month and a dashed border', () => {
    render(<IndicadorIndices indices={{ ipc: { ...IPC, confianza: 'extrapolado', variacionMensual: 1.6, ultimaFecha: '2026-12-31' }, usd: USD }} />);

    const boton = screen.getByRole('button', { name: /Inflación estimada de diciembre 1,6%/ });
    expect(within(boton).getByText('≈ 1,6%')).toBeInTheDocument();
    expect(within(boton).getByText('Estimada dic')).toBeInTheDocument();
    expect(boton).toHaveClass('idx-estimado');
  });

  it('keeps only the dollar when there is no inflation', () => {
    render(<IndicadorIndices indices={{ ipc: { ...IPC, confianza: 'sin_datos' }, usd: USD }} />);

    const boton = screen.getByRole('button', { name: 'Dólar oficial $1.650, subió 4,8% en un mes. Ver detalle' });
    expect(boton).toHaveClass('idx-solo-usd');
    expect(within(boton).queryByText(/Inflación/)).toBeNull();
  });

  it('keeps only the inflation when there is no dollar', () => {
    render(<IndicadorIndices indices={{ ipc: IPC, usd: null }} />);

    const boton = screen.getByRole('button', { name: 'Inflación de noviembre 1,5%. Ver detalle' });
    expect(boton).toHaveClass('idx-solo-ipc');
    expect(within(boton).queryByText(/Dólar/)).toBeNull();
  });

  it('draws nothing when there is no data at all, and a same-size placeholder while loading', () => {
    const vacio = render(<IndicadorIndices indices={{ ipc: { confianza: 'sin_datos' }, usd: { confianza: 'sin_datos' } }} />);
    expect(vacio.container).toBeEmptyDOMElement();
    vacio.unmount();

    const fallo = render(<IndicadorIndices indices={null} />);
    expect(fallo.container).toBeEmptyDOMElement();
    fallo.unmount();

    const cargando = render(<IndicadorIndices indices={undefined} />);
    expect(cargando.container.querySelector('.idx-esqueleto')).toHaveAttribute('aria-hidden', 'true');
    expect(screen.queryByRole('button')).toBeNull();
  });

  it('opens a dialog with the year-over-year cost, the bars and the dollar, and Escape closes it returning focus', async () => {
    const user = userEvent.setup();
    render(<IndicadorIndices indices={{ ipc: IPC, usd: USD }} />);
    const boton = screen.getByRole('button', { name: NOMBRE_COMPLETO });

    await user.click(boton);

    const panel = await screen.findByRole('dialog', { name: 'Lo que hace un año costaba $100.000 hoy cuesta $131.865' });
    expect(panel).toHaveAccessibleDescription('Es la inflación acumulada de los últimos 12 meses.');
    expect(within(panel).getByText('en noviembre, la más baja en 12 meses')).toBeInTheDocument();
    expect(within(panel).getByText('En 3 meses +5,7%')).toBeInTheDocument();
    expect(within(panel).getByText('En un año +31,9%')).toBeInTheDocument();
    expect(within(panel).getByText('subió 4,8% en un mes')).toBeInTheDocument();
    expect(within(panel).getByText('$1.645 el 4 dic')).toBeInTheDocument();
    expect(within(panel).getByText('Inflación observada de noviembre. Dólar del 16/12.')).toBeInTheDocument();

    await user.keyboard('{Escape}');

    expect(screen.queryByRole('dialog')).toBeNull();
    expect(boton).toHaveFocus();
  });

  it('titles the panel without a year-over-year figure and says estimated when it is', async () => {
    const user = userEvent.setup();
    const estimada = { ...IPC, confianza: 'extrapolado', variacionInteranual: null, ultimaFecha: '2026-12-31' };
    render(<IndicadorIndices indices={{ ipc: estimada, usd: USD }} />);

    await user.click(screen.getByRole('button'));

    const panel = await screen.findByRole('dialog', { name: 'Inflación y dólar' });
    expect(within(panel).getByText(/Inflación estimada de diciembre\./)).toBeInTheDocument();
    expect(panel).not.toHaveAccessibleDescription();
  });

  it('lets the arrow keys walk the twelve bars with one tab stop, each named by month and value', async () => {
    const user = userEvent.setup();
    render(<IndicadorIndices indices={{ ipc: IPC, usd: USD }} />);
    await user.click(screen.getByRole('button', { name: NOMBRE_COMPLETO }));
    const barras = within(await screen.findByRole('group', { name: /Inflación mensual/ })).getAllByRole('button');

    expect(barras).toHaveLength(12);
    expect(barras.filter(b => b.tabIndex === 0)).toHaveLength(1);
    expect(barras[2]).toHaveAccessibleName('febrero de 2026: 2,9%');
    expect(barras[3]).toHaveAccessibleName('marzo de 2026: 3,4%');

    barras[11].focus();
    await user.keyboard('{ArrowLeft}');
    expect(barras[10]).toHaveFocus();
    await user.keyboard('{Home}');
    expect(barras[0]).toHaveFocus();
    await user.keyboard('{End}');
    expect(barras[11]).toHaveFocus();
    await user.keyboard('{ArrowRight}');
    expect(barras[11]).toHaveFocus();
  });

  it('shows the value of the bar under the pointer and of the maximum otherwise', async () => {
    const user = userEvent.setup();
    render(<IndicadorIndices indices={{ ipc: IPC, usd: USD }} />);
    await user.click(screen.getByRole('button', { name: NOMBRE_COMPLETO }));
    const grupo = await screen.findByRole('group', { name: /Inflación mensual/ });

    expect(within(grupo).getByText('3,4%')).toBeInTheDocument();
    await user.hover(within(grupo).getAllByRole('button')[1]);
    expect(within(grupo).queryByText('3,4%')).toBeNull();
    expect(within(grupo).getByText('2,9%')).toBeInTheDocument();
  });

  it('opens as a modal bottom sheet with a grab handle on a phone', async () => {
    mostrarComoCelular();
    const user = userEvent.setup();
    render(<IndicadorIndices indices={{ ipc: IPC, usd: USD }} />);

    await user.click(screen.getByRole('button', { name: NOMBRE_COMPLETO }));

    const hoja = await screen.findByRole('dialog');
    expect(hoja).toHaveAttribute('data-modo', 'hoja');
    expect(hoja.querySelector('.idx-asa')).not.toBeNull();
    await user.keyboard('{Escape}');
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('opens a non-modal popover on a wide screen', async () => {
    const user = userEvent.setup();
    render(<IndicadorIndices indices={{ ipc: IPC, usd: USD }} />);

    await user.click(screen.getByRole('button', { name: NOMBRE_COMPLETO }));

    expect(await screen.findByRole('dialog')).toHaveAttribute('data-modo', 'popover');
    expect(document.querySelector('.idx-fondo')).toBeNull();
  });
});
