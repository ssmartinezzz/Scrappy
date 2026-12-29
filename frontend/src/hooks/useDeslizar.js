import { useEffect, useRef } from 'react';

const UMBRAL_EJE_PX = 8;

export function useDeslizar(nodo, { activo = true, mover, soltar }) {
  const acciones = useRef(null);
  acciones.current = { mover, soltar };

  useEffect(() => {
    if (!nodo || !activo) return undefined;
    let gesto = null;

    function alEmpezar(e) {
      const { clientX, clientY } = e.touches[0];
      gesto = e.touches.length === 1 ? { x: clientX, y: clientY, t: performance.now(), dx: 0, horizontal: false } : null;
    }

    function alMover(e) {
      if (!gesto) return;
      const dx = e.touches[0].clientX - gesto.x;
      const dy = e.touches[0].clientY - gesto.y;
      if (!gesto.horizontal) {
        if (Math.max(Math.abs(dx), Math.abs(dy)) < UMBRAL_EJE_PX) return;
        if (Math.abs(dy) >= Math.abs(dx)) {
          gesto = null;
          return;
        }
        gesto.horizontal = true;
      }
      if (e.cancelable) e.preventDefault();
      gesto.dx = dx;
      acciones.current.mover(dx);
    }

    function cerrar(dx, velocidad) {
      const hubo = gesto?.horizontal;
      gesto = null;
      if (hubo) acciones.current.soltar(dx, velocidad);
    }

    const alTerminar = () => cerrar(gesto?.dx, gesto ? gesto.dx / Math.max(1, performance.now() - gesto.t) : 0);
    const alCancelar = () => cerrar(0, 0);

    nodo.addEventListener('touchstart', alEmpezar, { passive: true });
    nodo.addEventListener('touchmove', alMover, { passive: false });
    nodo.addEventListener('touchend', alTerminar);
    nodo.addEventListener('touchcancel', alCancelar);
    return () => {
      nodo.removeEventListener('touchstart', alEmpezar);
      nodo.removeEventListener('touchmove', alMover);
      nodo.removeEventListener('touchend', alTerminar);
      nodo.removeEventListener('touchcancel', alCancelar);
    };
  }, [nodo, activo]);
}
