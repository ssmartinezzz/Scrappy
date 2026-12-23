export const CIERRE_MS = 220;
export const VIAJE_MS = 320;
export const DESLIZA_MS = 240;
export const MARGEN_CIERRE_MS = 120;
export const ESPERA_ESQUELETO_MS = 300;
export const TOTAL_MS = 400;
export const ESCALON_DE_PRODUCTO_MS = 40;
export const VIAJE_CURVA = 'cubic-bezier(.32,.72,0,1)';
const ESCALONES_MAX = 6;

export function escalon(indice) {
  return Math.min(indice, ESCALONES_MAX);
}

function bezier(a, b, s) {
  return 3 * a * s * (1 - s) ** 2 + 3 * b * s ** 2 * (1 - s) + s ** 3;
}

export function curvaBezier(x1, y1, x2, y2) {
  return t => {
    if (t <= 0) return 0;
    if (t >= 1) return 1;
    let bajo = 0;
    let alto = 1;
    for (let paso = 0; paso < 20; paso += 1) {
      const medio = (bajo + alto) / 2;
      if (bezier(x1, x2, medio) < t) bajo = medio;
      else alto = medio;
    }
    return bezier(y1, y2, bajo);
  };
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
