export const PASOS = 100;

const extremos = franjas => [franjas[0].desde, franjas.at(-1).hasta];

export function redondear(precio) {
  const escala = 10 ** Math.max(0, Math.floor(Math.log10(precio)) - 1);
  return Math.round(precio / escala) * escala;
}

export function posicionDe(precio, franjas, porDefecto) {
  if (precio === undefined || precio === null || !franjas.length) return porDefecto;
  const [min, max] = extremos(franjas);
  const acotado = Math.min(max, Math.max(min, precio));
  return Math.round((Math.log(acotado / min) / Math.log(max / min)) * PASOS);
}

export function precioEn(posicion, franjas) {
  if (posicion <= 0 || posicion >= PASOS) return undefined;
  const [min, max] = extremos(franjas);
  return redondear(min * (max / min) ** (posicion / PASOS));
}

export function franjaElegida(franja, desde, hasta) {
  if (desde === undefined && hasta === undefined) return false;
  return franja.hasta > (desde ?? 0) && franja.desde < (hasta ?? Infinity);
}

export function leerPrecio(texto) {
  const digitos = String(texto).replace(/\D/g, '');
  return digitos ? Number(digitos) : undefined;
}
