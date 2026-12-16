import { act, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { useRetraso } from './useRetraso';

describe('useRetraso', () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it('no se activa hasta que pasa el retraso', () => {
    const { result } = renderHook(() => useRetraso(true, 300));
    expect(result.current).toBe(false);
    act(() => { vi.advanceTimersByTime(299); });
    expect(result.current).toBe(false);
    act(() => { vi.advanceTimersByTime(1); });
    expect(result.current).toBe(true);
  });

  it('una respuesta rápida nunca lo activa', () => {
    const { result, rerender } = renderHook(({ activo }) => useRetraso(activo, 300), { initialProps: { activo: true } });
    act(() => { vi.advanceTimersByTime(100); });
    rerender({ activo: false });
    act(() => { vi.advanceTimersByTime(1000); });
    expect(result.current).toBe(false);
  });

  it('se apaga en el mismo render en que deja de estar activo', () => {
    const { result, rerender } = renderHook(({ activo }) => useRetraso(activo, 300), { initialProps: { activo: true } });
    act(() => { vi.advanceTimersByTime(300); });
    expect(result.current).toBe(true);
    rerender({ activo: false });
    expect(result.current).toBe(false);
  });
});
