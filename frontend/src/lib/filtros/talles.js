const CALZADO = /^\d{2}([.,]5)?$/;
const ROPA = /^(x{0,4}[sl]|[2-6]xl|m|[uú]nico|talle [uú]nico)$/i;
const CALZADO_MIN = 17;
const CALZADO_MAX = 50;
export const CALZADO_ADULTO = [36, 46];

export function medidaDe(talle) {
  return Number(talle.replace(',', '.'));
}

function tipoDe(talle) {
  const texto = talle.trim();
  const medida = medidaDe(texto);
  if (CALZADO.test(texto) && medida >= CALZADO_MIN && medida <= CALZADO_MAX) return 'calzado';
  return texto.split('/').every(parte => ROPA.test(parte.trim())) ? 'ropa' : 'otros';
}

export function separarTalles(talles) {
  const grupos = { calzado: [], ropa: [], otros: [] };
  for (const talle of Object.keys(talles ?? {})) grupos[tipoDe(talle)].push(talle);
  grupos.calzado.sort((a, b) => medidaDe(a) - medidaDe(b));
  return grupos;
}

export function esTalleAdulto(talle) {
  const medida = medidaDe(talle);
  return medida >= CALZADO_ADULTO[0] && medida <= CALZADO_ADULTO[1];
}
