import { useLayoutEffect, useRef } from 'react';
import { CIERRE_MS, MARGEN_CIERRE_MS } from '../lib/motion';

export function useAlTerminarAnimacion(nodoRef, activo, onFin) {
  const finRef = useRef(onFin);
  finRef.current = onFin;

  useLayoutEffect(() => {
    if (!activo) return undefined;
    const animaciones = nodoRef.current.getAnimations?.() ?? [];
    if (animaciones.length === 0) {
      finRef.current();
      return undefined;
    }
    let pendiente = true;
    const terminar = () => {
      if (!pendiente) return;
      pendiente = false;
      finRef.current();
    };
    const tope = setTimeout(terminar, CIERRE_MS + MARGEN_CIERRE_MS);
    void Promise.allSettled(animaciones.map(a => a.finished)).then(terminar);
    return () => {
      pendiente = false;
      clearTimeout(tope);
    };
  }, [nodoRef, activo]);
}
