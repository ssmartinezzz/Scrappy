export const SEMANTIC = {
  positive: 'var(--sem-positive)',
  negative: 'var(--sem-negative)',
  warn:     'var(--sem-warn)',
  oferta:   'var(--sem-oferta)',
  trend:    'var(--sem-trend)',
  gym:      'var(--sem-gym)',
  pack:     'var(--sem-pack)',
};

export const BADGE_META = {
  all_time_low:   { label: '🏆 Mínimo histórico',          color: SEMANTIC.warn,     tier: 'positive' },
  below_market:   { label: '💚 Por debajo del mercado',    color: SEMANTIC.positive, tier: 'positive' },
  verified_deal:  { label: '✅ Descuento verificado',      color: SEMANTIC.oferta,   tier: 'positive' },
  trending:       { label: '🔥 En demanda',                color: SEMANTIC.trend,    tier: 'neutral'  },
  price_dropping: { label: '📉 Bajando de precio',         color: SEMANTIC.positive, tier: 'positive' },
  above_market:   { label: '📈 Caro vs. mercado',          color: SEMANTIC.negative, tier: 'warning'  },
  fake_discount:  { label: '⚠️ Descuento dudoso',          color: 'var(--t4)',       tier: 'warning'  },
};

export const BADGE_LABELS = Object.fromEntries(
  Object.entries(BADGE_META).map(([k, v]) => [k, v.label]));
export const BADGE_COLORS = Object.fromEntries(
  Object.entries(BADGE_META).map(([k, v]) => [k, v.color]));

export const SEG_COLORS = {
  budget:   SEMANTIC.positive,
  standard: 'var(--p)',
  premium:  SEMANTIC.warn,
  luxury:   SEMANTIC.negative,
};

export const TIPO_META = {
  valor:   { icon: '🥇', color: SEMANTIC.positive, label: 'Mejor precio/calidad' },
  premium: { icon: '💎', color: SEMANTIC.warn,     label: 'Premium accesible'    },
  histLow: { icon: '🏆', color: SEMANTIC.oferta,   label: 'Mínimo histórico'    },
  oferta:  { icon: '🔥', color: SEMANTIC.trend,    label: 'Oferta real'         },
  top:     { icon: '✨', color: SEMANTIC.positive, label: 'Buena compra'        },
};

export const SEÑAL_CONFIG = {
  comprar_ahora:    { bg: 'color-mix(in srgb, var(--sem-trend) 15%, transparent)',    border: SEMANTIC.trend,    icon: '🔥', label: 'Comprar ahora' },
  muy_buen_momento: { bg: 'color-mix(in srgb, var(--sem-positive) 15%, transparent)', border: SEMANTIC.positive, icon: '✅', label: 'Muy buen momento' },
  buen_momento:     { bg: 'color-mix(in srgb, var(--sem-positive) 10%, transparent)', border: SEMANTIC.positive, icon: '👍', label: 'Buen momento' },
  precio_normal:    { bg: 'color-mix(in srgb, var(--p) 8%, transparent)',             border: 'var(--bd)',       icon: '📊', label: 'Precio normal' },
  esperar:          { bg: 'color-mix(in srgb, var(--sem-warn) 12%, transparent)',     border: SEMANTIC.warn,     icon: '⚠️', label: 'Esperar' },
  caro:             { bg: 'color-mix(in srgb, var(--sem-negative) 12%, transparent)', border: SEMANTIC.negative, icon: '❌', label: 'Caro históricamente' },
  sin_datos:        { bg: 'var(--s3)',                                                border: 'var(--bd)',       icon: '📉', label: 'Sin historial aún' },
};

export const SEÑALES_CONFIABLES = Object.keys(SEÑAL_CONFIG).filter(k => k !== 'sin_datos');

export function scoreColor(scoreCompra) {
  if (scoreCompra >= 70) return SEMANTIC.positive;
  if (scoreCompra >= 40) return SEMANTIC.warn;
  return SEMANTIC.negative;
}

export const FINANCIACION_CONFIG = {
  conviene_cuotas:   { bg: 'color-mix(in srgb, var(--p) 15%, transparent)',  border: 'var(--p)',  icon: '💳', label: 'Conviene en cuotas' },
  indistinto:        { bg: 'color-mix(in srgb, var(--t4) 12%, transparent)', border: 'var(--t4)', icon: '⚖️', label: 'Indistinto' },
  conviene_contado:  { bg: 'color-mix(in srgb, var(--p2) 15%, transparent)', border: 'var(--p2)', icon: '💵', label: 'Conviene al contado' },
  sin_preset_activo: { bg: 'var(--s3)',                                     border: 'var(--bd)', icon: '➖', label: 'Sin preset activo' },
};

export const FINANCIACION_SEÑALES_CONFIABLES = Object.keys(FINANCIACION_CONFIG)
  .filter(k => k !== 'sin_preset_activo');

export function gaugeColor(pct) {
  if (pct <= 33) return SEMANTIC.positive;
  if (pct <= 66) return SEMANTIC.warn;
  return SEMANTIC.negative;
}

export function sinEmoji(texto) {
  return (texto ?? '').replace(/^[^\p{L}\p{N}]+/u, '');
}
