import { describe, expect, it } from 'vitest';
import {
  ELECCION_INICIAL, aPeticion, aPreferencia, alternar, desdePreferencia, elegirPlaca, elegirUso,
  partesPedidas, resumenPedido,
} from './pcs';

const eleccion = cambios => ({ ...ELECCION_INICIAL, ...cambios });

describe('desdePreferencia', () => {
  it('homelab con gabinete mini es Mini PC', () => {
    expect(desdePreferencia({ uso: 'homelab', tamanioGabinete: 'mini' }))
      .toMatchObject({ uso: 'minipc', tamanioGabinete: '' });
  });

  it('gaming es Jugar y una marca sin placa se descarta', () => {
    expect(desdePreferencia({ uso: 'gaming', conGpu: false, marcaGpu: 'nvidia' }))
      .toMatchObject({ uso: '', conGpu: false, marcaGpu: '' });
  });
});

describe('aPeticion y aPreferencia', () => {
  it('Mini PC viaja como homelab con gabinete mini y sin placa', () => {
    const pedido = eleccion({ uso: 'minipc', gama: 'media', conGpu: true, marcaGpu: 'amd' });

    expect(aPeticion(pedido)).toMatchObject({
      uso: 'homelab', tamanioGabinete: 'mini', conGpu: false, marcaGpu: '', presupuesto: 0,
    });
    expect(aPreferencia(pedido)).toMatchObject({
      uso: 'homelab', tamanioGabinete: 'mini', conGpu: false, marcaGpu: null, presupuesto: null,
    });
  });
});

describe('cambios de elección', () => {
  it('alternar vuelve al valor inicial', () => {
    expect(alternar('ramMinimaGb', 32)(eleccion({ ramMinimaGb: 32 })).ramMinimaGb).toBe(0);
  });

  it('elegirPlaca apaga la placa al tocar la activa', () => {
    expect(elegirPlaca('nvidia')(eleccion({ conGpu: true, marcaGpu: 'nvidia' })))
      .toMatchObject({ conGpu: false, marcaGpu: '' });
  });

  it('elegirUso limpia el gabinete mini en homelab', () => {
    expect(elegirUso('homelab')(eleccion({ tamanioGabinete: 'mini' })).tamanioGabinete).toBe('');
  });
});

describe('resumenPedido', () => {
  it('arma un texto por parte pedida', () => {
    const pedido = eleccion({
      conGpu: true, wifi: true, tipoCooler: 'aire', wattsMinimos: 750, tamanioGabinete: 'mid', ramDual: true,
    });

    expect(resumenPedido(pedido).map(p => p.texto)).toEqual([
      'Placa de video', 'dos módulos', 'WiFi', 'Refrigeración por aire', '750 W o más', 'Gabinete mediano',
    ]);
    expect(partesPedidas(pedido)).toEqual(['gpu', 'ram', 'mother', 'cooler', 'fuente', 'gabinete']);
  });

  it('Mini PC sólo pide disco', () => {
    expect(partesPedidas(eleccion({ uso: 'minipc', marcaCpu: 'amd', capacidadMinimaGb: 500 })))
      .toEqual(['disco']);
  });
});
