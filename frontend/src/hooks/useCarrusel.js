import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import { VIAJE_MS, reduceMovimiento } from '../lib/motion';

const UMBRAL_ARRASTRE_PX = 6;
const frenar = t => 1 - (1 - t) ** 3;

function pasoDe(viewport) {
  const [a, b] = viewport.querySelectorAll('.picks-carousel-item');
  if (!a) return 0;
  return b ? b.offsetLeft - a.offsetLeft : a.offsetWidth;
}

function medir(viewport, total) {
  const paso = pasoDe(viewport);
  if (!paso) return { indice: 0, visibles: Math.min(1, total) };
  const estilo = getComputedStyle(viewport);
  const util = viewport.clientWidth - Number.parseFloat(estilo.paddingLeft || 0) - Number.parseFloat(estilo.paddingRight || 0);
  const hueco = paso - viewport.querySelector('.picks-carousel-item').offsetWidth;
  const visibles = Math.min(total, Math.max(1, Math.floor((util + hueco + 1) / paso)));
  const alFinal = viewport.scrollLeft + viewport.clientWidth >= viewport.scrollWidth - 1;
  const indice = alFinal ? total - visibles : Math.round(viewport.scrollLeft / paso);
  return { indice: Math.max(0, Math.min(indice, total - visibles)), visibles };
}

export function useCarrusel(total, posicion) {
  const viewportRef = useRef(null);
  const viaje = useRef(0);
  const arrastre = useRef(null);
  const bloqueaClic = useRef(false);
  const [lugar, setLugar] = useState({ indice: 0, visibles: Math.min(1, total) });

  const actualizar = useCallback(() => {
    const viewport = viewportRef.current;
    if (!viewport) return;
    if (posicion) posicion.current = viewport.scrollLeft;
    const nuevo = medir(viewport, total);
    setLugar(previo => (previo.indice === nuevo.indice && previo.visibles === nuevo.visibles ? previo : nuevo));
  }, [total, posicion]);

  useLayoutEffect(() => {
    if (posicion?.current) viewportRef.current.scrollLeft = posicion.current;
  }, [posicion]);

  useLayoutEffect(() => {
    actualizar();
    if (typeof ResizeObserver !== 'function') return undefined;
    const ro = new ResizeObserver(actualizar);
    ro.observe(viewportRef.current);
    return () => ro.disconnect();
  }, [actualizar]);

  useEffect(() => () => cancelAnimationFrame(viaje.current), []);

  const irA = useCallback(indice => {
    const viewport = viewportRef.current;
    cancelAnimationFrame(viaje.current);
    const desde = viewport.scrollLeft;
    const limite = viewport.scrollWidth - viewport.clientWidth;
    const hasta = Math.max(0, Math.min(indice * pasoDe(viewport), limite));
    const terminar = () => {
      viewport.scrollLeft = hasta;
      delete viewport.dataset.viaja;
      actualizar();
    };
    if (reduceMovimiento() || desde === hasta) {
      terminar();
      return;
    }
    viewport.dataset.viaja = '';
    const inicio = performance.now();
    const cuadro = ahora => {
      const t = Math.min(1, (ahora - inicio) / VIAJE_MS);
      if (t >= 1) {
        terminar();
        return;
      }
      viewport.scrollLeft = desde + (hasta - desde) * frenar(Math.max(0, t));
      viaje.current = requestAnimationFrame(cuadro);
    };
    viaje.current = requestAnimationFrame(cuadro);
  }, [actualizar]);

  const cortarViaje = () => {
    cancelAnimationFrame(viaje.current);
    delete viewportRef.current.dataset.viaja;
  };

  const { indice, visibles } = lugar;
  const hayAntes = indice > 0;
  const hayDespues = indice + visibles < total;
  const anterior = () => irA(indice - visibles);
  const siguiente = () => irA(indice + visibles);

  const eventos = {
    onKeyDown: e => {
      if (e.key === 'ArrowLeft' && hayAntes) { e.preventDefault(); anterior(); }
      if (e.key === 'ArrowRight' && hayDespues) { e.preventDefault(); siguiente(); }
    },
    onScroll: actualizar,
    onWheel: cortarViaje,
    onTouchStart: cortarViaje,
    onPointerDown: e => {
      if (e.pointerType !== 'mouse' || e.button !== 0) return;
      cortarViaje();
      arrastre.current = { x: e.clientX, desde: viewportRef.current.scrollLeft, movido: false };
    },
    onPointerMove: e => {
      const a = arrastre.current;
      if (!a) return;
      const dx = e.clientX - a.x;
      if (!a.movido && Math.abs(dx) < UMBRAL_ARRASTRE_PX) return;
      if (!a.movido) {
        a.movido = true;
        viewportRef.current.setPointerCapture(e.pointerId);
        viewportRef.current.dataset.viaja = '';
      }
      viewportRef.current.scrollLeft = a.desde - dx;
    },
    onPointerUp: () => {
      const a = arrastre.current;
      const viewport = viewportRef.current;
      arrastre.current = null;
      if (!a?.movido) return;
      bloqueaClic.current = true;
      setTimeout(() => { bloqueaClic.current = false; }, 0);
      const alFinal = viewport.scrollLeft + viewport.clientWidth >= viewport.scrollWidth - 1;
      if (alFinal) cortarViaje();
      else irA(Math.round(viewport.scrollLeft / (pasoDe(viewport) || 1)));
    },
    onPointerCancel: () => {
      arrastre.current = null;
      cortarViaje();
    },
    onClickCapture: e => {
      if (!bloqueaClic.current) return;
      bloqueaClic.current = false;
      e.preventDefault();
      e.stopPropagation();
    },
  };

  return { viewportRef, eventos, anterior, siguiente, hayAntes, hayDespues, indice, visibles };
}
