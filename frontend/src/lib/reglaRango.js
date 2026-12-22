export const PRECIO_PISO = 2500;
export const PRECIO_TECHO = 5_000_000;

const LOG_PISO = Math.log(PRECIO_PISO);
const LOG_ANCHO = Math.log(PRECIO_TECHO) - LOG_PISO;

const valido = v => Number.isFinite(v) && v > 0;

export function posicionPrecio(valor) {
  if (!valido(valor)) return null;
  const acotado = Math.min(PRECIO_TECHO, Math.max(PRECIO_PISO, valor));
  return ((Math.log(acotado) - LOG_PISO) / LOG_ANCHO) * 100;
}

export function rangoPrecios(minimo, maximo, mediana) {
  const extremos = [minimo, maximo].filter(valido);
  if (extremos.length === 0) return null;
  const desde = posicionPrecio(Math.min(...extremos));
  const hasta = posicionPrecio(Math.max(...extremos));
  const medio = posicionPrecio(mediana);
  return {
    desde,
    hasta,
    medio: medio === null ? null : Math.min(hasta, Math.max(desde, medio)),
  };
}
