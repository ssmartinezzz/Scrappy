import { act, renderHook } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { useSalidaDiferida } from './useSalidaDiferida';

const A = { id: 'a' };
const B = { id: 'b' };

describe('useSalidaDiferida', () => {
  it('retiene el valor al quedar vacío hasta que se termina la salida', () => {
    const { result, rerender } = renderHook(({ v }) => useSalidaDiferida(v), { initialProps: { v: A } });
    expect(result.current).toMatchObject({ valor: A, saliendo: false, aperturas: 1 });

    rerender({ v: null });
    expect(result.current).toMatchObject({ valor: A, saliendo: true });

    act(() => result.current.terminar());
    expect(result.current).toMatchObject({ valor: null, saliendo: false });
  });

  it('abrir otro valor durante la salida cancela la salida y cuenta una apertura nueva', () => {
    const { result, rerender } = renderHook(({ v }) => useSalidaDiferida(v), { initialProps: { v: A } });
    rerender({ v: null });
    rerender({ v: B });
    expect(result.current).toMatchObject({ valor: B, saliendo: false, aperturas: 2 });
  });

  it('reabrir el mismo valor durante la salida también cuenta una apertura nueva', () => {
    const { result, rerender } = renderHook(({ v }) => useSalidaDiferida(v), { initialProps: { v: A } });
    rerender({ v: null });
    rerender({ v: A });
    expect(result.current).toMatchObject({ valor: A, saliendo: false, aperturas: 2 });
  });

  it('terminar dos veces no rompe nada', () => {
    const { result, rerender } = renderHook(({ v }) => useSalidaDiferida(v), { initialProps: { v: A } });
    rerender({ v: null });
    act(() => { result.current.terminar(); result.current.terminar(); });
    expect(result.current.valor).toBeNull();
  });
});
