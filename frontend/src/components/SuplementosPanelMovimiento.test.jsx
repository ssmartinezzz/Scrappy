import { act, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import SuplementosPanel from '@/components/SuplementosPanel';
import { fetchSuplementosBuilder, fetchSuplementosTipos } from '@/api';

vi.mock('@/api', async importOriginal => ({
  ...(await importOriginal()),
  fetchSuplementosTipos: vi.fn(),
  fetchSuplementosBuilder: vi.fn(),
}));

const CATALOGO = [
  'Proteína en Polvo', 'Creatina', 'Magnesio', 'Zinc', 'Glutamina', 'Colágeno', 'BCAA', 'Omega 3',
].map(tipo => ({ tipo, grupo: tipo === 'Creatina' ? 'Fuerza' : 'Proteína' }));

const pick = (tipo, nombre = tipo, precio = 100000) => ({
  tipo, nombre, precio, sitio: 'entreno', marca: 'ENA', url: `https://test/${nombre}`, img: `https://test/${nombre}.jpg`,
});
const STACK = [pick('Proteína en Polvo', 'Whey A', 200000), pick('Creatina', 'Crea A', 70000), pick('Magnesio', 'Magne A', 10000)];

const boton = nombre => screen.getByRole('button', { name: nombre });
const lugares = selector => [...document.querySelectorAll(`[aria-label="Elegidos"] ${selector}`)];
const tipos = selector => lugares(selector).map(li => li.dataset.clave);
const fotos = () => [...document.querySelectorAll('.sup-foto[data-entra]')].map(capa => ({
  alto: capa.closest('li').textContent,
  modo: capa.dataset.entra,
  espera: capa.style.getPropertyValue('--sup-espera'),
}));
const salientes = () => [...document.querySelectorAll('.sup-foto[data-sale] img')].map(img => img.getAttribute('src'));
const anunciado = () => [...document.querySelectorAll('[aria-live]')].map(n => n.textContent);
const cifra = () => document.querySelector('[data-cifra]').textContent;

let cambiarAncho;
function conMedios({ escritorio: inicial = true, reducido = false } = {}) {
  const oyentes = new Set();
  let escritorio = inicial;
  vi.stubGlobal('matchMedia', query => ({
    get matches() {
      if (query.includes('reduced-motion')) return reducido;
      return query.includes('900px') && escritorio;
    },
    media: query,
    addEventListener: (_, fn) => oyentes.add(fn),
    removeEventListener: (_, fn) => oyentes.delete(fn),
  }));
  cambiarAncho = valor => act(() => {
    escritorio = valor;
    oyentes.forEach(fn => fn());
  });
}

let terminarAnimaciones;
function conAnimaciones() {
  const pendientes = [];
  Element.prototype.getAnimations = () => [{ finished: new Promise(listo => pendientes.push(listo)) }];
  terminarAnimaciones = () => act(async () => { pendientes.splice(0).forEach(listo => listo()); });
}

function terminar(nodo) {
  act(() => {
    for (const nombre of ['animationend', 'webkitAnimationEnd']) nodo.dispatchEvent(new Event(nombre, { bubbles: true }));
  });
}

async function abrir() {
  const user = userEvent.setup();
  const vista = render(<SuplementosPanel />);
  await screen.findByRole('button', { name: 'Armar stack con 3' });
  return { user, ...vista };
}

async function armar(user) {
  await user.click(boton(/^Armar stack con/));
  await screen.findByRole('button', { name: /^Editar/ });
}

const responder = (...picks) => fetchSuplementosBuilder.mockResolvedValueOnce({ picks, sinStock: [] });

beforeEach(() => {
  vi.resetAllMocks();
  conMedios();
  fetchSuplementosTipos.mockResolvedValue(CATALOGO);
  fetchSuplementosBuilder.mockResolvedValue({ picks: STACK, sinStock: [] });
});

afterEach(() => {
  delete Element.prototype.getAnimations;
  vi.useRealTimers();
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

describe('SuplementosPanel — movimiento del estante', () => {
  it('la selección inicial no entra; sólo lo que se toca, hasta que termina', async () => {
    const { user } = await abrir();
    expect(tipos('[data-entra]')).toEqual([]);

    await user.click(boton('Zinc'));
    expect(tipos('[data-entra]')).toEqual(['Zinc']);

    terminar(lugares('[data-entra] .sup-envase')[0]);
    expect(tipos('[data-entra]')).toEqual([]);
  });

  it('volver con Editar la lista y cruzar los 900px no repiten la entrada', async () => {
    const { user } = await abrir();
    await user.click(boton('Zinc'));

    cambiarAncho(false);
    expect(tipos('[data-entra]')).toEqual([]);
    cambiarAncho(true);
    await armar(user);
    await user.click(boton('Editar la lista'));

    expect(tipos('[data-clave="Zinc"]')).toEqual(['Zinc']);
    expect(tipos('[data-entra]')).toEqual([]);
  });

  it('lo quitado sale inerte en su lugar y se va al terminar', async () => {
    const { user } = await abrir();
    conAnimaciones();

    await user.click(boton('Quitar Creatina'));

    const [saliendo] = lugares('[data-sale]');
    expect(saliendo).toHaveAttribute('aria-hidden', 'true');
    expect(saliendo).toHaveAttribute('inert');
    expect(tipos('[data-clave]:not([data-clave=""])')).toEqual(['Proteína en Polvo', 'Creatina', 'Magnesio']);
    expect(boton('Quitar Magnesio')).toHaveFocus();

    await terminarAnimaciones();
    expect(saliendo).not.toBeInTheDocument();
  });

  it('sin fin de animación igual se va', async () => {
    const { user } = await abrir();
    Element.prototype.getAnimations = () => [{ finished: new Promise(() => {}) }];
    vi.useFakeTimers({ shouldAdvanceTime: true });

    await user.click(boton('Quitar Creatina'));
    expect(tipos('[data-sale]')).toEqual(['Creatina']);
    act(() => { vi.advanceTimersByTime(400); });

    expect(tipos('[data-sale]')).toEqual([]);
  });

  it('volver a tocarlo a mitad de la salida lo trae, una sola vez', async () => {
    const { user } = await abrir();
    conAnimaciones();
    await user.click(boton('Quitar Creatina'));

    await user.click(boton('Creatina'));

    expect(tipos('[data-clave="Creatina"]')).toEqual(['Creatina']);
    expect(tipos('[data-entra]')).toEqual(['Creatina']);
    expect(tipos('[data-sale]')).toEqual([]);
    await terminarAnimaciones();
    expect(tipos('[data-clave="Creatina"]')).toEqual(['Creatina']);
  });

  it('mientras arma, el estante queda marcado', async () => {
    const { user } = await abrir();
    fetchSuplementosBuilder.mockReturnValue(new Promise(() => {}));
    expect(screen.getByRole('list', { name: 'Elegidos' })).not.toHaveAttribute('data-armando');

    await user.click(boton('Armar stack con 3'));

    expect(screen.getByRole('list', { name: 'Elegidos' })).toHaveAttribute('data-armando');
  });
});

describe('SuplementosPanel — movimiento de las fotos', () => {
  it('un armado nuevo entra escalonado, con tope', async () => {
    const picks = CATALOGO.map(({ tipo }) => pick(tipo));
    fetchSuplementosBuilder.mockResolvedValue({ picks, sinStock: [] });
    const { user } = await abrir();

    await armar(user);

    expect(fotos().map(f => f.modo)).toEqual(Array(8).fill('nuevo'));
    expect(fotos().map(f => f.espera)).toEqual(['', '40ms', '80ms', '120ms', '160ms', '200ms', '240ms', '240ms']);
  });

  it('cambiar uno marca sólo ese, con la vieja saliendo, y deshacer también', async () => {
    const { user } = await abrir();
    await armar(user);
    conAnimaciones();
    responder(pick('Creatina', 'Crea B', 90000));

    await user.click(boton('Cambiar Creatina'));

    expect(fotos()).toEqual([{ modo: 'cambio', espera: '', alto: expect.stringContaining('Crea B') }]);
    expect(salientes()).toEqual([expect.stringContaining('Crea A')]);
    await terminarAnimaciones();
    expect(salientes()).toEqual([]);

    await user.click(boton('Volver a la anterior'));

    expect(fotos()).toEqual([{ modo: 'cambio', espera: '', alto: expect.stringContaining('Crea A') }]);
    expect(salientes()).toEqual([expect.stringContaining('Crea B')]);
  });

  it('sin animaciones la foto vieja no queda', async () => {
    const { user } = await abrir();
    await armar(user);
    responder(pick('Creatina', 'Crea B'));

    await user.click(boton('Cambiar Creatina'));

    expect(salientes()).toEqual([]);
  });

  it('sumar marca sólo el nuevo, sin espera', async () => {
    const { user } = await abrir();
    await armar(user);
    responder(pick('Zinc', 'Zinc A'));

    await user.click(boton('Sumar Zinc'));

    expect(fotos()).toEqual([{ modo: 'nuevo', espera: '', alto: expect.stringContaining('Zinc A') }]);
  });

  it('cruzar los 900px no repite la entrada', async () => {
    const { user } = await abrir();
    await armar(user);
    expect(fotos()).toHaveLength(3);

    cambiarAncho(false);
    expect(fotos()).toEqual([]);
    cambiarAncho(true);
    expect(fotos()).toEqual([]);
  });
});

describe('SuplementosPanel — movimiento del total', () => {
  let cuadro;

  beforeEach(() => {
    vi.spyOn(performance, 'now').mockReturnValue(0);
    vi.stubGlobal('requestAnimationFrame', paso => { cuadro = paso; return 1; });
    vi.stubGlobal('cancelAnimationFrame', () => {});
  });

  const avanzar = ms => act(() => { cuadro(ms); });

  async function cambiarPor(user, precio, nombre) {
    responder(pick('Creatina', nombre, precio));
    await user.click(boton('Cambiar Creatina'));
  }

  it.each([['escritorio', true], ['mobile', false]])(
    'en %s anuncia el final una vez y la cifra llega exacta',
    async (_vista, escritorio) => {
      conMedios({ escritorio });
      const { user } = await abrir();
      await armar(user);

      await cambiarPor(user, 1234567, 'Crea B');

      expect(anunciado()).toEqual(['$1.444.567']);
      expect(cifra()).toBe('$280.000');
      avanzar(200);
      expect(cifra()).not.toBe('$280.000');
      expect(cifra()).not.toBe('$1.444.567');
      avanzar(400);
      expect(cifra()).toBe('$1.444.567');
      expect(document.querySelector('[data-cifra]')).toHaveAttribute('aria-hidden', 'true');
    },
  );

  it('un cambio que interrumpe sigue desde lo que se ve y termina exacto', async () => {
    const { user } = await abrir();
    await armar(user);
    await cambiarPor(user, 170000, 'Crea B');
    avanzar(100);
    const enCamino = cifra();

    await cambiarPor(user, 90000, 'Crea C');

    expect(cifra()).toBe(enCamino);
    avanzar(400);
    expect(cifra()).toBe('$300.000');
  });

  it('la barra se mueve con scaleX', async () => {
    const { user } = await abrir();
    await user.type(screen.getByLabelText(/Presupuesto total/), '560000');
    await armar(user);

    const relleno = screen.getByTestId('barra-presupuesto').firstChild;
    expect(relleno.style.transform).toBe('scaleX(0.5)');
    expect(relleno.style.width).toBe('');
  });

  it('con movimiento reducido la cifra salta y las salidas terminan', async () => {
    conMedios({ reducido: true });
    const { user } = await abrir();
    conAnimaciones();
    await user.click(boton('Quitar Magnesio'));
    await terminarAnimaciones();
    expect(tipos('[data-sale]')).toEqual([]);
    await armar(user);

    await cambiarPor(user, 90000, 'Crea B');

    expect(cifra()).toBe('$300.000');
    expect(within(document.body).queryByText('$280.000')).not.toBeInTheDocument();
  });
});

describe('SuplementosPanel — pestañas en mobile', () => {
  it('el fondo se desliza a la pestaña elegida, sin animar la primera vez', async () => {
    conMedios({ escritorio: false });
    vi.spyOn(HTMLElement.prototype, 'offsetLeft', 'get').mockImplementation(function () {
      return this.textContent === 'Fuerza' ? 120 : 16;
    });
    const { user } = await abrir();
    const fondo = document.querySelector('.sup-pildora-fondo');
    expect(fondo.style.transform).toBe('translate(16px, 0px)');
    expect(fondo).not.toHaveAttribute('data-anima');

    await user.click(within(screen.getByRole('navigation', { name: 'Grupos' })).getByRole('button', { name: 'Fuerza' }));

    expect(fondo.style.transform).toBe('translate(120px, 0px)');
    expect(fondo).toHaveAttribute('data-anima');
  });
});
