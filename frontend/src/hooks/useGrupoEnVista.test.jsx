import { useRef } from 'react';
import { render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { useGrupoEnVista } from '@/hooks/useGrupoEnVista';

function Lista({ fijo }) {
  const contenedor = useRef(null);
  const cabecera = useRef(null);
  useGrupoEnVista(contenedor, cabecera, ['Proteína'], fijo);
  return <div data-testid="contenedor" ref={contenedor}><div ref={cabecera} /></div>;
}

const altoFijo = () => screen.getByTestId('contenedor').style.getPropertyValue('--alto-fijo');

afterEach(() => vi.restoreAllMocks());

describe('useGrupoEnVista', () => {
  it('publica el alto de la cabecera fija y lo anula cuando deja de estar fija', () => {
    vi.spyOn(HTMLElement.prototype, 'getBoundingClientRect').mockReturnValue({ top: 0, height: 254 });
    const { rerender } = render(<Lista fijo />);
    expect(altoFijo()).toBe('254px');

    rerender(<Lista fijo={false} />);
    expect(altoFijo()).toBe('0px');
  });
});
