import { VIAJE_CURVA, reduceMovimiento } from './motion';

export function tomarPlaca(nodo) {
  if (!nodo || reduceMovimiento() || typeof nodo.animate !== 'function') return null;
  const { left, top, width, height } = nodo.getBoundingClientRect();
  if (width === 0) return null;
  const copia = nodo.cloneNode(true);
  copia.classList.add('fav-vuelo');
  copia.setAttribute('aria-hidden', 'true');
  Object.assign(copia.style, { left: `${left}px`, top: `${top}px`, width: `${width}px`, height: `${height}px` });
  return { copia, left, top, width };
}

export function volarPlaca(vuelo, destino, panel, duracion) {
  const caja = destino.getBoundingClientRect();
  const { e, f } = new DOMMatrixReadOnly(getComputedStyle(panel).transform);
  document.body.appendChild(vuelo.copia);
  destino.dataset.viaja = 'si';
  const dx = caja.left - e - vuelo.left;
  const dy = caja.top - f - vuelo.top;
  const animacion = vuelo.copia.animate([
    { transform: 'none' },
    { transform: `translate(${dx * 0.12}px, ${dy * 0.12}px) rotate(-6deg) scale(.96)`, offset: 0.25 },
    { transform: `translate(${dx}px, ${dy}px) scale(${caja.width / vuelo.width})` },
  ], { duration: duracion, easing: VIAJE_CURVA });
  return {
    fin: animacion.finished.catch(() => {}),
    limpiar: () => {
      animacion.cancel();
      vuelo.copia.remove();
      delete destino.dataset.viaja;
    },
  };
}
