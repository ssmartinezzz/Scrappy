import { dinero, descuentoPct } from './precioProducto';
import { RUBRO_DE_COLECCION, pastelDeRubro, tonoDeRubro } from './pasteles';
import { esSinStock } from './stock';

export const TIPOS = [
  { tipo: 'producto', titulo: 'Productos' },
  { tipo: 'outfit', titulo: 'Outfits' },
  { tipo: 'pc', titulo: 'PCs' },
];

export const ORDENES = [
  { key: 'recientes', label: 'Recientes' },
  { key: 'menor', label: 'Menor precio' },
  { key: 'mayor', label: 'Mayor precio' },
  { key: 'nombre', label: 'Nombre' },
];

const PARTES = {
  outfit: { una: 'prenda', varias: 'prendas', rotulo: 'Outfit', campo: 'slots' },
  pc: { una: 'componente', varias: 'componentes', rotulo: 'PC', campo: 'picks' },
};

const COMPARAR = {
  menor: (a, b) => (a.precio || Infinity) - (b.precio || Infinity),
  mayor: (a, b) => (b.precio || 0) - (a.precio || 0),
  nombre: (a, b) => a.nombre.localeCompare(b.nombre, 'es'),
};

function colores(rubro) {
  return { pastel: pastelDeRubro(rubro), tono: tonoDeRubro(rubro) };
}

function deProducto(f, indice) {
  const estados = [];
  if (esSinStock(f)) estados.push('Sin stock');
  if (f.descontinuado) estados.push('Descontinuado');
  return {
    ...colores(f.rubro),
    clave: `producto:${f.url}`,
    tipo: 'producto',
    id: f.url,
    indice,
    item: f,
    nombre: f.nombre || f.url,
    meta: f.categoria ? `${f.categoria}, en ${f.sitio}` : f.sitio,
    precio: f.precio,
    precioOrig: f.precioOrig > f.precio ? f.precioOrig : null,
    descuento: descuentoPct(f),
    disponible: estados.length === 0,
    estados,
    fotos: [f],
  };
}

function deColeccion(tipo) {
  const { una, varias, rotulo, campo } = PARTES[tipo];
  return (x, indice) => {
    const miembros = x[campo] || [];
    return {
      ...colores(RUBRO_DE_COLECCION[tipo]),
      clave: `${tipo}:${x.id}`,
      tipo,
      id: x.id,
      indice,
      item: x,
      nombre: x.nombre || rotulo,
      meta: `${rotulo}, ${miembros.length} ${miembros.length === 1 ? una : varias}`,
      partes: varias,
      precio: x.totalEstimado,
      precioOrig: null,
      descuento: null,
      disponible: true,
      estados: [],
      fotos: miembros,
      miembros,
    };
  };
}

export function armarEntradas({ favoritos, outfits, pcs }) {
  return [
    ...(favoritos || []).map(deProducto),
    ...(outfits || []).map(deColeccion('outfit')),
    ...(pcs || []).map(deColeccion('pc')),
  ];
}

export function ordenarEntradas(entradas, orden) {
  const comparar = COMPARAR[orden];
  const lista = comparar ? entradas.toSorted(comparar) : [...entradas];
  return lista.sort((a, b) => Number(b.disponible) - Number(a.disponible));
}

export function contarPorTipo(entradas) {
  const cuenta = { todos: entradas.length };
  for (const { tipo } of TIPOS) cuenta[tipo] = entradas.filter(e => e.tipo === tipo).length;
  return cuenta;
}

export function precioTexto(precio) {
  return precio > 0 ? dinero(precio) : null;
}
