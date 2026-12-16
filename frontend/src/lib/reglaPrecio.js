const BANDA_DESDE = 0.3;
const BANDA_HASTA = 0.7;
const FACTOR_VALLA = 1.5;

export const TEXTO_ZONA = {
  debajo: 'Debajo de lo habitual',
  dentro: 'Dentro de lo habitual',
  arriba: 'Arriba de lo habitual',
};

function esNumero(v) {
  return typeof v === 'number' && Number.isFinite(v);
}

function statsUsables(stats) {
  return esNumero(stats?.q1) && esNumero(stats?.q3) && stats.q3 > stats.q1;
}

function limiteInferior(stats) {
  const derivado = stats.q1 - FACTOR_VALLA * (stats.q3 - stats.q1);
  const piso = esNumero(stats.fence_low) && stats.fence_low < stats.q1 ? stats.fence_low : derivado;
  return Math.max(0, piso);
}

function limiteSuperior(stats) {
  if (esNumero(stats.fence_high) && stats.fence_high > stats.q3) return stats.fence_high;
  return stats.q3 + FACTOR_VALLA * (stats.q3 - stats.q1);
}

function tramo(valor, desde, hasta) {
  if (hasta <= desde) return 0;
  return Math.min(1, Math.max(0, (valor - desde) / (hasta - desde)));
}

export function posicionPrecio(precio, stats) {
  if (!esNumero(precio) || !statsUsables(stats)) return null;
  if (precio < stats.q1) return BANDA_DESDE * tramo(precio, limiteInferior(stats), stats.q1);
  if (precio > stats.q3) return BANDA_HASTA + (1 - BANDA_HASTA) * tramo(precio, stats.q3, limiteSuperior(stats));
  return BANDA_DESDE + (BANDA_HASTA - BANDA_DESDE) * tramo(precio, stats.q1, stats.q3);
}

export function zonaPrecio(precio, stats) {
  if (!esNumero(precio) || !statsUsables(stats)) return null;
  if (precio < stats.q1) return 'debajo';
  if (precio > stats.q3) return 'arriba';
  return 'dentro';
}

export function reglaPrecio(precio, stats) {
  const zona = zonaPrecio(precio, stats);
  if (!zona) return null;
  return { zona, pos: posicionPrecio(precio, stats), texto: TEXTO_ZONA[zona] };
}
