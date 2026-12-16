import { RUBRO_KEYS } from './rubros';
import { dinero } from './precioProducto';

export const EXCLUIR_CATEGORIAS = ['Otros', 'Alimentos'];

export const RUTA_OPORTUNIDADES = '/analisis/oportunidades';

export const SENALES = [
  {
    badge: 'all_time_low', titulo: 'Mínimo histórico', positiva: true, orden: 'baja_historica',
    frase: 'En el precio más bajo que les vimos, o muy cerca.',
    listado: 'en el precio más bajo que les vimos, o muy cerca.',
  },
  {
    badge: 'verified_deal', titulo: 'Descuento verificado', positiva: true, orden: 'desc_pct',
    frase: 'La rebaja es real: el historial de precios la confirma.',
    listado: 'con una rebaja que el historial de precios confirma.',
  },
  {
    badge: 'below_market', titulo: 'Debajo del mercado', positiva: true, orden: 'mercado_asc',
    frase: 'Cuestan menos que productos parecidos en las demás tiendas.',
    listado: 'que cuestan menos que productos parecidos en las demás tiendas.',
  },
  {
    badge: 'price_dropping', titulo: 'Bajando de precio', positiva: true, orden: 'baja_historica',
    frase: 'Su precio viene en baja en el historial.',
    listado: 'con el precio en baja en el historial.',
  },
  {
    badge: 'trending', titulo: 'En demanda', positiva: false, orden: null,
    frase: 'Muchas tiendas venden algo parecido.',
    listado: 'que muchas tiendas venden.',
  },
  {
    badge: 'above_market', titulo: 'Caro para el mercado', positiva: false, orden: null,
    frase: 'Cuestan más que productos parecidos.',
    listado: 'que cuestan más que productos parecidos.',
  },
  {
    badge: 'fake_discount', titulo: 'Descuento dudoso', positiva: false, orden: null,
    frase: 'El precio tachado no coincide con el historial.',
    listado: 'con un precio tachado que no coincide con el historial.',
  },
];

export const SENALES_POSITIVAS = SENALES.filter(s => s.positiva);
export const SENALES_OTRAS = SENALES.filter(s => !s.positiva);

const POR_BADGE = new Map(SENALES.map(s => [s.badge, s]));

export function senalDe(badge) {
  return POR_BADGE.get(badge) ?? null;
}

export const ORDENES = {
  baja_historica: { opcion: 'Mayor baja primero', detalle: 'Ordenado por la baja más grande' },
  desc_pct: { opcion: 'Mayor descuento primero', detalle: 'Ordenado por el descuento más grande' },
  mercado_asc: { opcion: 'Más barato que el mercado primero', detalle: 'Ordenado por lo más barato contra el mercado' },
  precio_asc: { opcion: 'Menor precio primero', detalle: 'Ordenado por menor precio' },
  precio_desc: { opcion: 'Mayor precio primero', detalle: 'Ordenado por mayor precio' },
};

export function ordenPorDefecto(badge) {
  return senalDe(badge)?.orden ?? 'precio_asc';
}

export function opcionesDeOrden(badge) {
  return [...new Set([ordenPorDefecto(badge), 'precio_asc', 'precio_desc'])];
}

export function ordenDeQuery(searchParams, badge) {
  const pedido = searchParams.get('orden');
  return opcionesDeOrden(badge).includes(pedido) ? pedido : ordenPorDefecto(badge);
}

export function rubroDeQuery(searchParams) {
  const rubro = searchParams.get('rubro') || '';
  return RUBRO_KEYS.includes(rubro) ? rubro : '';
}

export function rutaOportunidades(rubro, badge, orden) {
  const base = badge ? `${RUTA_OPORTUNIDADES}/${badge}` : RUTA_OPORTUNIDADES;
  const query = new URLSearchParams();
  if (rubro) query.set('rubro', rubro);
  if (orden) query.set('orden', orden);
  const texto = query.toString();
  return texto ? `${base}?${texto}` : base;
}

const normalizar = t => (t || '').normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().replace(/\s+/g, ' ').trim();

const claveNombreSitio = p => `${normalizar(p.nombre)}|${normalizar(p.sitio)}`;

function badgesDe(p) {
  if (p?.ml?.badges?.length) return p.ml.badges;
  return p?.ml?.badge ? [p.ml.badge] : [];
}

export function senalesPositivas(p) {
  const presentes = badgesDe(p);
  return SENALES_POSITIVAS.filter(s => presentes.includes(s.badge));
}

export function ahorro(p) {
  const rebajado = p?.precioOrig > p?.precio && p.precio >= 0;
  return p?.ml?.ofertaReal && rebajado ? p.precioOrig - p.precio : null;
}

function comparar(a, b) {
  if (a < b) return -1;
  return a > b ? 1 : 0;
}

function unicosPorUrl(productos) {
  const vistos = new Set();
  const out = [];
  for (const p of productos || []) {
    if (!p?.url || vistos.has(p.url)) continue;
    vistos.add(p.url);
    out.push(p);
  }
  return out;
}

export function elegirDestacados(productos, max = 5) {
  const candidatos = unicosPorUrl(productos)
    .map(p => ({ p, n: senalesPositivas(p).length, ahorro: ahorro(p) ?? 0 }))
    .filter(c => c.n >= 2)
    .sort((a, b) => (b.n - a.n) || (b.ahorro - a.ahorro) || comparar(a.p.url, b.p.url));
  const categorias = new Set();
  const nombres = new Set();
  const elegidos = [];
  for (const { p } of candidatos) {
    if (elegidos.length === max) break;
    const categoria = p.categoria || p.url;
    const clave = claveNombreSitio(p);
    if (categorias.has(categoria) || nombres.has(clave)) continue;
    categorias.add(categoria);
    nombres.add(clave);
    elegidos.push(p);
  }
  return elegidos;
}

export function armarFila(productos, { excluir = [], yaMostrados = [], max = 10, porCategoria = 2 } = {}) {
  const urls = new Set(excluir.map(p => p.url));
  const vistos = new Set(excluir.map(claveNombreSitio));
  const mostrados = new Set(yaMostrados.map(claveNombreSitio));
  const cuenta = new Map();
  const fila = [];
  const saltados = [];
  const repetidos = [];
  for (const p of productos || []) {
    const clave = claveNombreSitio(p);
    if (urls.has(p.url) || vistos.has(clave)) continue;
    vistos.add(clave);
    if (mostrados.has(clave)) {
      repetidos.push(p);
      continue;
    }
    const categoria = p.categoria || '';
    const usados = cuenta.get(categoria) ?? 0;
    if (usados >= porCategoria) {
      saltados.push(p);
      continue;
    }
    cuenta.set(categoria, usados + 1);
    fila.push(p);
  }
  return [...fila, ...saltados, ...repetidos].slice(0, max);
}

const COLOR_POSITIVO = 'var(--sem-positive)';

export function lineaSenal(p, senalDeLaSeccion) {
  const ahorrado = ahorro(p);
  if (ahorrado !== null) return { clave: 'ahorro', etiqueta: `Ahorrás ${dinero(ahorrado)}`, color: COLOR_POSITIVO };
  const otra = senalesPositivas(p).find(s => s.badge !== senalDeLaSeccion);
  return otra ? { clave: otra.badge, etiqueta: otra.titulo, color: COLOR_POSITIVO } : null;
}

export function porcentajeDelTotal(cantidad, total) {
  return total > 0 && cantidad >= 0 ? (cantidad / total) * 100 : null;
}

export function etiquetaDelTotal(cantidad, total) {
  const pct = porcentajeDelTotal(cantidad, total);
  if (pct === null) return null;
  const redondeado = Math.round(pct);
  if (redondeado === 0 && cantidad > 0) return 'menos del 1% del total';
  return `${redondeado}% del total`;
}
