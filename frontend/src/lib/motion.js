export const CIERRE_MS = 220;
export const VIAJE_MS = 320;
export const DESLIZA_MS = 240;
export const MARGEN_CIERRE_MS = 120;
export const ESPERA_ESQUELETO_MS = 300;
export const VIAJE_CURVA = 'cubic-bezier(.32,.72,0,1)';
const ESCALONES_MAX = 6;

export function escalon(indice) {
  return Math.min(indice, ESCALONES_MAX);
}

export function reduceMovimiento() {
  return typeof window.matchMedia === 'function' && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}

export function destacarFavorito(boton) {
  const estrella = boton.querySelector('svg');
  if (!estrella) return;
  estrella.classList.remove('fav-pop');
  void estrella.getBoundingClientRect();
  estrella.classList.add('fav-pop');
  estrella.addEventListener('animationend', () => estrella.classList.remove('fav-pop'), { once: true });
}
