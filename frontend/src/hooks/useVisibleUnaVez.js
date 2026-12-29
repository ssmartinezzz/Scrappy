import { useEffect, useState } from 'react';

const UMBRAL_VISIBLE = 0.5;

export function useVisibleUnaVez(umbral = UMBRAL_VISIBLE, margen = '0px') {
  const [nodo, setNodo] = useState(null);
  const [visto, setVisto] = useState(false);
  const disponible = typeof IntersectionObserver !== 'undefined';

  useEffect(() => {
    if (!nodo || !disponible) return undefined;
    const observador = new IntersectionObserver(entradas => {
      if (!entradas.some(e => e.isIntersecting)) return;
      setVisto(true);
      observador.disconnect();
    }, { threshold: umbral, rootMargin: margen });
    observador.observe(nodo);
    return () => observador.disconnect();
  }, [nodo, disponible, umbral, margen]);

  return { ref: setNodo, visto, disponible };
}
