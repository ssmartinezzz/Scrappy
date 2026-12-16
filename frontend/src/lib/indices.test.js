import { describe, expect, it } from 'vitest';
import {
  costoHoy, diaBarraMes, diaYMesCorto, esHoy, extremoDeUltimaVariacion, frasePrecioDolar, mesLargo, mesYAnio,
  partesDeFecha, pesos, porcentaje, porcentajeConSigno, puntosDeLinea, tieneDolar, tieneInflacion, variacionesMensuales,
} from './indices';

const niveles = (...valores) => valores.map((valor, i) => ({ fecha: `2026-${String(i + 1).padStart(2, '0')}-28`, valor }));

describe('variacionesMensuales', () => {
  it('turns 13 levels into 12 monthly changes dated at the later level', () => {
    const ultimos = niveles(100, 110, 110, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99);
    const v = variacionesMensuales(ultimos);
    expect(v).toHaveLength(12);
    expect(v[0].pct).toBeCloseTo(10);
    expect(v[0].fecha).toBe('2026-02-28');
    expect(v[1].pct).toBeCloseTo(0);
    expect(v[2].pct).toBeCloseTo(-10);
  });

  it('abstains on missing, short or invalid input', () => {
    expect(variacionesMensuales(null)).toEqual([]);
    expect(variacionesMensuales(niveles(100))).toEqual([]);
    expect(variacionesMensuales([{ fecha: '2026-01-31', valor: 10 }, { fecha: '2026-02-28', valor: null }])).toEqual([]);
    expect(variacionesMensuales([{ fecha: '2026-01-31', valor: 0 }, { fecha: '2026-02-28', valor: 5 }])).toEqual([]);
  });
});

describe('extremoDeUltimaVariacion', () => {
  const serie = pcts => pcts.map((pct, i) => ({ fecha: `2026-${i + 1}-01`, pct }));
  const base = [3, 3.4, 2.9, 2.5, 2.1, 2.2, 2, 1.9, 2, 2.3, 2.1];

  it('says the lowest when the last is the strict minimum of 12', () => {
    expect(extremoDeUltimaVariacion(serie([...base, 1.5]))).toBe('la más baja en 12 meses');
  });

  it('says the highest when the last is the strict maximum of 12', () => {
    expect(extremoDeUltimaVariacion(serie([...base, 3.5]))).toBe('la más alta en 12 meses');
  });

  it('is null on a tie with the extreme, in the middle, or with fewer than 12', () => {
    expect(extremoDeUltimaVariacion(serie([...base, 1.9]))).toBeNull();
    expect(extremoDeUltimaVariacion(serie([...base, 2.4]))).toBeNull();
    expect(extremoDeUltimaVariacion(serie([1, 2, 3]))).toBeNull();
    expect(extremoDeUltimaVariacion(null)).toBeNull();
  });

  it('only looks at the last 12 of a longer series', () => {
    expect(extremoDeUltimaVariacion(serie([9, ...base, 1.5]))).toBe('la más baja en 12 meses');
  });
});

describe('costoHoy', () => {
  it('prices 100000 a year ago at today\'s level', () => {
    expect(costoHoy(31.864990067564356)).toBeCloseTo(131864.99, 1);
    expect(costoHoy(0)).toBe(100000);
  });

  it('is null when the year-over-year is missing', () => {
    expect(costoHoy(null)).toBeNull();
    expect(costoHoy(undefined)).toBeNull();
    expect(costoHoy(Number.NaN)).toBeNull();
  });
});

describe('dates are read from their parts, never through Date', () => {
  it('keeps the day for a string that new Date would shift back in UTC-3', () => {
    expect(partesDeFecha('2026-11-30')).toEqual({ anio: 2026, mes: 11, dia: 30 });
    expect(diaBarraMes('2026-12-16')).toBe('16/12');
    expect(diaYMesCorto('2026-12-04')).toBe('4 dic');
    expect(mesLargo('2026-11-30')).toBe('noviembre');
    expect(mesYAnio('2026-03-31')).toBe('marzo de 2026');
  });

  it('rejects what is not a date', () => {
    expect(partesDeFecha('')).toBeNull();
    expect(partesDeFecha('2026-13-01')).toBeNull();
    expect(mesLargo(null)).toBeNull();
  });

  it('compares with today by parts', () => {
    expect(esHoy('2026-12-16', new Date(2026, 11, 16, 23, 59))).toBe(true);
    expect(esHoy('2026-12-15', new Date(2026, 11, 16))).toBe(false);
  });
});

describe('formatting', () => {
  it('rounds floats to one decimal in es-AR', () => {
    expect(porcentaje(1.4999996)).toBe('1,5');
    expect(porcentajeConSigno(4.761904761904762)).toBe('+4,8%');
    expect(porcentajeConSigno(-2.04)).toBe('−2,0%');
    expect(porcentajeConSigno(0.01)).toBe('0,0%');
    expect(porcentaje(null)).toBeNull();
    expect(pesos(1650)).toBe('$1.650');
    expect(pesos(undefined)).toBeNull();
  });

  it('words the dollar move', () => {
    expect(frasePrecioDolar(4.76)).toBe('subió 4,8% en un mes');
    expect(frasePrecioDolar(-1.2)).toBe('bajó 1,2% en un mes');
    expect(frasePrecioDolar(0)).toBe('sin cambios en un mes');
    expect(frasePrecioDolar(null)).toBeNull();
  });
});

describe('abstention', () => {
  it('treats sin_datos and missing values as absent', () => {
    expect(tieneInflacion({ confianza: 'observado', variacionMensual: 1.5 })).toBe(true);
    expect(tieneInflacion({ confianza: 'sin_datos', variacionMensual: 1.5 })).toBe(false);
    expect(tieneInflacion({ confianza: 'observado', variacionMensual: null })).toBe(false);
    expect(tieneInflacion(undefined)).toBe(false);
    expect(tieneDolar({ confianza: 'extrapolado', ultimoValor: 1650 })).toBe(true);
    expect(tieneDolar({ confianza: 'observado', ultimoValor: null })).toBe(false);
  });
});

describe('puntosDeLinea', () => {
  it('maps the series to 0-100 on both axes with the maximum on top', () => {
    const p = puntosDeLinea([{ valor: 10 }, { valor: 20 }, { valor: 15 }]);
    expect(p).toEqual([{ x: 0, y: 100 }, { x: 50, y: 0 }, { x: 100, y: 50 }]);
  });

  it('draws a flat series in the middle and nothing for too little data', () => {
    expect(puntosDeLinea([{ valor: 5 }, { valor: 5 }]).map(p => p.y)).toEqual([50, 50]);
    expect(puntosDeLinea([{ valor: 5 }])).toEqual([]);
    expect(puntosDeLinea([{ valor: 5 }, { valor: null }])).toEqual([]);
  });
});
