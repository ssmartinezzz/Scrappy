import { describe, expect, it } from 'vitest';
import { PASTEL_GRUPO, pastelDeGrupo } from './pasteles';
import {
  agrupar, alternar, anotarVistos, asomar, nombreConCantidad, presentacion, textoDeArmado, excluirDeCambio, excluirDeTodo, precioPorUnidad, presupuestoRestante,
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

const urls = (prefijo, cuantas) => Array.from({ length: cuantas }, (_, i) => `${prefijo}-${i}`);

describe('exclusiones', () => {
  it('un cambio manda las 20 más recientes, con la actual al final', () => {
    const excluidas = excluirDeCambio('u-3', urls('u', 30));

    expect(excluidas).toHaveLength(20);
    expect(excluidas.at(-1)).toBe('u-3');
    expect(excluidas[0]).toBe('u-11');
  });

  it('cambiar todo reparte 40 entre los tipos', () => {
    const vistos = { a: urls('a', 30), b: urls('b', 30), c: urls('c', 2) };

    const excluidas = excluirDeTodo(vistos, ['a', 'b', 'c'], [{ tipo: 'a', url: 'a-0' }]);

    expect(excluidas.filter(u => u.startsWith('a-'))).toHaveLength(13);
    expect(excluidas.filter(u => u.startsWith('b-'))).toHaveLength(13);
    expect(excluidas.filter(u => u.startsWith('c-'))).toHaveLength(2);
    expect(excluidas).toContain('a-0');
  });

  it('con más de 40 tipos manda al menos la actual de cada uno', () => {
    const tipos = urls('t', 43);
    const picks = tipos.map(tipo => ({ tipo, url: `${tipo}-actual` }));
    const vistos = Object.fromEntries(tipos.map(t => [t, [`${t}-vieja`]]));

    expect(excluirDeTodo(vistos, tipos, picks)).toEqual(picks.map(p => p.url));
  });
});

describe('precio y presupuesto', () => {
  it.each([
    [{ valor: 22545, cada: 100, unidad: 'g' }, '$22.545 cada\u00a0100\u00a0g'],
    [{ valor: 229, cada: 1, unidad: 'cápsula' }, '$229 por\u00a0cápsula'],
    [null, ''],
  ])('precio por unidad %j', (precio, texto) => {
    expect(precioPorUnidad(precio)).toBe(texto);
  });

  it.each([
    [0, 5000, 0],
    [10000, 4000, 6000],
    [10000, 20000, 1],
  ])('presupuesto %i con %i gastado deja %i', (presupuesto, gastado, resto) => {
    expect(presupuestoRestante(presupuesto, gastado)).toBe(resto);
  });
});
