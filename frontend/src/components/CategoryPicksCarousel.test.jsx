import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import CategoryPicksCarousel from './CategoryPicksCarousel';

const PASO = 300;
const ANCHO = 284;
const VISTA = 1300;
const items = Array.from({ length: 13 }, (_, i) => ({ key: `r${i}` }));

function definir(nombre, get) {
  const previo = Object.getOwnPropertyDescriptor(HTMLElement.prototype, nombre);
  Object.defineProperty(HTMLElement.prototype, nombre, { configurable: true, get });
  return () => {
    if (previo) Object.defineProperty(HTMLElement.prototype, nombre, previo);
    else delete HTMLElement.prototype[nombre];
  };
}

let restaurar;
beforeEach(() => {
  window.matchMedia = vi.fn().mockReturnValue({ matches: true, addEventListener: vi.fn(), removeEventListener: vi.fn() });
  restaurar = [
    definir('offsetWidth', () => ANCHO),
    definir('offsetLeft', function lugar() { return this.parentElement ? [...this.parentElement.children].indexOf(this) * PASO : 0; }),
    definir('clientWidth', () => VISTA),
    definir('scrollWidth', () => items.length * PASO),
  ];
});
afterEach(() => restaurar.forEach(r => r()));

const montar = props => render(
  <CategoryPicksCarousel title="Rubros" items={items} renderItem={i => <button type="button">{i.key}</button>} {...props} />);
const flecha = name => screen.getByRole('button', { name });

describe('CategoryPicksCarousel', () => {
  it('says which cards are visible and advances by that many', async () => {
    const user = userEvent.setup();
    montar();
    expect(screen.getByRole('status')).toHaveTextContent('1 a 4 de 13');
    expect(flecha('Anterior')).toBeDisabled();

    await user.click(flecha('Siguiente'));
    expect(screen.getByRole('status')).toHaveTextContent('5 a 8 de 13');
    await user.click(flecha('Anterior'));
    expect(screen.getByRole('status')).toHaveTextContent('1 a 4 de 13');
  });

  it('moves with the arrow keys while a card has focus', async () => {
    const user = userEvent.setup();
    montar();
    await user.tab();
    expect(screen.getByRole('button', { name: 'r0' })).toHaveFocus();
    await user.keyboard('{ArrowRight}');
    expect(screen.getByRole('status')).toHaveTextContent('5 a 8 de 13');
    await user.keyboard('{ArrowLeft}{ArrowLeft}');
    expect(screen.getByRole('status')).toHaveTextContent('1 a 4 de 13');
  });

  it('ends on the last card and disables the next arrow', async () => {
    const user = userEvent.setup();
    montar();
    for (let i = 0; i < 3; i += 1) await user.click(flecha('Siguiente'));
    expect(screen.getByRole('status')).toHaveTextContent('10 a 13 de 13');
    expect(flecha('Siguiente')).toBeDisabled();
  });

  it('counts against the real total, not the loaded cards', () => {
    montar({ total: 1300 });
    expect(screen.getByRole('status')).toHaveTextContent('1 a 4 de 1.300');
  });

  it('follows a native scroll and remembers it for the next mount', () => {
    const posicion = { current: 0 };
    const { unmount } = montar({ posicion });
    const vista = screen.getByRole('region', { name: 'Rubros' });
    act(() => { vista.scrollLeft = 600; vista.dispatchEvent(new Event('scroll', { bubbles: true })); });
    expect(screen.getByRole('status')).toHaveTextContent('3 a 6 de 13');

    unmount();
    montar({ posicion });
    expect(screen.getByRole('status')).toHaveTextContent('3 a 6 de 13');
  });
});
