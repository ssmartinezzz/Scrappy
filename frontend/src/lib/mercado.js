import { diaBarraMes, mesLargo, partesDeFecha, porcentaje, porcentajeConSigno } from './indices.js';
import { RUBRO_KEYS, rubroLabel } from './rubros.js';
import { LABELS, sitioLabel } from './sitios.js';

export const DIAS_POR_DEFECTO = 30;

export const UMBRALES = {
  igual: 0.05,
  doble: 2,
  cerca: 0.15,
  mitad: 0.5,
  puntosPorCien: 100,
  etiquetasJuntas: 22,
  filasIniciales: 8,
  escalonesMaximos: 7,
  tiendasMinimasTotal: 500,
  tiendasMinimasRubro: 100,
  moversMinimos: 3,
  semanasMinimas: 2,
  barraMinima: 2,
  muyBarato: 60,
  muyCaro: 40,
  casiTodos: 99.5,
};

export const CATEGORIAS_INICIALES = [
  'Remera', 'Buzo', 'Zapatilla', 'Zapatilla Running', 'Perfume', 'Monitor', 'Celular', 'Heladera', 'Notebook',
];
export const CATEGORIA_POR_DEFECTO = 'Zapatilla';

const RUBROS_CORTOS = { electrodomesticos: 'Electro' };
const PALABRAS = ['cero', 'una', 'dos', 'tres', 'cuatro', 'cinco', 'seis', 'siete', 'ocho'];
const FORMATO_ENTERO = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 0 });
const FORMATO_CORTO = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 1 });
const TICKS_BASE = [160, 800, 4000, 20000, 100000, 500000, 2500000, 12500000, 62500000];

const esNumero = n => typeof n === 'number' && Number.isFinite(n);
const mayuscula = t => t.charAt(0).toUpperCase() + t.slice(1);

export const entero = n => (esNumero(n) ? FORMATO_ENTERO.format(n) : '');
export const plural = (n, singular, plura) => (n === 1 ? singular : plura);

export function diasDeQuery(params) {
  return Number(params.get('dias')) === 7 ? 7 : DIAS_POR_DEFECTO;
}

export function armarQuery(previo, { dias, rubro }) {
  const query = new URLSearchParams(previo);
  if (dias !== undefined) {
    if (dias === DIAS_POR_DEFECTO) query.delete('dias');
    else query.set('dias', String(dias));
  }
  if (rubro !== undefined) {
    if (rubro) query.set('rubro', rubro);
    else query.delete('rubro');
  }
  return query;
}

export function rubroDeMercado(params, datos) {
  const pedido = params.get('rubro') || '';
  if (!RUBRO_KEYS.includes(pedido)) return '';
  return !datos || datos.rubros?.[pedido] ? pedido : '';
}

export function vistaDe(datos, rubro) {
  if (!datos) return null;
  return rubro ? datos.rubros?.[rubro] ?? null : datos.total;
}

export function rubroEnGrafico(clave) {
  return RUBROS_CORTOS[clave] ?? rubroLabel(clave);
}

export function etiquetaDeTienda(clave) {
  const texto = String(clave ?? '');
  const plano = texto.toLowerCase().replaceAll(/[^a-z0-9]/g, '');
  return LABELS[plano] ? sitioLabel(plano) : texto;
}

export function tiendas(n) {
  return `${entero(n)} ${plural(n, 'tienda', 'tiendas')}`;
}

export function sentidoDelCambio(valor) {
  if (!esNumero(valor) || Math.abs(valor) < UMBRALES.igual) return 'igual';
  return valor > 0 ? 'sube' : 'baja';
}

export function periodoLargo(dias) {
  return dias === 7 ? 'una semana' : 'un mes';
}

export function diaYMesLargo(fecha) {
  const partes = partesDeFecha(fecha);
  return partes ? `${partes.dia} de ${mesLargo(fecha)}` : null;
}

export function tituloDeMercado({ rubro, cambioPct, dias }) {
  const sujeto = rubro ? rubroLabel(rubro) : 'Lo mismo';
  const periodo = `hace ${dias} días`;
  if (!esNumero(cambioPct)) {
    return { antes: rubro ? sujeto : 'Cómo se movieron los precios', cifra: '', valor: null, despues: '' };
  }
  const sentido = sentidoDelCambio(cambioPct);
  if (sentido === 'igual') return { antes: `${sujeto} cuesta igual que ${periodo}`, cifra: '', valor: null, despues: '' };
  return {
    antes: `${sujeto} cuesta `,
    cifra: `${porcentaje(Math.abs(cambioPct))}%`,
    valor: Math.abs(cambioPct),
    despues: ` ${sentido === 'sube' ? 'más' : 'menos'} que ${periodo}`,
  };
}

function relacionCon(cambio, referencia) {
  if (sentidoDelCambio(cambio) === 'igual' || sentidoDelCambio(referencia) === 'igual') return null;
  if (sentidoDelCambio(cambio) !== sentidoDelCambio(referencia)) return null;
  const razon = Math.abs(cambio) / Math.abs(referencia);
  if (razon >= UMBRALES.doble) return 'más del doble que';
  if (razon > 1 + UMBRALES.cerca) return 'más que';
  if (razon >= 1 - UMBRALES.cerca) return 'casi tanto como';
  if (razon > UMBRALES.mitad) return 'menos que';
  return 'mucho menos que';
}

function porcentajeSinMas(valor) {
  const texto = porcentajeConSigno(valor);
  return texto.startsWith('+') ? texto.slice(1) : texto;
}

function verboDelDolar(variacion) {
  const sentido = sentidoDelCambio(variacion);
  if (sentido === 'igual') return 'no se movió';
  const verbo = sentido === 'sube' ? 'subió' : 'bajó';
  return `${verbo} ${porcentaje(Math.abs(variacion))}%`;
}

function referencias({ inflacion, dolar }) {
  const lista = [];
  if (inflacion && esNumero(inflacion.mensualPct)) {
    const mes = mesLargo(inflacion.fecha);
    const nombre = mes ? `la inflación de ${mes}` : 'la inflación';
    lista.push({
      valor: inflacion.mensualPct,
      nombre,
      contraste: `${nombre} fue ${porcentajeSinMas(inflacion.mensualPct)}`,
    });
  }
  if (dolar && esNumero(dolar.variacionPct)) {
    lista.push({
      valor: dolar.variacionPct,
      nombre: 'el dólar',
      contraste: `el dólar ${verboDelDolar(dolar.variacionPct)}`,
    });
  }
  return lista;
}

function unirComparaciones(comparaciones) {
  const [primera, segunda] = comparaciones;
  if (!segunda) return `${primera.relacion} ${primera.nombre}`;
  if (primera.relacion === segunda.relacion) return `${primera.relacion} ${primera.nombre} y ${segunda.nombre}`;
  return `${primera.relacion} ${primera.nombre} y ${segunda.relacion} ${segunda.nombre}`;
}

function verboDelCambio(cambio) {
  const sentido = sentidoDelCambio(cambio);
  if (sentido === 'sube') return 'Subió';
  return sentido === 'baja' ? 'Bajó' : 'Casi no cambió';
}

export function fraseDeComparacion({ cambioPct, inflacion, dolar }) {
  if (!esNumero(cambioPct)) return null;
  const comparaciones = [];
  const contrastes = [];
  for (const ref of referencias({ inflacion, dolar })) {
    const relacion = relacionCon(cambioPct, ref.valor);
    if (relacion) comparaciones.push({ relacion, nombre: ref.nombre });
    else contrastes.push(ref.contraste);
  }
  if (!comparaciones.length && !contrastes.length) return null;
  const verbo = verboDelCambio(cambioPct);
  const contraste = contrastes.join(' y ');
  if (!comparaciones.length) {
    const union = sentidoDelCambio(cambioPct) === 'igual' ? ';' : ', mientras';
    return `${verbo}${union} ${contraste}.`;
  }
  const cola = contraste ? `, mientras ${contraste}` : '';
  return `${verbo} ${unirComparaciones(comparaciones)}${cola}.`;
}

export function fraseDeSuben(subenPct) {
  if (!esNumero(subenPct)) return null;
  const n = Math.round(subenPct / 10);
  if (n <= 0) return 'Subieron menos de 1 de cada 10 productos.';
  if (n >= 10) return 'Subieron casi todos los productos.';
  return `${n === 1 ? 'Subió' : 'Subieron'} ${n} de cada 10 productos.`;
}

export function subtituloDeMercado({ rubro, vista, datos, dias }) {
  const partes = [];
  if (dias === 30) {
    partes.push(fraseDeComparacion({ cambioPct: vista.cambioPct, inflacion: datos.inflacion, dolar: datos.dolar }));
  }
  if (rubro) partes.push(fraseDeSuben(vista.subenPct));
  else if (dias === 30) {
    partes.push(`Comparamos ${entero(vista.comparables)} productos con su propio precio de hace ${periodoLargo(dias)}.`);
  }
  if (dias === 7) {
    const resto = datos.dolar ? 'comparamos sólo con el dólar' : 'no la usamos';
    partes.push(`La inflación se mide por mes, así que en 7 días ${resto}.`);
  }
  return partes.filter(Boolean).join(' ');
}

export function tituloDeCien({ vista, dias }) {
  const sube = vista.subaTipicaPct;
  const baja = vista.bajaTipicaPct;
  const hayHallazgo = esNumero(sube) && esNumero(baja) && vista.subenPct > vista.bajanPct && Math.abs(baja) > sube;
  if (hayHallazgo) {
    return { titulo: 'Más subas, pero las bajas son más grandes', texto: `Qué pasó con 100 productos en ${dias} días.` };
  }
  return {
    titulo: 'Qué pasó con 100 productos',
    texto: `Cada punto es un producto, comparado con su precio de hace ${dias} días.`,
  };
}

export function repartoDeCien(vista) {
  const suben = Math.round(vista.subenPct);
  const bajan = Math.min(Math.round(vista.bajanPct), UMBRALES.puntosPorCien - suben);
  return { suben, bajan, igual: UMBRALES.puntosPorCien - suben - bajan };
}

export function puntosDeCien(reparto) {
  const puntos = [];
  for (let i = 0; i < UMBRALES.puntosPorCien; i += 1) {
    let tipo = 'igual';
    if (i < reparto.suben) tipo = 'sube';
    else if (i < reparto.suben + reparto.bajan) tipo = 'baja';
    puntos.push({ id: `p${i}`, tipo, columna: Math.floor(i / 5) });
  }
  return puntos;
}

export function leyendaDeCien(vista, reparto) {
  const tipica = valor => (esNumero(valor) ? `, por lo general un ${porcentaje(Math.abs(valor))}%` : '');
  return [
    { tipo: 'sube', fuerte: `${entero(reparto.suben)} ${plural(reparto.suben, 'subió', 'subieron')}`, resto: tipica(vista.subaTipicaPct) },
    { tipo: 'baja', fuerte: `${entero(reparto.bajan)} ${plural(reparto.bajan, 'bajó', 'bajaron')}`, resto: tipica(vista.bajaTipicaPct) },
    { tipo: 'igual', fuerte: `${entero(reparto.igual)} ${plural(reparto.igual, 'sigue igual', 'siguen igual')}`, resto: '' },
  ];
}

export function semanasDeVista(vista) {
  return (vista?.semanas ?? []).map((s, columna) => ({
    fin: s.fin,
    columna,
    etiqueta: diaBarraMes(s.fin),
    suben: Math.round(s.subenPct),
    bajan: Math.round(s.bajanPct),
  }));
}

export function semanasConMasBajas(semanas) {
  return semanas.filter(s => s.bajan > s.suben);
}

export function tituloDeSemanas(semanas) {
  const cuantas = semanasConMasBajas(semanas).length;
  const generico = { titulo: 'Semana a semana', texto: 'De cada 100 productos, cuántos subieron y bajaron en la semana que cerró ese día.' };
  if (cuantas === 0) return generico;
  if (cuantas === semanas.length && cuantas > 1) {
    return { ...generico, titulo: 'Todas las semanas tuvieron más bajas que subas' };
  }
  const palabra = PALABRAS[cuantas] ?? String(cuantas);
  const frase = cuantas === 1 ? 'tuvo' : 'tuvieron';
  return { ...generico, titulo: `${mayuscula(palabra)} ${plural(cuantas, 'semana', 'semanas')} ${frase} más bajas que subas` };
}

export function escalaDeSemanas(semanas) {
  const arriba = Math.max(1, ...semanas.map(s => s.suben));
  const abajo = Math.max(1, ...semanas.map(s => s.bajan));
  return { arriba, abajo };
}

export function destacadasDeSemanas(semanas) {
  const destacadas = semanasConMasBajas(semanas);
  const fines = new Set((destacadas.length ? destacadas : semanas).map(s => s.fin));
  return fines;
}

export function moversDeVista(vista) {
  const bajan = vista?.masBajan ?? [];
  const suben = vista?.masSuben ?? [];
  const maximo = Math.max(0, ...bajan.map(m => Math.abs(m.cambioPct)), ...suben.map(m => Math.abs(m.cambioPct)));
  const fila = m => ({
    clave: m.clave,
    tiendas: tiendas(m.tiendas),
    cambio: porcentajeConSigno(m.cambioPct),
    ancho: maximo > 0 ? Math.max(UMBRALES.barraMinima, (Math.abs(m.cambioPct) / maximo) * 100) : UMBRALES.barraMinima,
  });
  return { bajan: bajan.map(fila), suben: suben.map(fila), total: bajan.length + suben.length };
}

export function tituloDeMovers({ bajan, suben }, dias) {
  let titulo = 'Lo que más bajó y lo que más subió';
  if (!bajan.length) titulo = 'Lo que más subió';
  else if (!suben.length) titulo = 'Lo que más bajó';
  return {
    titulo,
    texto: `Cambio en ${dias} días. Sólo categorías que venden 7 tiendas o más, para que una sola no mueva el número.`,
  };
}

export function dominioDeRubros({ filas, inflacion, dolar }) {
  const valores = [0, ...filas.map(f => f.cambioPct)];
  if (inflacion && esNumero(inflacion.mensualPct)) valores.push(inflacion.mensualPct);
  if (dolar && esNumero(dolar.variacionPct)) valores.push(dolar.variacionPct);
  const min = Math.min(...valores);
  const max = Math.max(...valores);
  const margen = Math.max((max - min) * 0.12, 0.3);
  return { lo: min - margen, hi: max + margen };
}

export function porcentajeEn(valor, dominio) {
  return ((valor - dominio.lo) / (dominio.hi - dominio.lo)) * 100;
}

export function barraEntre(desde, hasta, dominio) {
  const a = porcentajeEn(Math.min(desde, hasta), dominio);
  const b = porcentajeEn(Math.max(desde, hasta), dominio);
  return { a, w: b - a };
}

export function disposicionDeEtiquetas(inflacion, dolar) {
  if (inflacion === null || dolar === null) return { inflacion: 'centro', dolar: 'centro' };
  if (Math.abs(inflacion - dolar) >= UMBRALES.etiquetasJuntas) return { inflacion: 'centro', dolar: 'centro' };
  return inflacion <= dolar ? { inflacion: 'izq', dolar: 'der' } : { inflacion: 'der', dolar: 'izq' };
}

export function modeloDeGrafico({ filas, inflacion, dolar, dias }) {
  const dominio = dominioDeRubros({ filas, inflacion, dolar });
  const hayInflacion = dias === 30 && inflacion && esNumero(inflacion.mensualPct);
  const referencia = hayInflacion ? inflacion.mensualPct : 0;
  const posInflacion = hayInflacion ? porcentajeEn(inflacion.mensualPct, dominio) : null;
  const hayDolar = dolar && esNumero(dolar.variacionPct);
  const posDolar = hayDolar ? porcentajeEn(dolar.variacionPct, dominio) : null;
  return {
    dominio,
    cero: porcentajeEn(0, dominio),
    referencia: porcentajeEn(referencia, dominio),
    inflacion: hayInflacion ? { pos: posInflacion, texto: porcentajeConSigno(inflacion.mensualPct) } : null,
    dolar: hayDolar ? { pos: posDolar, texto: porcentajeConSigno(dolar.variacionPct) } : null,
    etiquetas: disposicionDeEtiquetas(posInflacion, posDolar),
    filas: filas.map(f => ({
      clave: f.clave,
      cambio: porcentajeConSigno(f.cambioPct),
      suben: esNumero(f.subenPct) ? `${Math.round(f.subenPct)}%` : '',
      subenPct: esNumero(f.subenPct) ? Math.max(0, Math.min(100, f.subenPct)) : 0,
      tono: f.cambioPct > referencia ? 'sube' : 'baja',
      punto: porcentajeEn(f.cambioPct, dominio),
      barra: barraEntre(0, f.cambioPct, dominio),
    })),
  };
}

export function notaDeRubrosSinHistorial(claves, dias) {
  if (!claves?.length) return null;
  const nombres = claves.map(c => rubroLabel(c).toLowerCase());
  const lista = nombres.length > 1 ? `${nombres.slice(0, -1).join(', ')} y ${nombres.at(-1)}` : nombres[0];
  const verbo = nombres.length > 1 ? 'se suman cuando junten' : 'se suma cuando junte';
  return `${mayuscula(lista)} ${verbo} ${dias} días de historial.`;
}

export function textoDeHistorialCorto({ rubro, dias, hayAlternativa }) {
  const alternativa = hayAlternativa ? ' Mientras tanto podés comparar contra la semana pasada.' : '';
  if (rubro) return `${rubroLabel(rubro)} todavía no junta ${dias} días de precios para comparar.${alternativa}`;
  return `Todavía no guardamos ${dias} días de precios y esta vista los necesita.${alternativa}`;
}

export function rangosDeFiltro(datos, rubro) {
  const filtro = rubro || null;
  return (datos?.rangos ?? []).filter(r => r.rubro === filtro);
}

const porMediana = (a, b) => a.precios.p50 - b.precios.p50;

export function filasDeRangos({ rangos, rubro, cantidad, todas }) {
  if (todas) return [...rangos].sort(porMediana);
  let elegidas = [];
  if (!rubro) {
    elegidas = CATEGORIAS_INICIALES.map(c => rangos.find(r => r.categoria === c)).filter(Boolean).slice(0, cantidad);
  }
  for (const r of rangos) {
    if (elegidas.length >= cantidad) break;
    if (!elegidas.includes(r)) elegidas.push(r);
  }
  return elegidas.slice(0, cantidad).sort(porMediana);
}

export function categoriaInicial(rangos) {
  const preferida = rangos.find(r => r.categoria === CATEGORIA_POR_DEFECTO);
  return (preferida ?? rangos[0])?.categoria ?? '';
}

export function categoriasOrdenadas(rangos) {
  return rangos.map(r => r.categoria).sort((a, b) => a.localeCompare(b, 'es', { sensitivity: 'base' }));
}

export function formatoCorto(valor) {
  if (valor < 1000) return `$${entero(Math.round(valor))}`;
  if (valor < 1e6) return `$${FORMATO_CORTO.format(valor / 1000)} mil`;
  return `$${FORMATO_CORTO.format(valor / 1e6)} M`;
}

export function dominioDePrecios(rangos, extra = []) {
  const minimos = [...rangos.map(r => r.precios.p10), ...extra].filter(v => v > 0);
  const maximos = [...rangos.map(r => r.precios.p90), ...extra].filter(v => v > 0);
  if (!minimos.length) return { lo: Math.log(1000), hi: Math.log(1e6) };
  return { lo: Math.log(Math.min(...minimos) * 0.55), hi: Math.log(Math.max(...maximos) * 1.15) };
}

export function posicionDePrecio(valor, dominio) {
  const t = (Math.log(Math.max(valor, 1)) - dominio.lo) / (dominio.hi - dominio.lo);
  return Math.max(0, Math.min(100, t * 100));
}

export function marcasDePrecios(dominio) {
  return TICKS_BASE
    .filter(v => Math.log(v) > dominio.lo && Math.log(v) < dominio.hi)
    .map(v => ({ valor: v, texto: formatoCorto(v), pos: posicionDePrecio(v, dominio) }));
}

export function cajaDePrecios(precios, dominio) {
  const p10 = posicionDePrecio(precios.p10, dominio);
  const p25 = posicionDePrecio(precios.p25, dominio);
  const p50 = posicionDePrecio(precios.p50, dominio);
  const p75 = posicionDePrecio(precios.p75, dominio);
  const p90 = posicionDePrecio(precios.p90, dominio);
  return { linea: { a: p10, w: p90 - p10 }, caja: { a: p25, w: p75 - p25 }, mediana: p50 };
}

export function dominioDeCategoria(precios) {
  return { lo: Math.log(precios.p10 / 1.6), hi: Math.log(precios.p90 * 1.6) };
}

export function fraseDeEstaCaro(resultado) {
  const { masCarosPct, categoria } = resultado;
  const barato = Math.round(masCarosPct);
  if (masCarosPct >= UMBRALES.casiTodos) return { tono: 'baja', antes: 'Cuesta menos que ', destacado: 'casi todos', despues: ` en ${categoria}` };
  if (masCarosPct <= 100 - UMBRALES.casiTodos) return { tono: 'sube', antes: 'Cuesta más que ', destacado: 'casi todos', despues: ` en ${categoria}` };
  if (masCarosPct <= UMBRALES.muyCaro) {
    return { tono: 'sube', antes: 'Cuesta más que ', destacado: `${100 - barato} de cada 100`, despues: ` en ${categoria}` };
  }
  const tono = masCarosPct >= UMBRALES.muyBarato ? 'baja' : 'neutro';
  return { tono, antes: 'Cuesta menos que ', destacado: `${barato} de cada 100`, despues: ` en ${categoria}` };
}

export function pieDeEstaCaro(resultado) {
  return `Entre ${entero(resultado.productos)} productos de ${tiendas(resultado.tiendas)}.`;
}

export function partesDeDescuentos(d) {
  const total = d.tachados || 1;
  return [
    { tipo: 'confirmado', n: d.confirmados, ancho: (d.confirmados / total) * 100 },
    { tipo: 'dudoso', n: d.dudosos, ancho: (d.dudosos / total) * 100 },
    { tipo: 'sin', n: d.sinConfirmar, ancho: (d.sinConfirmar / total) * 100 },
  ];
}

export function tituloDeDescuentos(d) {
  const cada100 = (d.confirmados / d.tachados) * 100;
  const n = Math.round(cada100);
  const cantidad = n < 1 ? 'menos de 1' : String(n);
  return {
    titulo: `El historial confirma ${cantidad} de cada 100 descuentos`,
    texto: `Hay ${entero(d.tachados)} ${plural(d.tachados, 'precio tachado', 'precios tachados')}. Que uno no esté confirmado no quiere decir que sea falso: puede faltar historial.`,
  };
}

export function leyendaDeDescuentos(d) {
  return [
    { tipo: 'confirmado', n: d.confirmados, texto: plural(d.confirmados, 'confirmado por el historial', 'confirmados por el historial') },
    { tipo: 'dudoso', n: d.dudosos, texto: plural(d.dudosos, 'dudoso, con una rebaja mínima', 'dudosos, con una rebaja mínima') },
    { tipo: 'sin', n: d.sinConfirmar, texto: 'sin confirmar todavía' },
  ];
}

export function tiendasDeDescuentos(d) {
  const lista = (d.tiendas ?? []).filter(t => t.confirmados > 0);
  const maximo = Math.max(0, ...lista.map(t => t.confirmadosPct));
  return lista.map(t => ({
    clave: t.sitio,
    nombre: etiquetaDeTienda(t.sitio),
    texto: `${porcentaje(t.confirmadosPct)}%`,
    ancho: maximo > 0 ? (t.confirmadosPct / maximo) * 100 : 0,
  }));
}

export function minimoDeTiendas(rubro) {
  return rubro ? UMBRALES.tiendasMinimasRubro : UMBRALES.tiendasMinimasTotal;
}

export function lineaDeFuentes(datos) {
  const precios = diaYMesLargo(datos.precios);
  const dolar = datos.dolar?.fecha;
  const dolarAparte = dolar && dolar !== datos.precios ? diaYMesLargo(dolar) : null;
  const partes = [];
  if (precios && dolarAparte) partes.push(`Precios al ${precios}, dólar oficial al ${dolarAparte}.`);
  else if (precios) partes.push(`Precios${datos.dolar ? ' y dólar oficial' : ''} al ${precios}.`);
  const mes = datos.inflacion ? mesLargo(datos.inflacion.fecha) : null;
  if (mes) partes.push(`Inflación de ${mes}.`);
  return partes.join(' ');
}

export function anuncioDeMercado({ dias, rubro, cargando, error }) {
  if (error) return 'No pudimos leer los precios.';
  if (cargando) return 'Cargando el análisis de mercado.';
  return `Mostrando ${dias} días, ${rubro ? rubroLabel(rubro) : 'todos los rubros'}.`;
}
