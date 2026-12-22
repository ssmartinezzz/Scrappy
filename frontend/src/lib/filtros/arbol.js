import { coincide, normalizar } from './texto';

const RUBRO_POR_DEFECTO = 'indumentaria';

const GRUPOS_DE_ROPA = [
  { grupo: 'Calzado', corto: 'Calzado', inicios: ['zapatilla', 'zapato', 'zueco', 'ojota', 'botin', 'bota', 'borcego', 'sneaker', 'sandalia', 'mocasin', 'pantufla', 'alpargata', 'calzado', 'chinela', 'crocs'] },
  { grupo: 'Parte de arriba', corto: 'Arriba', inicios: ['remera', 'buzo', 'campera', 'musculosa', 'camisa', 'camisaco', 'camiseta', 'chomba', 'top', 'sweater', 'chaleco', 'saco', 'blazer', 'puffer', 'cardigan', 'abrigo', 'tapado', 'rompeviento', 'casaca', 'piloto'] },
  { grupo: 'Parte de abajo', corto: 'Abajo', inicios: ['pantalon', 'short', 'calza', 'bermuda', 'malla', 'jean', 'pollera', 'jogging', 'falda', 'baggy'] },
  { grupo: 'Accesorios', corto: 'Accesorios', inicios: ['accesorio', 'mochila', 'media', 'gorra', 'gorro', 'bolso', 'cinturon', 'cartera', 'rinonera', 'billetera', 'bufanda', 'guante', 'anteojo', 'lentes', 'reloj', 'vincha', 'bandana', 'bijouterie', 'llavero', 'pulsera', 'aro', 'collar', 'paraguas', 'valija', 'gafas', 'corbata', 'panuelo'] },
];

const OTRAS = { grupo: 'Otras', corto: 'Otras' };

const sumar = lista => lista.reduce((total, item) => total + item.n, 0);
const porCantidad = (a, b) => b.n - a.n;

function hojas(facets) {
  if (facets?.arbolCategorias?.length) return facets.arbolCategorias;
  return Object.entries(facets?.categorias ?? {}).map(([categoria, n]) => ({ categoria, n }));
}

export function armarArbol(facets) {
  const porRubro = new Map();
  for (const { categoria, rubro, n, subs } of hojas(facets)) {
    const clave = rubro || RUBRO_POR_DEFECTO;
    if (!porRubro.has(clave)) porRubro.set(clave, []);
    porRubro.get(clave).push({ categoria, rubro: clave, n, subs: subs ?? [] });
  }
  return [...porRubro]
    .map(([rubro, categorias]) => ({ rubro, n: sumar(categorias), categorias: [...categorias].sort(porCantidad) }))
    .sort(porCantidad);
}

function grupoDe(categoria) {
  const primera = normalizar(categoria).split(/\s+/)[0];
  return GRUPOS_DE_ROPA.find(g => g.inicios.some(i => [i, `${i}s`, `${i}es`].includes(primera))) ?? OTRAS;
}

export function agrupar(rubro, categorias) {
  if (rubro !== RUBRO_POR_DEFECTO) return [{ grupo: 'Categorías', corto: 'Todas', categorias }];
  return [...GRUPOS_DE_ROPA, OTRAS]
    .map(({ grupo, corto }) => ({ grupo, corto, categorias: categorias.filter(c => grupoDe(c.categoria).grupo === grupo) }))
    .filter(g => g.categorias.length > 0);
}

export function nombresDeCategorias(arbol) {
  return [...new Set(arbol.flatMap(r => r.categorias.map(c => c.categoria)))];
}

export function rubroDeCategoria(arbol, categoria) {
  return arbol.find(r => r.categorias.some(c => c.categoria === categoria))?.rubro;
}

export function subcategoriasDe(arbol, categoria) {
  const total = new Map();
  for (const rubro of arbol) {
    for (const hoja of rubro.categorias.filter(c => c.categoria === categoria)) {
      for (const { valor, n } of hoja.subs) total.set(valor, (total.get(valor) ?? 0) + n);
    }
  }
  return [...total].map(([valor, n]) => ({ valor, n })).sort(porCantidad);
}

export function buscarEnArbol(arbol, consulta, rubro) {
  const ramas = rubro ? arbol.filter(r => r.rubro === rubro) : arbol;
  const nombres = new Map();
  for (const hoja of ramas.flatMap(r => r.categorias)) {
    nombres.set(hoja.categoria, (nombres.get(hoja.categoria) ?? 0) + hoja.n);
  }
  const categorias = [...nombres]
    .filter(([nombre]) => coincide(nombre, consulta))
    .map(([categoria, n]) => ({ categoria, n }))
    .sort(porCantidad);
  const subs = [...nombres.keys()].flatMap(categoria => subcategoriasDe(ramas, categoria)
    .filter(s => coincide(s.valor, consulta))
    .map(s => ({ ...s, categoria })))
    .sort(porCantidad);
  return { categorias, subs };
}
