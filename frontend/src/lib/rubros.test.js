import { describe, it, expect } from 'vitest';
import { RUBROS, RUBRO_KEYS, rubroLabel } from './rubros';

describe('RUBROS', () => {
  it('incluye el rubro vacío como "todos" y los rubros reales', () => {
    expect(RUBRO_KEYS).toEqual(['', 'indumentaria', 'tecnologia', 'suplementos', 'oficina', 'construccion', 'hogar', 'deporte', 'juguetes', 'libros', 'belleza', 'electrodomesticos', 'celulares']);
  });

  it('el primero es el neutro: sin clave, para no filtrar nada', () => {
    expect(RUBROS[0].key).toBe('');
  });

  it('cada rubro tiene clave, ícono y etiqueta', () => {
    for (const r of RUBROS) {
      expect(typeof r.key).toBe('string');
      expect(r.icon).toBeTruthy();
      expect(r.label).toBeTruthy();
    }
  });

  it('las claves coinciden EXACTAMENTE con las de la tabla rubro', () => {
    const conValor = RUBRO_KEYS.filter(Boolean);
    expect(conValor).toEqual(['indumentaria', 'tecnologia', 'suplementos', 'oficina', 'construccion', 'hogar', 'deporte', 'juguetes', 'libros', 'belleza', 'electrodomesticos', 'celulares']);
  });

  it('rubroLabel devuelve la etiqueta, y la clave cruda si no la conoce', () => {
    expect(rubroLabel('oficina')).toBe('Oficina');
    expect(rubroLabel('indumentaria')).toBe('Indumentaria');
    expect(rubroLabel('')).toBe('Todos');
    expect(rubroLabel('inexistente')).toBe('inexistente');
  });
});
