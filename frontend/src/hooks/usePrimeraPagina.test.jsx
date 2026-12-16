import { renderHook } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { usePrimeraPagina } from './usePrimeraPagina';

const items = (...ids) => ids.map(id => ({ id }));
const clave = x => x.id;

describe('usePrimeraPagina', () => {
  it('la primera tanda que llega sobre una lista vacía es la primera página', () => {
    const { result, rerender } = renderHook(({ lista }) => usePrimeraPagina(lista, clave), { initialProps: { lista: [] } });
    rerender({ lista: items(1, 2, 3) });
    expect([...result.current.claves]).toEqual([1, 2, 3]);
    expect(result.current.gen).toBe(1);
  });

  it('lo que se agrega después no entra en la primera página ni cambia la generación', () => {
    const { result, rerender } = renderHook(({ lista }) => usePrimeraPagina(lista, clave), { initialProps: { lista: [] } });
    rerender({ lista: items(1, 2) });
    rerender({ lista: items(1, 2, 3, 4) });
    expect(result.current.claves.has(3)).toBe(false);
    expect(result.current.gen).toBe(1);
  });

  it('vaciar y volver a llenar abre una generación nueva', () => {
    const { result, rerender } = renderHook(({ lista }) => usePrimeraPagina(lista, clave), { initialProps: { lista: [] } });
    rerender({ lista: items(1, 2) });
    rerender({ lista: [] });
    rerender({ lista: items(7, 8) });
    expect(result.current.gen).toBe(2);
    expect([...result.current.claves]).toEqual([7, 8]);
  });

  it('una lista que ya estaba cargada al montar no se anima', () => {
    const { result } = renderHook(() => usePrimeraPagina(items(1, 2, 3), clave));
    expect(result.current.claves.size).toBe(0);
  });
});
