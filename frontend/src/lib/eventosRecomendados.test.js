import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { crearRastreador, DWELL_MINIMO_MS, INTERVALO_MS, TAMANIO_LOTE } from './eventosRecomendados';

vi.mock('../api', () => ({ sendRecomendadosEventos: vi.fn() }));

const URL_A = 'https://t/a';

function ocultarPagina() {
  vi.spyOn(document, 'visibilityState', 'get').mockReturnValue('hidden');
  document.dispatchEvent(new Event('visibilitychange'));
}

async function microtareas() {
  await vi.advanceTimersByTimeAsync(0);
}

describe('crearRastreador', () => {
  let enviar;
  let rastreador;

  beforeEach(() => {
    vi.useFakeTimers();
    enviar = vi.fn().mockResolvedValue(true);
    rastreador = crearRastreador({ enviar });
    rastreador.iniciar();
  });

  afterEach(() => {
    rastreador.detener();
    vi.restoreAllMocks();
    vi.useRealTimers();
  });

  it('records an impression with its dwell and position when the card leaves the view', async () => {
    rastreador.entrar(URL_A, 3);
    vi.advanceTimersByTime(1200);
    rastreador.salir(URL_A);
    rastreador.vaciar();
    await microtareas();

    expect(enviar).toHaveBeenCalledWith(
      [{ url: URL_A, tipo: 'impresion', dwellMs: 1200, posicion: 3 }], { keepalive: false });
  });

  it('ignores a visibility episode shorter than the minimum', async () => {
    rastreador.entrar(URL_A, 0);
    vi.advanceTimersByTime(DWELL_MINIMO_MS - 1);
    rastreador.salir(URL_A);
    rastreador.vaciar();
    await microtareas();

    expect(enviar).not.toHaveBeenCalled();
  });

  it('does nothing for a card that never entered the view', async () => {
    rastreador.salir(URL_A);
    rastreador.vaciar();
    await microtareas();

    expect(enviar).not.toHaveBeenCalled();
  });

  it('flushes when the queue reaches the batch size', async () => {
    for (let i = 0; i < TAMANIO_LOTE - 1; i++) rastreador.registrar('detalle', `${URL_A}${i}`);
    await microtareas();
    expect(enviar).not.toHaveBeenCalled();

    rastreador.registrar('detalle', `${URL_A}ultimo`);
    await microtareas();

    expect(enviar).toHaveBeenCalledTimes(1);
    expect(enviar.mock.calls[0][0]).toHaveLength(TAMANIO_LOTE);
    expect(enviar.mock.calls[0][1]).toEqual({ keepalive: false });
  });

  it('flushes on the interval', async () => {
    rastreador.registrar('like', URL_A);
    await vi.advanceTimersByTimeAsync(INTERVALO_MS);

    expect(enviar).toHaveBeenCalledWith([{ url: URL_A, tipo: 'like' }], { keepalive: false });
  });

  it('does not send an empty queue on the interval', async () => {
    await vi.advanceTimersByTimeAsync(INTERVALO_MS * 3);

    expect(enviar).not.toHaveBeenCalled();
  });

  it('closes open episodes and flushes with keepalive when the page is hidden', async () => {
    rastreador.entrar(URL_A, 1);
    vi.advanceTimersByTime(800);
    ocultarPagina();
    await microtareas();

    expect(enviar).toHaveBeenCalledWith(
      [{ url: URL_A, tipo: 'impresion', dwellMs: 800, posicion: 1 }], { keepalive: true });
  });

  it('does not count the time a hidden page spent away', async () => {
    rastreador.entrar(URL_A, 1);
    vi.advanceTimersByTime(500);
    ocultarPagina();
    vi.advanceTimersByTime(60000);
    vi.spyOn(document, 'visibilityState', 'get').mockReturnValue('visible');
    document.dispatchEvent(new Event('visibilitychange'));
    vi.advanceTimersByTime(400);
    rastreador.salir(URL_A);
    rastreador.vaciar();
    await microtareas();

    const dwells = enviar.mock.calls.flatMap(([lote]) => lote.map(e => e.dwellMs));
    expect(dwells).toEqual([500, 400]);
  });

  it('flushes with keepalive on pagehide', async () => {
    rastreador.registrar('ver', URL_A);
    window.dispatchEvent(new Event('pagehide'));
    await microtareas();

    expect(enviar).toHaveBeenCalledWith([{ url: URL_A, tipo: 'ver' }], { keepalive: true });
  });

  it('records the open episodes and flushes with keepalive on stop', async () => {
    rastreador.entrar(URL_A, 2);
    vi.advanceTimersByTime(700);
    rastreador.detener();
    await microtareas();

    expect(enviar).toHaveBeenCalledWith(
      [{ url: URL_A, tipo: 'impresion', dwellMs: 700, posicion: 2 }], { keepalive: true });
  });

  it('records the intent events without dwell or position', async () => {
    for (const tipo of ['like', 'dislike', 'ver', 'detalle', 'favorito']) rastreador.registrar(tipo, URL_A);
    rastreador.vaciar();
    await microtareas();

    expect(enviar.mock.calls[0][0].map(e => e.tipo)).toEqual(['like', 'dislike', 'ver', 'detalle', 'favorito']);
    expect(enviar.mock.calls[0][0][0]).toEqual({ url: URL_A, tipo: 'like' });
  });

  it('ignores an event without a url', async () => {
    rastreador.registrar('like', '');
    rastreador.vaciar();
    await microtareas();

    expect(enviar).not.toHaveBeenCalled();
  });

  it('swallows a rejected send and drops the batch without retrying', async () => {
    enviar.mockRejectedValue(new Error('red caida'));
    rastreador.registrar('like', URL_A);

    expect(() => rastreador.vaciar()).not.toThrow();
    await vi.advanceTimersByTimeAsync(INTERVALO_MS * 3);

    expect(enviar).toHaveBeenCalledTimes(1);
  });

  it('swallows a send that throws synchronously', async () => {
    enviar.mockImplementation(() => { throw new Error('boom'); });
    rastreador.registrar('like', URL_A);

    expect(() => rastreador.vaciar()).not.toThrow();
    await microtareas();

    expect(enviar).toHaveBeenCalledTimes(1);
  });
});
