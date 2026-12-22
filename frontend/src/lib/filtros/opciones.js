export const SENALES = [
  { valor: 'all_time_low', etiqueta: 'Mínimo histórico', punto: '#DDD3F0' },
  { valor: 'below_market', etiqueta: 'Por debajo del mercado', punto: '#CDE8D6' },
  { valor: 'verified_deal', etiqueta: 'Descuento verificado', punto: '#CFE0F3' },
  { valor: 'price_dropping', etiqueta: 'Bajando de precio', punto: '#C8E7E8' },
  { valor: 'trending', etiqueta: 'En demanda', punto: '#F6EFA9' },
  { valor: 'above_market', etiqueta: 'Caro para el mercado', punto: '#F3D5DE' },
  { valor: 'fake_discount', etiqueta: 'Descuento dudoso', punto: '#DAD9D5' },
];

export const GAMAS = [
  { valor: 'budget', etiqueta: 'Económica' },
  { valor: 'standard', etiqueta: 'Estándar' },
  { valor: 'premium', etiqueta: 'Premium' },
  { valor: 'luxury', etiqueta: 'Lujo' },
];

const ORDEN_DE_GENEROS = ['hombre', 'mujer', 'infantil', 'unisex'];

export function ordenarGeneros(generos) {
  const lugar = g => (ORDEN_DE_GENEROS.indexOf(g) + 1) || ORDEN_DE_GENEROS.length + 1;
  return Object.keys(generos ?? {}).sort((a, b) => lugar(a) - lugar(b));
}

const ESCOTES = { 'cuello redondo': 'Redondo', capucha: 'Capucha', 'con cuello': 'Con cuello', 'en v': 'En V' };

export const etiquetaEscote = valor => ESCOTES[valor] ?? valor;
