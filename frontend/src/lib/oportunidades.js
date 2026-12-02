import { RUBRO_KEYS } from './rubros';

export const EXCLUIR_CATEGORIAS = ['Otros', 'Alimentos'];

export const RUTA_OPORTUNIDADES = '/analisis/oportunidades';

export function rubroDeQuery(searchParams) {
  const rubro = searchParams.get('rubro') || '';
  return RUBRO_KEYS.includes(rubro) ? rubro : '';
}

export function rutaOportunidades(rubro, badge) {
  const base = badge ? `${RUTA_OPORTUNIDADES}/${badge}` : RUTA_OPORTUNIDADES;
  return rubro ? `${base}?rubro=${encodeURIComponent(rubro)}` : base;
}

const normalizar = t => (t || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/\s+/g, ' ').trim();

export function unicosPorNombreYSitio(productos, max) {
  const vistos = new Set();
  const out = [];
  for (const p of productos || []) {
    const clave = `${normalizar(p.nombre)}|${normalizar(p.sitio)}`;
    if (vistos.has(clave)) continue;
    vistos.add(clave);
    out.push(p);
    if (out.length === max) break;
  }
  return out;
}
