import { VIAJE_CURVA, VIAJE_MS, reduceMovimiento } from './motion';

export function medirPlaca(nodo) {
  if (!nodo) return null;
  const { left, top, width } = nodo.getBoundingClientRect();
  return width > 0 ? { left, top, width } : null;
}

export function viajarPlaca(nodo, origen) {
  if (!nodo || !origen || reduceMovimiento() || typeof nodo.animate !== 'function') return;
  const destino = medirPlaca(nodo);
  if (!destino) return;
  nodo.dataset.viaja = 'si';
  nodo.animate([
    {
      transformOrigin: '0 0',
      transform: `translate(${origen.left - destino.left}px, ${origen.top - destino.top}px) scale(${origen.width / destino.width})`,
    },
    { transformOrigin: '0 0', transform: 'none' },
  ], { duration: VIAJE_MS, easing: VIAJE_CURVA });
}
