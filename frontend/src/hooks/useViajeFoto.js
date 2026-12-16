import { useEffect, useLayoutEffect, useRef } from 'react';
import { leerFoto, olvidarFoto } from '../lib/viajeFoto';
import { VIAJE_CURVA, VIAJE_MS, reduceMovimiento } from '../lib/motion';

const ESPERA_FOTO_MS = 1500;

function destinoFinal(zona, panel) {
  const caja = zona.getBoundingClientRect();
  const { e, f } = new DOMMatrixReadOnly(getComputedStyle(panel).transform);
  const lado = Math.min(caja.width, caja.height);
  return {
    left: caja.left - e + (caja.width - lado) / 2,
    top: caja.top - f + (caja.height - lado) / 2,
    lado,
  };
}

function fotoLista(img) {
  if (!img || img.complete) return Promise.resolve();
  return new Promise(resolver => {
    img.addEventListener('load', resolver, { once: true });
    img.addEventListener('error', resolver, { once: true });
  });
}

function crearCopia(origen, { left, top, lado }) {
  const copia = document.createElement('img');
  copia.className = 'detail-viaje';
  copia.src = origen.src;
  copia.alt = '';
  copia.setAttribute('aria-hidden', 'true');
  Object.assign(copia.style, { left: `${left}px`, top: `${top}px`, width: `${lado}px`, height: `${lado}px` });
  return copia;
}

export function useViajeFoto({ zonaRef, panelRef, cerrando }) {
  const cancelarRef = useRef(null);

  useLayoutEffect(() => {
    const origen = leerFoto();
    const zona = zonaRef.current;
    const panel = panelRef.current;
    if (!origen || !zona || !panel || reduceMovimiento() || typeof Element.prototype.animate !== 'function') {
      return undefined;
    }
    const destino = destinoFinal(zona, panel);
    const copia = crearCopia(origen, destino);
    document.body.appendChild(copia);
    zona.dataset.viaje = 'en-curso';
    const escala = origen.ancho / destino.lado;
    const animacion = copia.animate([
      { transform: `translate(${origen.left - destino.left}px, ${origen.top - destino.top}px) scale(${escala})` },
      { transform: 'translate(0, 0) scale(1)' },
    ], { duration: VIAJE_MS, easing: VIAJE_CURVA });

    let terminado = false;
    const seguro = setTimeout(limpiar, VIAJE_MS + ESPERA_FOTO_MS);
    function limpiar() {
      if (terminado) return;
      terminado = true;
      clearTimeout(seguro);
      animacion.cancel();
      copia.remove();
      delete zona.dataset.viaje;
    }

    animacion.finished
      .then(() => {
        olvidarFoto();
        return fotoLista(zona.querySelector('img'));
      })
      .then(limpiar, limpiar);
    cancelarRef.current = limpiar;
    return () => {
      cancelarRef.current = null;
      limpiar();
    };
  }, [zonaRef, panelRef]);

  useEffect(() => {
    if (cerrando) cancelarRef.current?.();
  }, [cerrando]);
}
