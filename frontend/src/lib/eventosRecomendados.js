import { useEffect, useRef } from 'react';
import { sendRecomendadosEventos } from '../api';

export const TAMANIO_LOTE = 20;
export const INTERVALO_MS = 10000;
export const DWELL_MINIMO_MS = 300;

export function crearRastreador({
  enviar,
  ahora = Date.now,
  tamanioLote = TAMANIO_LOTE,
  intervaloMs = INTERVALO_MS,
}) {
  let cola = [];
  let temporizador = null;
  const abiertos = new Map();

  function vaciar(keepalive = false) {
    if (cola.length === 0) return;
    const lote = cola;
    cola = [];
    Promise.resolve()
      .then(() => enviar(lote, { keepalive }))
      .catch(() => false);
  }

  function registrar(tipo, url, extra) {
    if (!url) return;
    cola.push({ url, tipo, ...extra });
    if (cola.length >= tamanioLote) vaciar();
  }

  function cerrar(url, entrada, instante) {
    if (entrada.desde === null) return;
    const dwellMs = Math.round(instante - entrada.desde);
    if (dwellMs >= DWELL_MINIMO_MS) {
      registrar('impresion', url, { dwellMs, posicion: entrada.posicion });
    }
  }

  function entrar(url, posicion) {
    if (!url || abiertos.has(url)) return;
    abiertos.set(url, { posicion, desde: ahora() });
  }

  function salir(url) {
    const entrada = abiertos.get(url);
    if (!entrada) return;
    abiertos.delete(url);
    cerrar(url, entrada, ahora());
  }

  function ocultar() {
    const instante = ahora();
    for (const [url, entrada] of abiertos) {
      cerrar(url, entrada, instante);
      entrada.desde = null;
    }
    vaciar(true);
  }

  function mostrar() {
    const instante = ahora();
    for (const entrada of abiertos.values()) entrada.desde = instante;
  }

  function alCambiarVisibilidad() {
    if (document.visibilityState === 'hidden') ocultar();
    else mostrar();
  }

  function iniciar() {
    if (temporizador !== null) return;
    temporizador = setInterval(() => vaciar(), intervaloMs);
    document.addEventListener('visibilitychange', alCambiarVisibilidad);
    window.addEventListener('pagehide', ocultar);
  }

  function detener() {
    if (temporizador === null) return;
    clearInterval(temporizador);
    temporizador = null;
    document.removeEventListener('visibilitychange', alCambiarVisibilidad);
    window.removeEventListener('pagehide', ocultar);
    const instante = ahora();
    for (const [url, entrada] of abiertos) cerrar(url, entrada, instante);
    abiertos.clear();
    vaciar(true);
  }

  return { registrar, entrar, salir, vaciar, iniciar, detener };
}

export function useRastreador() {
  const ref = useRef(null);
  if (ref.current === null) ref.current = crearRastreador({ enviar: sendRecomendadosEventos });
  useEffect(() => {
    const rastreador = ref.current;
    rastreador.iniciar();
    return () => rastreador.detener();
  }, []);
  return ref.current;
}
