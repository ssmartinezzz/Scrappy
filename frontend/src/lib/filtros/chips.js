import { deporteLabel } from '../deportes';
import { GAMAS, SENALES, etiquetaEscote } from './opciones';
import { capitalizar, pesos } from './texto';

export const VACIO = {
  categoria: { categorias: [], subCategoria: [] },
  marca: { marca: [] },
  mas: {
    badge: '', segment: '', talles: [], precioMin: undefined, precioMax: undefined, fit: '', estampado: '',
    escote: '', deporte: '', colorDominante: '', gymrat: false, gymSubcatFiltro: null, pack: false,
  },
};

const filtrar = payload => ({ type: 'SET_FILTER', payload, agrupar: true });
const chip = (grupo, id, texto, accion) => ({ grupo, id, texto, accion });

function textoDePrecio(desde, hasta) {
  if (desde === undefined) return `Hasta ${pesos(hasta)}`;
  if (hasta === undefined) return `Desde ${pesos(desde)}`;
  return `${pesos(desde)} a ${pesos(hasta)}`;
}

const etiquetaDe = (opciones, valor) => opciones.find(o => o.valor === valor)?.etiqueta ?? valor;

const SIMPLES = [
  ['estampado', v => capitalizar(v), ''],
  ['escote', v => capitalizar(etiquetaEscote(v)), ''],
  ['fit', v => capitalizar(v), ''],
  ['badge', v => etiquetaDe(SENALES, v), ''],
  ['segment', v => `Gama ${etiquetaDe(GAMAS, v).toLowerCase()}`, ''],
  ['deporte', deporteLabel, ''],
  ['colorDominante', v => `Color ${v}`, ''],
  ['gymrat', () => 'Ropa para entrenar', false],
  ['pack', () => 'Packs y combos', false],
];

function chipsDeMas(S) {
  const lista = [];
  if (S.precioMin !== undefined || S.precioMax !== undefined) {
    lista.push(chip('mas', 'precio', textoDePrecio(S.precioMin, S.precioMax),
      filtrar({ precioMin: undefined, precioMax: undefined })));
  }
  for (const talle of S.talles) {
    lista.push(chip('mas', `talle-${talle}`, `Talle ${talle}`, { type: 'TOGGLE_TALLE', v: talle }));
  }
  for (const [campo, texto, vacio] of SIMPLES) {
    if (!S[campo]) continue;
    const limpio = campo === 'gymrat' ? { gymrat: false, gymSubcatFiltro: null } : { [campo]: vacio };
    lista.push(chip('mas', campo, texto(S[campo]), filtrar(limpio)));
  }
  if (S.gymSubcatFiltro) {
    lista.push(chip('mas', 'gym', S.gymSubcatFiltro, { type: 'SET', payload: { gymSubcatFiltro: null } }));
  }
  return lista;
}

export function chipsAplicados(S) {
  const lista = [
    ...S.categorias.map(v => chip('categoria', `cat-${v}`, v, { type: 'TOGGLE_CAT', v })),
    ...S.subCategoria.map(v => chip('categoria', `sub-${v}`, v, { type: 'TOGGLE_SUBCAT', v })),
    ...S.marca.map(v => chip('marca', `marca-${v}`, v, { type: 'TOGGLE_MARCA', v })),
    ...chipsDeMas(S),
  ];
  if (S.genero) lista.push(chip('genero', 'genero', capitalizar(S.genero), filtrar({ genero: '' })));
  return lista;
}

export function chipsDeBusqueda(S) {
  return [
    S.busq && chip('busqueda', 'busq', `"${S.busq}"`, filtrar({ busq: '' })),
    S.rubroFiltro && chip('busqueda', 'rubro', `Rubro ${S.rubroFiltro}`, filtrar({ rubroFiltro: '' })),
    S.sitioFiltro && chip('busqueda', 'sitio', `Tienda ${S.sitioFiltro}`, filtrar({ sitioFiltro: '' })),
  ].filter(Boolean);
}
