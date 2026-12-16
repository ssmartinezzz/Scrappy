import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { leerFoto, olvidarFoto, recordarFoto } from './viajeFoto';

function tarjeta({ completa = true, ancho = 100, src = 'http://x/a.jpg' } = {}) {
  const raiz = document.createElement('div');
  raiz.innerHTML = '<div data-card-foto><img></div>';
  const foto = raiz.querySelector('[data-card-foto]');
  const img = raiz.querySelector('img');
  Object.defineProperty(img, 'currentSrc', { value: src });
  Object.defineProperty(img, 'complete', { value: completa });
  Object.defineProperty(img, 'naturalWidth', { value: completa ? 400 : 0 });
  foto.getBoundingClientRect = () => ({ left: 10, top: 20, width: ancho, height: ancho });
  return raiz;
}

describe('viajeFoto', () => {
  beforeEach(() => { vi.spyOn(performance, 'now').mockReturnValue(1000); });
  afterEach(() => { olvidarFoto(); vi.restoreAllMocks(); });

  it('guarda el rectángulo y la fuente de la foto clickeada', () => {
    recordarFoto(tarjeta());
    expect(leerFoto()).toMatchObject({ left: 10, top: 20, ancho: 100, src: 'http://x/a.jpg' });
  });

  it('leer no consume: el montaje doble de StrictMode lo ve dos veces', () => {
    recordarFoto(tarjeta());
    leerFoto();
    expect(leerFoto()).not.toBeNull();
  });

  it('una foto que no terminó de cargar no viaja', () => {
    recordarFoto(tarjeta({ completa: false }));
    expect(leerFoto()).toBeNull();
  });

  it('caduca para no pegarse a una apertura que no salió de una tarjeta', () => {
    recordarFoto(tarjeta());
    performance.now.mockReturnValue(1000 + 801);
    expect(leerFoto()).toBeNull();
  });

  it('olvidar la borra', () => {
    recordarFoto(tarjeta());
    olvidarFoto();
    expect(leerFoto()).toBeNull();
  });

  it('una tarjeta sin foto limpia el origen anterior', () => {
    recordarFoto(tarjeta());
    recordarFoto(document.createElement('div'));
    expect(leerFoto()).toBeNull();
  });
});
