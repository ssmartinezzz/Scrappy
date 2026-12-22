import { coincide, normalizar } from './texto';

export const LETRAS = [...'ABCDEFGHIJKLMNOPQRSTUVWXYZ', '#'];

const aObjeto = ([nombre, n]) => ({ nombre, n });
const porNombre = (a, b) => a.nombre.localeCompare(b.nombre, 'es', { sensitivity: 'base' });

export function listaDeMarcas(marcas) {
  return Object.entries(marcas ?? {}).map(aObjeto).sort(porNombre);
}

export function marcasTop(marcas, cuantas) {
  return Object.entries(marcas ?? {}).map(aObjeto).sort((a, b) => b.n - a.n).slice(0, cuantas);
}

export function letraDe(nombre) {
  const inicial = normalizar(nombre).charAt(0).toUpperCase();
  return /[A-Z]/.test(inicial) ? inicial : '#';
}

export function indiceDeMarcas(marcas) {
  const indice = new Map();
  for (const marca of listaDeMarcas(marcas)) {
    const letra = letraDe(marca.nombre);
    if (!indice.has(letra)) indice.set(letra, []);
    indice.get(letra).push(marca);
  }
  return new Map(LETRAS.filter(l => indice.has(l)).map(l => [l, indice.get(l)]));
}

export function buscarMarcas(marcas, consulta) {
  return listaDeMarcas(marcas).filter(m => coincide(m.nombre, consulta));
}
