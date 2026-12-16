import { describe, expect, it } from 'vitest';
import { BADGE_META, SEÑAL_CONFIG, sinEmoji } from './colors';
import { veredicto } from './veredicto';

const producto = (ml, extra = {}) => ({ ml, ...extra });

describe('sinEmoji', () => {
  it('quita el emoji inicial y deja el texto', () => {
    expect(sinEmoji('🏆 Mínimo histórico')).toBe('Mínimo histórico');
    expect(sinEmoji('⚠️ Descuento dudoso')).toBe('Descuento dudoso');
    expect(sinEmoji('Sin emoji')).toBe('Sin emoji');
    expect(sinEmoji(undefined)).toBe('');
  });
});

describe('veredicto', () => {
  it('las etiquetas salen de BADGE_META sin su emoji', () => {
    expect(veredicto(producto({ badges: ['all_time_low'] }))).toMatchObject({
      clave: 'all_time_low', etiqueta: 'Mínimo histórico', color: BADGE_META.all_time_low.color,
    });
  });

  it('prioridad de badges: caro vs mercado, mínimo, bajo mercado, verificado, bajando', () => {
    const orden = ['above_market', 'all_time_low', 'below_market', 'verified_deal', 'price_dropping'];
    for (let i = 0; i < orden.length; i++) {
      const presentes = orden.slice(i).reverse();
      expect(veredicto(producto({ badges: presentes })).clave).toBe(orden[i]);
    }
  });

  it('usa ml.badge cuando no hay lista', () => {
    expect(veredicto(producto({ badge: 'below_market' })).clave).toBe('below_market');
  });

  it('una señal confiable gana sobre en demanda', () => {
    const v = veredicto(producto({ badges: ['trending'] }, { senal: { senal: 'buen_momento', scoreCompra: 70 } }));
    expect(v.clave).toBe('buen_momento');
    expect(v.etiqueta).toBe(sinEmoji(SEÑAL_CONFIG.buen_momento.label));
  });

  it('un badge prioritario gana sobre la señal', () => {
    const v = veredicto(producto({ badges: ['price_dropping'] }, { senal: { senal: 'caro' } }));
    expect(v.clave).toBe('price_dropping');
  });

  it('en demanda sólo aparece sin nada mejor', () => {
    expect(veredicto(producto({ badges: ['trending'] })).clave).toBe('trending');
  });

  it('descuento dudoso, sin_datos y señales desconocidas no dan veredicto', () => {
    expect(veredicto(producto({ badges: ['fake_discount'] }))).toBeNull();
    expect(veredicto(producto({}, { senal: { senal: 'sin_datos' } }))).toBeNull();
    expect(veredicto(producto({}, { senal: { senal: 'inventada' } }))).toBeNull();
    expect(veredicto({})).toBeNull();
  });

  it('precio normal no usa el color de borde como texto', () => {
    expect(veredicto(producto({}, { senal: { senal: 'precio_normal' } })).color).toBe('var(--t3)');
  });

  it('sin stock manda sobre todo: fecha o nada', () => {
    const base = { stock: 'sin_stock', senal: { senal: 'caro' } };
    expect(veredicto(producto({ badges: ['all_time_low'] }, { ...base, vistoEnStockAt: '2026-12-03T15:00:00Z' })))
      .toMatchObject({ clave: 'sin_stock', etiqueta: 'Visto con stock el 3/12' });
    expect(veredicto(producto({ badges: ['all_time_low'] }, base))).toBeNull();
  });
});
