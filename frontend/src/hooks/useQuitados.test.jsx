import { act, renderHook } from '@testing-library/react';
import { useState } from 'react';
import { describe, expect, it, vi } from 'vitest';

import { logout } from '../lib/authSession';
import { useQuitados } from './useQuitados';

const crear = (...claves) => claves.map((clave, indice) => ({ clave, indice }));

function montar(borrar, iniciales = crear('a', 'b', 'c')) {
  return renderHook(() => {
    const [entradas, setEntradas] = useState(iniciales);
    const quitados = useQuitados({
      entradas,
      borrar,
      sacar: e => setEntradas(lista => lista.filter(x => x.clave !== e.clave)),
      devolver: e => setEntradas(lista => lista.toSpliced(e.indice, 0, e)),
    });
    return { entradas, setEntradas, quitados };
  });
}

const claves = lista => lista.map(e => e.clave).join('');

function quitar(result, clave) {
  act(() => {
    const { entradas, quitados } = result.current;
    const indice = entradas.findIndex(e => e.clave === clave);
    quitados.quitar({ ...entradas[indice], indice });
  });
}

describe('useQuitados', () => {
  it('saca la entrada al instante y no llama al servidor hasta confirmar', async () => {
    const borrar = vi.fn().mockResolvedValue(true);
    const { result } = montar(borrar);

    quitar(result, 'b');
    expect(claves(result.current.entradas)).toBe('ac');
    expect(borrar).not.toHaveBeenCalled();

    await act(async () => result.current.quitados.confirmar());
    expect(borrar).toHaveBeenCalledOnce();
    expect(result.current.quitados.pendientes).toEqual([]);
    expect(result.current.quitados.fallidos).toEqual([]);
  });

  it('deshacer devuelve varias a su lugar original sin llamar al servidor', () => {
    const borrar = vi.fn();
    const { result } = montar(borrar);

    quitar(result, 'a');
    quitar(result, 'c');
    quitar(result, 'b');
    expect(claves(result.current.entradas)).toBe('');

    act(() => { result.current.quitados.deshacer(); });
    expect(claves(result.current.entradas)).toBe('abc');
    expect(borrar).not.toHaveBeenCalled();
  });

  it.each([
    ['responde que no', () => Promise.resolve(false)],
    ['no responde', () => Promise.reject(new TypeError('Failed to fetch'))],
  ])('si el servidor %s, vuelve sólo la que falló y reintentar la borra', async (_caso, falla) => {
    const borrar = vi.fn(e => (e.clave === 'b' ? falla() : Promise.resolve(true)));
    const { result } = montar(borrar);
    quitar(result, 'a');
    quitar(result, 'b');

    await act(async () => result.current.quitados.confirmar());
    expect(claves(result.current.entradas)).toBe('bc');
    expect(claves(result.current.quitados.fallidos)).toBe('b');

    borrar.mockResolvedValue(true);
    borrar.mockImplementation(() => Promise.resolve(true));
    await act(async () => result.current.quitados.reintentar());
    expect(claves(result.current.entradas)).toBe('c');
    expect(result.current.quitados.fallidos).toEqual([]);
  });

  it('una entrada que se vuelve a guardar deja de estar pendiente', async () => {
    const borrar = vi.fn().mockResolvedValue(true);
    const { result } = montar(borrar);
    quitar(result, 'a');
    quitar(result, 'b');

    act(() => result.current.setEntradas(lista => [...lista, { clave: 'a', indice: 0 }]));
    expect(claves(result.current.quitados.pendientes)).toBe('b');

    await act(async () => result.current.quitados.confirmar());
    expect(borrar.mock.calls.map(([e]) => e.clave)).toEqual(['b']);
  });

  it('al desmontar manda lo pendiente con keepalive', () => {
    const borrar = vi.fn().mockResolvedValue(true);
    const { result, unmount } = montar(borrar);
    quitar(result, 'a');

    unmount();

    expect(borrar).toHaveBeenCalledExactlyOnceWith(expect.objectContaining({ clave: 'a' }), { keepalive: true });
  });

  it('al cerrar u ocultar la pestaña manda lo pendiente una sola vez', () => {
    const borrar = vi.fn().mockResolvedValue(true);
    const { result } = montar(borrar);
    quitar(result, 'a');

    vi.spyOn(document, 'visibilityState', 'get').mockReturnValue('hidden');
    act(() => {
      document.dispatchEvent(new Event('visibilitychange'));
      window.dispatchEvent(new Event('pagehide'));
    });

    expect(borrar).toHaveBeenCalledExactlyOnceWith(expect.objectContaining({ clave: 'a' }), { keepalive: true });
  });

  it('cerrar sesión espera lo pendiente y lo que ya se estaba borrando', async () => {
    const orden = [];
    const terminar = {};
    const borrar = vi.fn(({ clave }) => new Promise(resolve => {
      terminar[clave] = () => { orden.push(clave); resolve(true); };
    }));
    vi.stubGlobal('fetch', vi.fn(async (_url, { method }) => { orden.push(method); return { ok: true }; }));
    const { result } = montar(borrar);
    quitar(result, 'a');
    act(() => { void result.current.quitados.confirmar(); });
    quitar(result, 'b');

    let salida;
    await act(async () => { salida = logout(); });
    expect(orden).toEqual([]);

    await act(async () => { terminar.a(); terminar.b(); await salida; });
    expect(orden).toEqual(['a', 'b', 'DELETE']);
    vi.unstubAllGlobals();
  });
});
