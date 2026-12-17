import { useLayoutEffect, useRef } from 'react';
import { VIAJE_CURVA, VIAJE_MS, reduceMovimiento } from '../lib/motion';

function posiciones(raiz) {
  const filas = raiz ? [...raiz.querySelectorAll('[data-clave]')] : [];
  return { filas, tops: new Map(filas.map(f => [f.dataset.clave, f.offsetTop])) };
}

export function useReordenar(raizRef) {
  const previas = useRef(new Map());
  useLayoutEffect(() => {
    const { filas, tops } = posiciones(raizRef.current);
    const animar = !reduceMovimiento();
    for (const fila of filas) {
      const antes = previas.current.get(fila.dataset.clave);
      const delta = antes === undefined ? 0 : antes - tops.get(fila.dataset.clave);
      if (animar && delta !== 0 && typeof fila.animate === 'function') {
        fila.animate([{ transform: `translateY(${delta}px)` }, { transform: 'none' }], { duration: VIAJE_MS, easing: VIAJE_CURVA });
      }
    }
    previas.current = tops;
  });
}
