import { useRef } from 'react';
import { fireEvent, render } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { useArrastreCierre } from './useArrastreCierre';

function Hoja({ onClose, scrollTop = 0 }) {
  const panelRef = useRef(null);
  const zonaRef = useRef(null);
  const scrollRef = useRef(null);
  useArrastreCierre({ zonaRef, panelRef, scrollRef, onClose });
  return (
    <div data-testid="panel" ref={panelRef}>
      <div data-testid="scroll" ref={el => { scrollRef.current = el; if (el) el.scrollTop = scrollTop; }}>
        <div data-testid="zona" ref={zonaRef} />
      </div>
    </div>
  );
}

function tocar(el, tipo, y) {
  const evento = new Event(tipo, { bubbles: true, cancelable: true });
  evento.touches = y === undefined ? [] : [{ clientY: y }];
  el.dispatchEvent(evento);
  return evento;
}

function reloj() {
  const estado = { ahora: 0 };
  vi.spyOn(performance, 'now').mockImplementation(() => estado.ahora);
  return estado;
}

function montar(props) {
  const onClose = vi.fn();
  const vista = render(<Hoja onClose={onClose} {...props} />);
  const panel = vista.getByTestId('panel');
  panel.getBoundingClientRect = () => ({ height: 800 });
  return { onClose, panel, zona: vista.getByTestId('zona') };
}

afterEach(() => vi.restoreAllMocks());

describe('useArrastreCierre', () => {
  it('arrastrar hacia abajo desde el tope mueve la hoja y cancela el scroll nativo', () => {
    const { panel, zona } = montar();
    tocar(zona, 'touchstart', 100);
    const movimiento = tocar(zona, 'touchmove', 160);
    expect(movimiento.defaultPrevented).toBe(true);
    expect(panel.style.transform).toBe('translateY(60px)');
  });

  it('un gesto hacia arriba no se intercepta, así el contenido scrollea', () => {
    const { panel, zona } = montar();
    tocar(zona, 'touchstart', 300);
    const movimiento = tocar(zona, 'touchmove', 250);
    expect(movimiento.defaultPrevented).toBe(false);
    expect(panel.style.transform).toBe('');
    tocar(zona, 'touchmove', 400);
    expect(panel.style.transform).toBe('');
  });

  it('con el contenido ya scrolleado el gesto hacia abajo es del scroll', () => {
    const { panel, zona } = montar({ scrollTop: 40 });
    tocar(zona, 'touchstart', 100);
    const movimiento = tocar(zona, 'touchmove', 200);
    expect(movimiento.defaultPrevented).toBe(false);
    expect(panel.style.transform).toBe('');
  });

  it('pasado el 25 por ciento cierra continuando desde la posición del dedo', () => {
    const { onClose, panel, zona } = montar();
    tocar(zona, 'touchstart', 0);
    tocar(zona, 'touchmove', 250);
    tocar(zona, 'touchend');
    expect(onClose).toHaveBeenCalledTimes(1);
    expect(panel.style.getPropertyValue('--arrastre')).toBe('250px');
    expect(panel.style.transform).toBe('translateY(250px)');
  });

  it('un tirón rápido corto también cierra', () => {
    const tiempo = reloj();
    const { onClose, zona } = montar();
    tocar(zona, 'touchstart', 0);
    tiempo.ahora = 20;
    tocar(zona, 'touchmove', 40);
    tocar(zona, 'touchend');
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('un arrastre corto y lento vuelve a su lugar con transición sin cerrar', () => {
    const tiempo = reloj();
    const { onClose, panel, zona } = montar();
    tocar(zona, 'touchstart', 0);
    tiempo.ahora = 5000;
    tocar(zona, 'touchmove', 40);
    tocar(zona, 'touchend');
    expect(onClose).not.toHaveBeenCalled();
    expect(panel.style.transform).toBe('translateY(0)');
    expect(panel.style.transition).toContain('transform');
    fireEvent.transitionEnd(panel);
    expect(panel.style.transform).toBe('');
  });

  it('un gesto cancelado vuelve a su lugar sin cerrar', () => {
    const { onClose, panel, zona } = montar();
    tocar(zona, 'touchstart', 0);
    tocar(zona, 'touchmove', 400);
    tocar(zona, 'touchcancel');
    expect(onClose).not.toHaveBeenCalled();
    expect(panel.style.transform).toBe('translateY(0)');
  });

  it('en escritorio no hay arrastre', () => {
    window.matchMedia = vi.fn().mockReturnValue({ matches: true });
    const { panel, zona } = montar();
    tocar(zona, 'touchstart', 0);
    const movimiento = tocar(zona, 'touchmove', 300);
    expect(movimiento.defaultPrevented).toBe(false);
    expect(panel.style.transform).toBe('');
    delete window.matchMedia;
  });
});
