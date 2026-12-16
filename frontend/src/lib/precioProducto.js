import { fmt } from '../api';

export function dinero(n) {
  return `$${fmt(n)}`;
}

export function descuentoPct(p) {
  if (!p?.ml?.ofertaReal || !(p.precioOrig > p.precio) || !(p.precio >= 0)) return null;
  return Math.round((1 - p.precio / p.precioOrig) * 100) || null;
}
