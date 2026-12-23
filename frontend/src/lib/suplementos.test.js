import { describe, expect, it } from 'vitest';
import { PASTEL_GRUPO, pastelDeGrupo } from './pasteles';
import {
  agrupar, alternar, anotarVistos, asomar, nombreConCantidad, presentacion, textoDeArmado,
} from './suplementos';

describe('presentacion', () => {
  it('cambia sólo lo que se muestra', () => {
    expect(presentacion('Mermelada / Dulce')).toMatchObject({ chip: 'Dulces y mermeladas', envase: 'pote' });
    expect(presentacion('Proteína en Polvo')).toMatchObject({ chip: 'En polvo', corto: 'Proteína', nombre: 'Proteína en polvo' });
    expect(presentacion('Bebida Proteica')).toMatchObject({ nombre: 'Proteína para tomar', envase: 'botella' });
  });

  it('un tipo desconocido usa su nombre y un pote', () => {
    expect(presentacion('Hongos')).toEqual({ chip: 'Hongos', corto: 'Hongos', nombre: 'Hongos', fila: 'Hongos', envase: 'pote' });
  });
});

describe('agrupar', () => {
  it('respeta el orden de la API, deja Otros al final y saca los vacíos', () => {
    const grupos = agrupar([
      { tipo: 'Hongos', grupo: null, cantidad: 1 },
      { tipo: 'Creatina', grupo: 'Fuerza', cantidad: null },
      { tipo: 'Rara', grupo: 'Inventado' },
      { tipo: 'Magnesio', grupo: 'Recuperación', cantidad: 0 },
    ]);

    expect(grupos.map(g => [g.titulo, g.tipos.map(t => t.tipo)]))
      .toEqual([['Fuerza', ['Creatina']], ['Otros', ['Hongos', 'Rara']]]);
    expect(grupos[0].pastel).toBe(PASTEL_GRUPO.Fuerza);
    expect(grupos[1].pastel).toBe(pastelDeGrupo(null));
    expect(grupos[1].tipos[1].cantidad).toBeNull();
  });
});

describe('selección y textos', () => {
  it('alternar agrega al final y saca', () => {
    expect(alternar(['a', 'b'], 'c')).toEqual(['a', 'b', 'c']);
    expect(alternar(['a', 'b'], 'a')).toEqual(['b']);
  });

  it('nombra la cantidad sólo si se conoce', () => {
    expect(nombreConCantidad({ nombre: 'Zinc', cantidad: 3 })).toBe('Zinc, 3');
    expect(nombreConCantidad({ nombre: 'Zinc', cantidad: null })).toBe('Zinc');
  });

  it('cuenta en el botón', () => {
    expect(textoDeArmado(0)).toBe('Armar stack');
    expect(textoDeArmado(5)).toBe('Armar stack con 5');
  });

  it('reinicia los vistos de un tipo cuando el servidor repite', () => {
    const vistos = anotarVistos({ Creatina: ['u1', 'u2'] }, [{ tipo: 'Creatina', url: 'u1' }, { tipo: 'Zinc', url: '' }]);
    expect(vistos).toEqual({ Creatina: ['u1'] });
  });
});

describe('asomar', () => {
  const caja = (left, right) => ({ getBoundingClientRect: () => ({ left, right }) });

  it.each([
    ['a la derecha', 380, 470, 180],
    ['a la izquierda', -40, 50, 60],
    ['ya visible', 20, 110, 100],
  ])('mueve sólo scrollLeft: %s', (_caso, left, right, esperado) => {
    const contenedor = { ...caja(0, 390), scrollLeft: 100 };
    asomar(contenedor, caja(left, right));
    expect(contenedor.scrollLeft).toBe(esperado);
  });
});
