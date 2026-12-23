import { render } from '@testing-library/react';
import { useRef } from 'react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { useReordenar } from './useReordenar';

afterEach(() => {
  delete Element.prototype.animate;
  vi.restoreAllMocks();
});

function Filas({ claves, opciones }) {
  const raiz = useRef(null);
  useReordenar(raiz, opciones);
  return <ul ref={raiz}>{claves.map(c => <li key={c} data-clave={c}>{c}</li>)}</ul>;
}

describe('useReordenar', () => {
  it.each([
    ['por defecto', { ejeX: true }, 320],
    ['pedida', { ejeX: true, duracion: 220 }, 220],
  ])('desliza con la duración %s', (_caso, opciones, duration) => {
    vi.spyOn(HTMLElement.prototype, 'offsetLeft', 'get').mockImplementation(function () {
      return [...this.parentNode.children].indexOf(this) * 100;
    });
    Element.prototype.animate = vi.fn();
    const { rerender } = render(<Filas claves={['a', 'b']} opciones={opciones} />);

    rerender(<Filas claves={['b']} opciones={opciones} />);

    expect(Element.prototype.animate).toHaveBeenCalledWith(
      [{ transform: 'translate(100px, 0px)' }, { transform: 'none' }], expect.objectContaining({ duration }),
    );
  });
});
