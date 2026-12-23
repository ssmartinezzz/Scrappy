import { describe, expect, it } from 'vitest';
import { ELECCION_INICIAL } from './pcs';
import {
  aplicarCambio, barraPresupuesto, capacidad, compatibilidad, filasArmado, partesElegidas, propuesta, quitar,
  specsDe,
  avisoDeCambio, pedidoDeCambio, socketActual,
} from './pcArmada';

const pick = (slot, specs = {}, extra = {}) => ({ slot, nombre: `${slot} x`, url: slot, precio: 100, specs, ...extra });
const eleccion = cambios => ({ ...ELECCION_INICIAL, ...cambios });
const conCambio = (actual, nuevo) => ({ picks: [actual], cambioMasBarato: { pick: nuevo, total: 500 } });

describe('filasArmado', () => {
  it('ordena por slot y ubica los faltantes en su lugar', () => {
    const filas = filasArmado({
      picks: [pick('gabinete'), pick('cpu'), pick('ram')],
      sinStock: ['mother'],
      sinCompatible: ['cooler'],
      mensajes: {},
    });

    expect(filas.map(f => f.slot)).toEqual(['cpu', 'cooler', 'mother', 'ram', 'gabinete']);
    expect(filas[2].mensaje).toBe('Sin stock');
  });
});

describe('specsDe', () => {
  it.each([
    ['cpu', { socket: 'AM5', marcaChip: 'AMD', generacion: 7 }, ['AM5', 'serie 7000']],
    ['cooler', { tipoCooler: 'LIQUIDO', radiadorMm: 240 }, ['Líquida 240 mm']],
    ['ram', { ddr: 'DDR5', capacidadGb: 32, modulos: 2, velocidadMhz: 6000, latenciaCl: 30 },
      ['DDR5', '32 GB', '2 módulos', '6000 MHz', 'CL30']],
    ['gpu', { marcaChip: 'NVIDIA', capacidadGb: 8, tipoMemoria: 'GDDR7' }, ['NVIDIA', '8 GB', 'GDDR7']],
    ['datos', { tipoAlmacenamiento: 'HDD', capacidadGb: 2048 }, ['HDD', '2 TB']],
    ['fuente', { watts: 750, certificacion: 'GOLD' }, ['750 W', '80 Plus Gold']],
    ['fuente', { watts: 0, certificacion: 'NINGUNA' }, []],
    ['gabinete', { formFactor: 'ATX', tamanioGabinete: 'MID' }, ['ATX', 'mediano']],
    ['almacenamiento', { tipoAlmacenamiento: 'DESCONOCIDO', capacidadGb: 0 }, []],
  ])('%s', (slot, specs, esperado) => {
    expect(specsDe(pick(slot, specs))).toEqual(esperado);
  });

  it('el mini PC muestra marca y capacidad', () => {
    expect(specsDe(pick('minipc', { capacidadGb: 512 }, { marca: 'Gigabyte' }))).toEqual(['Gigabyte', '512 GB']);
  });
});

describe('compatibilidad', () => {
  it('sólo afirma lo que los datos prueban', () => {
    expect(compatibilidad([pick('mother', { socket: 'AM5', ddr: '' }), pick('cpu', { socket: '' }), pick('ram', {})]))
      .toEqual([]);
    expect(compatibilidad([pick('mother', { socket: 'AM5', ddr: 'DDR5' }), pick('cpu', { socket: 'AM4' }),
      pick('ram', { ddr: 'DDR5' }), pick('fuente', { watts: 650 })]))
      .toEqual([{ titulo: 'Mother y memoria', valor: 'DDR5' }, { titulo: 'Fuente', valor: '650 W' }]);
  });
});

describe('partesElegidas y barraPresupuesto', () => {
  it('los discos son una sola parte y el mini PC no dibuja nada', () => {
    expect(partesElegidas([pick('sistema'), pick('datos'), pick('minipc')])).toEqual(['disco']);
  });

  it('sin presupuesto no hay barra', () => {
    expect(barraPresupuesto(100, 0)).toBeNull();
    expect(barraPresupuesto(75, 100)).toEqual({ dentro: 75, excedida: false });
    expect(barraPresupuesto(200, 100)).toEqual({ dentro: 50, excedida: true });
  });

  it('formatea la capacidad', () => {
    expect([capacidad(1024), capacidad(2000), capacidad(500), capacidad(0)]).toEqual(['1 TB', '2 TB', '500 GB', '']);
  });
});

describe('propuesta', () => {
  it.each([
    [pick('ram', { capacidadGb: 32 }), pick('ram', { capacidadGb: 16 }), '16 GB', 'Usar 16 GB'],
    [pick('fuente', { watts: 750 }), pick('fuente', { watts: 650 }), '650 W', 'Usar 650 W'],
    [pick('cpu', {}), pick('cpu', { modelo: 'ryzen-5-7600x' }), 'Ryzen 5 7600X', 'Usar Ryzen 5 7600X'],
    [pick('mother', {}), pick('mother', {}), 'mother x', 'Usar otra mother'],
    [pick('gabinete', {}), pick('gabinete', {}), 'gabinete x', 'Usar otro gabinete'],
    [pick('ram', { capacidadGb: 16 }), pick('ram', { capacidadGb: 16 }), 'ram x', 'Usar otra memoria'],
  ])('%#', (actual, nuevo, nombre, accion) => {
    expect(propuesta(conCambio(actual, nuevo))).toEqual({ nombre, total: 500, accion });
  });
});

describe('aplicarCambio', () => {
  const referencia = {
    escala: 'gaming',
    pick: { modelo: 'ryzen-7-7800x3d', puntaje: 856, gama: 'ALTA' },
    mejorDeGama: { modelo: 'ryzen-7-9850x3d', puntaje: 1000, gama: 'ALTA' },
    mejorDelCatalogo: { modelo: 'ryzen-7-9850x3d', puntaje: 1000 },
  };
  const nuevo = pick('cpu', { modelo: 'ryzen-5-7600x', gama: 'MEDIA', rendimiento: 10, rendimientoGaming: 673 });
  const data = {
    ...conCambio(pick('cpu', { gama: 'ALTA' }), nuevo),
    presupuesto: 450,
    totalEstimado: 600,
    excedente: 150,
    referencias: { cpu: referencia },
  };

  it('reemplaza el pick, recalcula el excedente y refresca la referencia', () => {
    const despues = aplicarCambio(data);

    expect(despues).toMatchObject({ totalEstimado: 500, excedente: 50, cambioMasBarato: null });
    expect(despues.picks).toEqual([nuevo]);
    expect(despues.referencias.cpu.pick).toEqual({ modelo: 'ryzen-5-7600x', gama: 'MEDIA', puntaje: 673 });
    expect(despues.referencias.cpu.mejorDeGama).toBeNull();
  });

  it('fuera de la escala gaming usa el rendimiento', () => {
    const blender = { ...data, referencias: { cpu: { ...referencia, escala: 'blender' } } };

    expect(aplicarCambio(blender).referencias.cpu.pick.puntaje).toBe(10);
  });
});

describe('quitar', () => {
  it.each([
    ['gabinete', { tamanioGabinete: 'mid' }, 'Sacar el tamaño', { tamanioGabinete: '' }],
    ['fuente', { wattsMinimos: 850 }, 'Sacar los watts', { wattsMinimos: 0 }],
    ['cooler', { tipoCooler: 'aire' }, 'Sacar el tipo', { tipoCooler: '' }],
    ['cpu', { marcaCpu: 'amd', gama: 'alta' }, 'Sacar la marca', { marcaCpu: '', gama: 'alta' }],
    ['gpu', { conGpu: true, marcaGpu: 'amd' }, 'Sacar la marca', { conGpu: true, marcaGpu: '' }],
    ['ram', { ddr: 'ddr4', ramDual: true }, 'Sacar los filtros', { ddr: '', ramDual: false }],
    ['datos', { capacidadMinimaGb: 2048 }, 'Sacar los filtros', { capacidadMinimaGb: 0 }],
    ['mother', { wifi: true }, 'Sacar los filtros', { wifi: false }],
    ['minipc', { uso: 'minipc', gama: 'alta' }, 'Sacar la potencia', { gama: '' }],
    ['gpu', { gama: 'alta' }, 'Sacar la potencia', { gama: '' }],
  ])('%s con lo pedido', (slot, pedido, accion, limpio) => {
    const salida = quitar(slot, eleccion(pedido));

    expect(salida.accion).toBe(accion);
    expect(salida.eleccion).toMatchObject(limpio);
  });

  it.each([
    ['ram', {}],
    ['ram', { gama: 'alta' }],
    ['cpu', { uso: 'minipc', marcaCpu: 'amd' }],
    ['gpu', { uso: 'homelab', marcaGpu: 'amd' }],
  ])('%s sin nada visible que sacar', (slot, pedido) => {
    expect(quitar(slot, eleccion(pedido))).toBeNull();
  });
});

describe('cambiar una parte', () => {
  const pieza = (slot, url, specs = {}) => ({ slot, url, specs });

  it('la actual va siempre al final y entran a lo sumo 8', () => {
    const vistos = { ram: Array.from({ length: 8 }, (_, i) => `u${i}`) };

    const { excluir } = pedidoDeCambio([pieza('ram', 'u0')], { slot: 'ram', plataforma: false }, vistos);

    expect(excluir).toEqual(['u1', 'u2', 'u3', 'u4', 'u5', 'u6', 'u7', 'u0']);
  });

  it('el socket sale de la mother y si falta del procesador', () => {
    expect(socketActual([pieza('mother', 'm', { socket: 'AM5' }), pieza('cpu', 'c', { socket: 'AM4' })])).toBe('AM5');
    expect(socketActual([pieza('mother', 'm'), pieza('cpu', 'c', { socket: 'AM4' })])).toBe('AM4');
    expect(socketActual([pieza('mother', 'm')])).toBe('');
  });

  it('el aviso usa el género de cada parte', () => {
    expect(avisoDeCambio({ slot: 'gabinete' }, undefined, {})).toBe('No hay otro gabinete compatible');
    expect(avisoDeCambio({ slot: 'fuente' }, undefined, {})).toBe('No hay otra fuente compatible');
  });
});
