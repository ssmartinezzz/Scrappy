import { normCat } from './cat';

export const ORDENES_DE_PICKS = [
  { v: 'productos', l: 'Más productos' },
  { v: 'nombre', l: 'A–Z' },
];

const OTROS = 'Otros';
const ANCHO_DEL_RESTO = 28;

const CATEGORIA_DE_PORTADA = {
  indumentaria: 'Remera',
  tecnologia: 'Notebook',
  suplementos: 'Proteína',
  oficina: 'Silla',
  construccion: 'Pintura',
  hogar: 'Mueble',
  deporte: 'Bicicleta',
  juguetes: 'Peluche',
  libros: 'Libro',
  belleza: 'Perfume',
  electrodomesticos: 'Heladera',
  celulares: 'Celular',
  gymrat: 'Remera',
};

const porNombre = (a, b) => a.categoria.localeCompare(b.categoria, 'es', { sensitivity: 'base' });
const porProductos = (a, b) => (b.count || 0) - (a.count || 0) || porNombre(a, b);
const esOtros = cat => cat.categoria === OTROS;

export function ordenarCategorias(cats, orden) {
  const comparar = orden === 'nombre' ? porNombre : porProductos;
  return [...cats].sort((a, b) => esOtros(a) - esOtros(b) || comparar(a, b));
}

const palabrasDeNombre = nombre => normCat(nombre).split(/[^a-z0-9]+/);

export function palabrasDe(q) {
  return q.trim() ? palabrasDeNombre(q).filter(Boolean) : [];
}

function coincidencia(cat, palabras, conSubs) {
  const empieza = (nombres, p) => nombres.some(n => n.startsWith(p));
  const nombre = palabrasDeNombre(cat.categoria);
  const subs = (conSubs && cat.subCategorias) || [];
  const tipos = subs.filter(s => {
    const etiqueta = palabrasDeNombre(s.etiqueta);
    return palabras.some(p => empieza(etiqueta, p)) && palabras.every(p => empieza([...etiqueta, ...nombre], p));
  });
  const porCategoria = palabras.every(p => empieza(nombre, p));
  return porCategoria || tipos.length > 0 ? { cat, tipos: tipos.map(t => t.valor) } : null;
}

export function buscarCategorias(cats, q, { conSubs = true } = {}) {
  const palabras = palabrasDe(q);
  if (palabras.length === 0) return cats.map(cat => ({ cat, tipos: [] }));
  return cats.map(cat => coincidencia(cat, palabras, conSubs)).filter(Boolean);
}

export function buscarEnRubros(rubros, byRubro, q) {
  if (palabrasDe(q).length === 0) return [];
  return rubros
    .flatMap(rubro => buscarCategorias(byRubro[rubro.key] || [], q).map(r => ({ ...r, rubro })))
    .sort((a, b) => porProductos(a.cat, b.cat));
}

const precioUnitario = pick => pick.precioUnitario ?? pick.precio;

export function fotoDeCategoria(cat) {
  const conFoto = (cat?.picks || []).filter(p => p.img);
  if (conFoto.length === 0 || !(cat.mediana > 0)) return conFoto[0]?.img || cat?.imgCat || '';
  const lejania = p => Math.abs(precioUnitario(p) - cat.mediana);
  return conFoto.reduce((mejor, p) => (lejania(p) < lejania(mejor) ? p : mejor)).img;
}

export function resumenDeRubro(rubro, cats) {
  const orden = ordenarCategorias(cats || [], 'productos');
  const portada = orden.find(c => c.categoria === CATEGORIA_DE_PORTADA[rubro]);
  return {
    img: fotoDeCategoria(portada) || orden.map(fotoDeCategoria).find(Boolean) || '',
    categorias: orden.length,
    productos: orden.reduce((acc, c) => acc + (c.count || 0), 0),
    principales: orden.filter(c => !esOtros(c)),
  };
}

export function atajosDe(subs, destacados = []) {
  const primero = s => (destacados.includes(s.valor) ? 0 : 1);
  return [...(subs || [])].sort((a, b) => primero(a) - primero(b) || (b.count || 0) - (a.count || 0));
}

export function losQueEntran(textos, ancho, reserva = ANCHO_DEL_RESTO) {
  let usado = 0;
  let entran = 0;
  for (const texto of textos) {
    usado += 30 + texto.length * 7.4;
    const resto = entran + 1 < textos.length ? reserva : 0;
    if (entran > 0 && usado + resto > ancho) break;
    entran += 1;
  }
  return entran;
}

export function tiposFrecuentes(cats) {
  const tipos = ordenarCategorias(cats, 'productos').map(cat => atajosDe(cat.subCategorias)[0]?.etiqueta);
  return [...new Set(tipos.filter(Boolean))].slice(0, 2).join(', ');
}
