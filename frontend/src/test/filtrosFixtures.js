export const ARBOL = [
  { categoria: 'Zapatilla', rubro: 'indumentaria', n: 500, subs: [] },
  { categoria: 'Zapatilla Urbana', rubro: 'indumentaria', n: 300, subs: [{ valor: 'Plataforma', n: 12 }] },
  { categoria: 'Remera', rubro: 'indumentaria', n: 700, subs: [{ valor: 'Oversize', n: 40 }, { valor: 'Básica', n: 90 }] },
  { categoria: 'Pantalón', rubro: 'indumentaria', n: 200, subs: [] },
  { categoria: 'Mochila', rubro: 'indumentaria', n: 100, subs: [] },
  { categoria: 'Vestido', rubro: 'indumentaria', n: 50, subs: [] },
  { categoria: 'Placard', rubro: 'hogar', n: 80, subs: [] },
  { categoria: 'Herramienta manual', rubro: 'construccion', n: 60, subs: [] },
  { categoria: 'Mochila', rubro: 'deporte', n: 30, subs: [] },
];

export const MARCAS = {
  Adidas: 90, Nike: 80, Puma: 70, Topper: 60, Fila: 50, Vans: 40, Kappa: 30, Umbro: 25, Asics: 20, Mizuno: 15,
  AMPK: 11, Ayrun: 9, 'Éclair': 7, '47 Street': 5,
};

export const FACETS = {
  arbolCategorias: ARBOL,
  categorias: Object.fromEntries(ARBOL.map(c => [c.categoria, c.n])),
  marcas: MARCAS,
  precios: Array.from({ length: 22 }, (_, i) => ({
    desde: Math.round(1000 * 5000 ** (i / 22)), hasta: Math.round(1000 * 5000 ** ((i + 1) / 22)), n: (i % 5) + 1,
  })),
  talles: { S: 4, M: 6, XL: 2, 36: 3, '36.5': 1, 42: 8, 28: 2, '2 años': 1 },
  generos: { mujer: 20, hombre: 30, unisex: 5, infantil: 4 },
  badges: { all_time_low: 8, trending: 93 },
  deportes: { futbol: 12, natacion: 3, running: 9, tenis: 4, ciclismo: 2, golf: 1, rugby: 1 },
  estampados: { liso: 10, estampado: 5 },
  escotes: { capucha: 3, 'en v': 2 },
  fits: { oversize: 4 },
  gymratCount: 14,
  packCount: 3,
};
