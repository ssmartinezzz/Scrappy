import { describe, expect, it } from 'vitest';
import { agruparPromos, condicionDeTexto, textoPromoCorta, textoPromoLarga, vigenciaTexto } from './promos';

describe('textoPromoCorta (mejorPromo de una fila del catálogo)', () => {
  it('descuento: "15% con Transferencia"', () => {
    expect(textoPromoCorta({ medio: 'Transferencia', red: null, tipo: 'descuento', cuotas: null, pct: 15 }))
      .toBe('15% con Transferencia');
  });
  it('cuotas sin interés con red: "12 cuotas sin interés con Santander Visa"', () => {
    expect(textoPromoCorta({ medio: 'Santander', red: 'Visa', tipo: 'cuotas_sin_interes', cuotas: 12, pct: null }))
      .toBe('12 cuotas sin interés con Santander Visa');
  });
  it('cuotas sin red: no inventa una red', () => {
    expect(textoPromoCorta({ medio: 'Mercado Pago', red: null, tipo: 'cuotas_sin_interes', cuotas: 6, pct: null }))
      .toBe('6 cuotas sin interés con Mercado Pago');
  });
  it('un pct decimal usa coma es-AR', () => {
    expect(textoPromoCorta({ medio: 'Galicia', red: null, tipo: 'descuento', cuotas: null, pct: 7.5 }))
      .toBe('7,5% con Galicia');
  });
  it('sin promo o tipo desconocido: cadena vacía (abstención)', () => {
    expect(textoPromoCorta(undefined)).toBe('');
    expect(textoPromoCorta({ medio: 'X', tipo: 'recargo', pct: 5 })).toBe('');
  });
});

describe('textoPromoLarga (promo completa del detalle)', () => {
  const base = { sitio: 'S', medio: { nombre: 'Santander', tipo: 'banco' }, red: { nombre: 'Visa' },
    alcance: 'sitio', vigenciaDesde: null, vigenciaHasta: null };
  it('cuotas', () => {
    expect(textoPromoLarga({ ...base, tipo: 'cuotas_sin_interes', cuotas: 12, pct: null }))
      .toBe('12 cuotas sin interés');
  });
  it('una sola cuota se dice en singular', () => {
    expect(textoPromoLarga({ ...base, tipo: 'cuotas_sin_interes', cuotas: 1, pct: null }))
      .toBe('1 cuota sin interés');
  });
  it('descuento y recargo', () => {
    expect(textoPromoLarga({ ...base, tipo: 'descuento', cuotas: null, pct: 15 })).toBe('15% de descuento');
    expect(textoPromoLarga({ ...base, tipo: 'recargo', cuotas: null, pct: 10 })).toBe('10% de recargo');
  });
});

describe('vigenciaTexto', () => {
  it('sin fechas: null', () => {
    expect(vigenciaTexto({ vigenciaDesde: null, vigenciaHasta: null })).toBeNull();
  });
  it('sólo hasta', () => {
    expect(vigenciaTexto({ vigenciaDesde: null, vigenciaHasta: '2026-11-30' })).toBe('Hasta el 30/11');
  });
  it('sólo desde', () => {
    expect(vigenciaTexto({ vigenciaDesde: '2026-11-03', vigenciaHasta: null })).toBe('Desde el 3/11');
  });
  it('ventana', () => {
    expect(vigenciaTexto({ vigenciaDesde: '2026-11-03', vigenciaHasta: '2026-11-30' })).toBe('Del 3/11 al 30/11');
  });
});

describe('condicionDeTexto (textoFuente real de las promos)', () => {
  it.each([
    ['20% de reintegro (tope $10.000 por compra) con Go Cuotas, los jueves', 'Los jueves · Tope $10.000 por compra'],
    ['20% de reintegro (tope $20.000 por compra) con MODO (Visa, Mastercard y American Express), los martes, jueves y domingos',
      'Los martes, jueves y domingos · Tope $20.000 por compra'],
    ['12 cuotas sin interés con Macro (Visa, Mastercard y American Express), los miércoles y sábados', 'Los miércoles y sábados'],
    ['6 cuotas sin interés con Santander (Visa, Mastercard y American Express)', null],
    ['1 y 3 cuotas sin interés, 5 cuotas al 4,85% con Naranja X (Naranja)', null],
    ['15% OFF en efectivo5% OFF en transferencia', null],
    ['Tiendanube price_with_payment_discount: wire_transfer', null],
    ['3 cuotas sin interes', null],
    [null, null],
    [undefined, null],
  ])('%j -> %j', (texto, esperado) => {
    expect(condicionDeTexto(texto)).toBe(esperado);
  });

  it('no toma un tope sin monto claro', () => {
    expect(condicionDeTexto('con tope por compra')).toBeNull();
  });
});

describe('agruparPromos', () => {
  const promo = (o) => ({
    sitio: 'T', medio: { nombre: 'Macro', tipo: 'banco' }, red: { nombre: 'Visa' },
    tipo: 'cuotas_sin_interes', cuotas: 12, pct: null, alcance: 'sitio',
    vigenciaDesde: null, vigenciaHasta: null, textoFuente: null, ...o,
  });
  const descuento = (medio, pct, o = {}) =>
    promo({ medio: { nombre: medio, tipo: 'medio' }, red: null, tipo: 'descuento', cuotas: null, pct, ...o });

  it('sin promos o con filas sin texto: lista vacía', () => {
    expect(agruparPromos([])).toEqual([]);
    expect(agruparPromos(undefined)).toEqual([]);
    expect(agruparPromos([promo({ tipo: 'otro' })])).toEqual([]);
  });

  it('las variantes de red del mismo medio colapsan en una sola fila con sus redes', () => {
    const grupos = agruparPromos([
      promo({ red: { nombre: 'Visa' } }),
      promo({ red: { nombre: 'Mastercard' } }),
      promo({ red: { nombre: 'Visa' } }),
    ]);
    expect(grupos).toHaveLength(1);
    expect(grupos[0].n).toBe(3);
    expect(grupos[0].medios).toEqual([{ nombre: 'Macro', redes: ['Visa', 'Mastercard'], condicion: null }]);
  });

  it('cuotas con el mismo número se unen aunque cambie el medio', () => {
    const grupos = agruparPromos([promo({}), promo({ medio: { nombre: 'Santander', tipo: 'banco' } })]);
    expect(grupos).toHaveLength(1);
    expect(grupos[0].cifra).toBe('12');
    expect(grupos[0].titulo).toBe('Cuotas sin interés');
    expect(grupos[0].medios.map(m => m.nombre)).toEqual(['Macro', 'Santander']);
  });

  it('un mismo porcentaje con medios distintos son ofertas distintas', () => {
    const grupos = agruparPromos([descuento('GOcuotas', 20), descuento('MODO', 20)]);
    expect(grupos).toHaveLength(2);
    expect(grupos.map(g => g.medios[0].nombre)).toEqual(['GOcuotas', 'MODO']);
  });

  it('descuentos por pct desc, luego cuotas por cantidad desc, recargos al final', () => {
    const grupos = agruparPromos([
      promo({ cuotas: 3 }),
      descuento('Transferencia', 5, { tipo: 'recargo' }),
      descuento('MODO', 10),
      promo({ cuotas: 12 }),
      descuento('GOcuotas', 20),
    ]);
    expect(grupos.map(g => `${g.tipo}:${g.cifra}`)).toEqual([
      'descuento:20%', 'descuento:10%', 'cuotas_sin_interes:12', 'cuotas_sin_interes:3', 'recargo:5%',
    ]);
  });

  it('dice "reintegro" sólo cuando el texto fuente lo dice', () => {
    const [conReintegro] = agruparPromos([descuento('GOcuotas', 20, { textoFuente: '20% de reintegro con Go Cuotas' })]);
    const [sinReintegro] = agruparPromos([descuento('Transferencia', 15, { textoFuente: '15% OFF en transferencia' })]);
    expect(conReintegro.titulo).toBe('De reintegro con GOcuotas');
    expect(sinReintegro.titulo).toBe('De descuento con Transferencia');
  });

  it('la condición sale de textoFuente y sólo si todas las variantes coinciden', () => {
    const texto = '12 cuotas sin interés con Macro, los miércoles y sábados';
    const [iguales] = agruparPromos([promo({ textoFuente: texto }), promo({ red: { nombre: 'Mastercard' }, textoFuente: texto })]);
    expect(iguales.medios[0].condicion).toBe('Los miércoles y sábados');
    const [mezcladas] = agruparPromos([promo({ textoFuente: texto }), promo({ red: { nombre: 'Mastercard' }, textoFuente: null })]);
    expect(mezcladas.medios[0].condicion).toBeNull();
  });

  it('suma la vigencia a la condición cuando existe', () => {
    const [grupo] = agruparPromos([promo({ textoFuente: 'x los jueves', vigenciaHasta: '2026-11-30' })]);
    expect(grupo.medios[0].condicion).toBe('Los jueves · Hasta el 30/11');
  });
});
