import { BADGE_META, SEÑAL_CONFIG, SEÑALES_CONFIABLES, sinEmoji } from './colors';
import { fechaCorta } from './fechas';
import { esSinStock } from './stock';

const BADGES_PRIORITARIOS = ['above_market', 'all_time_low', 'below_market', 'verified_deal', 'price_dropping'];
const BADGES_SECUNDARIOS = ['trending'];

function badgesDe(ml) {
  if (ml?.badges?.length) return ml.badges;
  return ml?.badge ? [ml.badge] : [];
}

function deBadge(clave) {
  const meta = BADGE_META[clave];
  return meta ? { clave, etiqueta: sinEmoji(meta.label), color: meta.color } : null;
}

function colorSenal(clave, borde) {
  if (clave === 'comprar_ahora') return 'var(--sem-positive)';
  return borde === 'var(--bd)' ? 'var(--t3)' : borde;
}

export function deSenal(clave) {
  if (!SEÑALES_CONFIABLES.includes(clave)) return null;
  const { label, border } = SEÑAL_CONFIG[clave];
  return { clave, etiqueta: sinEmoji(label), color: colorSenal(clave, border) };
}

function primerBadge(presentes, orden) {
  const clave = orden.find(k => presentes.includes(k));
  return clave ? deBadge(clave) : null;
}

export function veredicto(p) {
  if (esSinStock(p)) {
    const visto = fechaCorta(p.vistoEnStockAt);
    return visto ? { clave: 'sin_stock', etiqueta: `Visto con stock el ${visto}`, color: 'var(--t4)' } : null;
  }
  const presentes = badgesDe(p?.ml);
  return primerBadge(presentes, BADGES_PRIORITARIOS)
    ?? deSenal(p?.senal?.senal)
    ?? primerBadge(presentes, BADGES_SECUNDARIOS);
}
