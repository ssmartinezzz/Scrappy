import { useEffect, useRef } from 'react';

export function useCambioDeVista(armada, contenido) {
  const desplazamientoRef = useRef(null);
  const tituloRef = useRef(null);
  const armadaPrevia = useRef(armada);

  useEffect(() => {
    if (armadaPrevia.current === armada) return;
    armadaPrevia.current = armada;
    desplazamientoRef.current.scrollTop = 0;
    tituloRef.current.focus({ preventScroll: true });
  }, [armada]);

  useEffect(() => {
    if (armada && document.activeElement === document.body) tituloRef.current.focus({ preventScroll: true });
  }, [armada, contenido]);

  return { desplazamientoRef, tituloRef };
}
