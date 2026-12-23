import { useLayoutEffect, useRef } from 'react';
import { VIAJE_CURVA, VIAJE_MS, reduceMovimiento } from '../lib/motion';

function posiciones(raiz) {
  const filas = raiz ? [...raiz.querySelectorAll('[data-clave]')] : [];
  return { filas, lugares: new Map(filas.map(f => [f.dataset.clave, { x: f.offsetLeft, y: f.offsetTop }])) };
}

export function useReordenar(raizRef, { ejeX = false, duracion = VIAJE_MS } = {}) {
  const previas = useRef(new Map());
  useLayoutEffect(() => {
    const { filas, lugares } = posiciones(raizRef.current);
    const animar = !reduceMovimiento();
    for (const fila of filas) {
      const antes = previas.current.get(fila.dataset.clave);
      const ahora = lugares.get(fila.dataset.clave);
      const dy = antes ? antes.y - ahora.y : 0;
      const dx = antes && ejeX ? antes.x - ahora.x : 0;
      if (animar && (dx !== 0 || dy !== 0) && typeof fila.animate === 'function') {
        const desde = ejeX ? `translate(${dx}px, ${dy}px)` : `translateY(${dy}px)`;
        fila.animate([{ transform: desde }, { transform: 'none' }], { duration: duracion, easing: VIAJE_CURVA });
      }
    }
    previas.current = lugares;
  });
}
