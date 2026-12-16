import { useEffect, useRef } from 'react';

const UMBRAL_CIERRE = 0.25;
const VELOCIDAD_CIERRE = 0.5;
const MEDIA_ESCRITORIO = '(min-width: 900px)';

function esEscritorio() {
  return typeof window.matchMedia === 'function' && window.matchMedia(MEDIA_ESCRITORIO).matches;
}

export function useArrastreCierre({ zonaRef, panelRef, scrollRef, onClose }) {
  const cerrarRef = useRef(onClose);
  useEffect(() => { cerrarRef.current = onClose; }, [onClose]);

  useEffect(() => {
    const zona = zonaRef.current;
    const panel = panelRef.current;
    if (!zona || !panel) return undefined;
    let gesto = null;

    function volver() {
      panel.style.transition = 'transform var(--dur-fade) var(--ease-out-soft)';
      panel.style.transform = 'translateY(0)';
      panel.addEventListener('transitionend', () => {
        panel.style.transition = '';
        panel.style.transform = '';
      }, { once: true });
    }

    function alEmpezar(e) {
      const arriba = (scrollRef.current?.scrollTop ?? 0) <= 0;
      gesto = esEscritorio() || !arriba
        ? null
        : { y: e.touches[0].clientY, t: performance.now(), dy: 0, activo: false };
    }

    function alMover(e) {
      if (!gesto) return;
      const dy = e.touches[0].clientY - gesto.y;
      if (!gesto.activo && dy <= 0) {
        gesto = null;
        return;
      }
      gesto.activo = true;
      if (e.cancelable) e.preventDefault();
      gesto.dy = Math.max(0, dy);
      panel.style.transition = 'none';
      panel.style.transform = `translateY(${gesto.dy}px)`;
    }

    function alTerminar() {
      const actual = gesto;
      gesto = null;
      if (!actual?.activo) return;
      const velocidad = actual.dy / Math.max(1, performance.now() - actual.t);
      const alto = panel.getBoundingClientRect().height;
      if (actual.dy >= alto * UMBRAL_CIERRE || velocidad >= VELOCIDAD_CIERRE) {
        panel.style.setProperty('--arrastre', `${actual.dy}px`);
        cerrarRef.current();
        return;
      }
      volver();
    }

    function alCancelar() {
      const activo = gesto?.activo;
      gesto = null;
      if (activo) volver();
    }

    zona.addEventListener('touchstart', alEmpezar, { passive: true });
    zona.addEventListener('touchmove', alMover, { passive: false });
    zona.addEventListener('touchend', alTerminar);
    zona.addEventListener('touchcancel', alCancelar);
    return () => {
      zona.removeEventListener('touchstart', alEmpezar);
      zona.removeEventListener('touchmove', alMover);
      zona.removeEventListener('touchend', alTerminar);
      zona.removeEventListener('touchcancel', alCancelar);
    };
  }, [zonaRef, panelRef, scrollRef]);
}
