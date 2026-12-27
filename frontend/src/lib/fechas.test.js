import { describe, it, expect } from 'vitest';
import { parseFechaApi, formatFecha, formatFechaHora, fechaHoraCercana } from './fechas';

describe('parseFechaApi', () => {
  it('parses the UTC ISO-8601 the API emits now', () => {
    const d = parseFechaApi('2026-08-11T20:15:00Z');
    expect(d).toBeInstanceOf(Date);
    expect(d.toISOString()).toBe('2026-08-11T20:15:00.000Z');
  });

  it('still parses the legacy space-separated format', () => {
    const d = parseFechaApi('2026-08-11 20:15:00');
    expect(d).toBeInstanceOf(Date);
    expect(d.getFullYear()).toBe(2026);
  });

  it('parses an offset-less local ISO string as local time', () => {
    const d = parseFechaApi('2026-08-11T20:15:00');
    expect(d.getHours()).toBe(20);
  });

  it('returns null for empty, null and unparseable values instead of Invalid Date', () => {
    expect(parseFechaApi(null)).toBeNull();
    expect(parseFechaApi('')).toBeNull();
    expect(parseFechaApi('—')).toBeNull();
  });
});

describe('formatFecha / formatFechaHora', () => {
  it('formats a UTC instant in the local timezone', () => {
    const esperado = new Date('2026-08-11T20:15:00Z');
    expect(formatFecha('2026-08-11T20:15:00Z'))
      .toBe(esperado.toLocaleDateString('es-AR', { day: '2-digit', month: '2-digit', year: 'numeric' }));
  });

  it('renders a dash for a missing value, never "Invalid Date"', () => {
    expect(formatFecha(null)).toBe('—');
    expect(formatFechaHora(undefined)).toBe('—');
    expect(formatFechaHora('nada de esto es una fecha')).toBe('—');
  });

  it('includes the time, and never leaks the raw wire format', () => {
    const salida = formatFechaHora('2026-08-11T20:15:00Z');
    expect(salida).not.toContain('T');
    expect(salida).not.toContain('Z');
    expect(salida).toMatch(/\d{2}:\d{2}/);
  });
});

describe('fechaHoraCercana', () => {
  const ahora = new Date(2026, 2, 1, 0, 30);

  it.each([
    [new Date(2026, 2, 1, 0, 5), 'Hoy 00:05'],
    [new Date(2026, 1, 28, 23, 50), 'Ayer 23:50'],
    [new Date(2026, 1, 27, 4, 12), '27/02/2026 04:12'],
  ])('names the day by the calendar, not by elapsed hours', (fecha, esperado) => {
    expect(fechaHoraCercana(fecha.toISOString(), ahora)).toBe(esperado);
  });

  it('returns null without a date', () => {
    expect(fechaHoraCercana(undefined, ahora)).toBeNull();
  });
});
