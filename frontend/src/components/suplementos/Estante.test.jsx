import { render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { presentacion } from '../../lib/suplementos';
import Estante from './Estante';

const elegido = tipo => ({ tipo, pastel: '#CDE8D6', ...presentacion(tipo) });
const DOS = [elegido('Creatina'), elegido('Maple / Sirope')];
const envases = contenedor => [...contenedor.querySelectorAll('[data-envase]')].map(e => e.dataset.envase);

afterEach(() => vi.restoreAllMocks());

describe('Estante', () => {
  it('dibuja un envase por elegido, en orden, y uno vacío decorativo', () => {
    const { container } = render(<Estante elegidos={DOS} escritorio onQuitar={() => {}} />);

    expect(envases(container)).toEqual(['doypack', 'botella', 'vacio']);
    expect(container.querySelectorAll('svg:not([aria-hidden="true"])')).toHaveLength(0);
    expect(screen.getByText('Sumá otro').closest('li')).toHaveAttribute('aria-hidden', 'true');
    expect(screen.getByRole('button', { name: 'Quitar Maple y siropes' })).toBeInTheDocument();
  });

  it('en mobile usa el nombre corto y no ofrece Quitar', () => {
    render(<Estante elegidos={DOS} escritorio={false} onQuitar={() => {}} />);

    expect(within(screen.getByRole('list', { name: 'Elegidos' })).getByText('Maple')).toBeInTheDocument();
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  it('al sumar uno desplaza sólo la tira, sin scrollIntoView', () => {
    const scrollIntoView = vi.fn();
    Element.prototype.scrollIntoView = scrollIntoView;
    const { rerender } = render(<Estante elegidos={DOS} escritorio={false} onQuitar={() => {}} />);
    const tira = screen.getByTestId('estante');
    vi.spyOn(HTMLElement.prototype, 'getBoundingClientRect').mockImplementation(function () {
      return this === tira ? { left: 0, right: 390 } : { left: 400, right: 490 };
    });

    rerender(<Estante elegidos={[...DOS, elegido('Zinc')]} escritorio={false} onQuitar={() => {}} />);

    expect(tira.scrollLeft).toBe(100);
    expect(scrollIntoView).not.toHaveBeenCalled();
    delete Element.prototype.scrollIntoView;
  });
});
