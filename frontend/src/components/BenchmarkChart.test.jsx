import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import BenchmarkChart, { nombreModelo } from '@/components/BenchmarkChart';

const cpuGaming = {
  escala: 'gaming',
  pick: { modelo: 'ryzen-5-7600x', puntaje: 673 },
  mejorDeGama: { modelo: 'ryzen-5-7600x3d', puntaje: 806, gama: 'MEDIA' },
  mejorDelCatalogo: { modelo: 'ryzen-7-9850x3d', puntaje: 1000 },
};

describe('nombreModelo', () => {
  it.each([
    ['ryzen-7-9850x3d', 'Ryzen 7 9850X3D'],
    ['ryzen-5-pro-5650g', 'Ryzen 5 PRO 5650G'],
    ['core-i7-14700k', 'Core i7-14700K'],
    ['core-ultra-7-270k', 'Core Ultra 7 270K'],
    ['rtx-5070-ti', 'RTX 5070 Ti'],
    ['rx-9070-xt', 'RX 9070 XT'],
    ['arc-b580', 'Arc B580'],
  ])('%s → %s', (clave, nombre) => {
    expect(nombreModelo(clave)).toBe(nombre);
  });
});

describe('BenchmarkChart', () => {
  it('compara el pick con el mejor del catálogo en una sola barra', () => {
    render(<BenchmarkChart referencias={{ cpu: cpuGaming }} />);

    const barra = screen.getByRole('meter', { name: 'Procesador: Ryzen 5 7600X' });
    expect(barra).toHaveAttribute('aria-valuenow', '673');
    expect(barra).toHaveAttribute('aria-valuemax', '1000');
    expect(screen.getByText('673 / 1000')).toBeInTheDocument();
    expect(screen.getAllByRole('meter')).toHaveLength(1);
  });

  it('un pick sin benchmark lo dice, sin barra', () => {
    const sinPuntaje = { ...cpuGaming, pick: { modelo: 'ryzen-5-4500', puntaje: 0 } };
    render(<BenchmarkChart referencias={{ cpu: sinPuntaje }} />);

    expect(screen.getByText('Sin benchmark')).toBeInTheDocument();
    expect(screen.queryByRole('meter')).not.toBeInTheDocument();
  });

  it('sin mejor del catálogo el máximo es el propio pick', () => {
    render(<BenchmarkChart referencias={{ gpu: {
      escala: 'gpu', pick: { modelo: 'rtx-5070', puntaje: 600 }, mejorDeGama: null, mejorDelCatalogo: null,
    } }} />);

    expect(screen.getByRole('meter', { name: 'Placa de video: RTX 5070' })).toHaveAttribute('aria-valuemax', '600');
    expect(screen.getByText('600 / 600')).toBeInTheDocument();
  });

  it('el máximo nunca queda debajo del pick', () => {
    const pasado = { ...cpuGaming, pick: { modelo: 'ryzen-7-9950x3d', puntaje: 1100 } };
    render(<BenchmarkChart referencias={{ cpu: pasado }} />);

    expect(screen.getByText('1100 / 1100')).toBeInTheDocument();
  });

  it('la escala no se muestra', () => {
    render(<BenchmarkChart referencias={{ cpu: { ...cpuGaming, escala: 'blender' } }} />);

    expect(screen.queryByText(/blender|gaming/i)).not.toBeInTheDocument();
  });

  it('sin referencias no renderiza nada', () => {
    const { container } = render(<BenchmarkChart referencias={{}} />);
    expect(container).toBeEmptyDOMElement();
  });
});
