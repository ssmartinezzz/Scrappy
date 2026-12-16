function pct(n) {
  return `${Number.isInteger(n) ? n : String(n).replace('.', ',')}%`;
}

export function textoPromoCorta(mejor) {
  if (!mejor?.medio) return '';
  const destino = mejor.red ? `${mejor.medio} ${mejor.red}` : mejor.medio;
  if (mejor.tipo === 'cuotas_sin_interes' && mejor.cuotas > 0) return `${textoPromoLarga(mejor)} con ${destino}`;
  if (mejor.tipo === 'descuento' && mejor.pct > 0) return `${pct(mejor.pct)} con ${destino}`;
  return '';
}

export function textoPromoLarga(p) {
  if (p?.tipo === 'cuotas_sin_interes' && p.cuotas > 0) {
    return `${p.cuotas} ${p.cuotas === 1 ? 'cuota' : 'cuotas'} sin interés`;
  }
  if (p?.tipo === 'descuento' && p.pct > 0) return `${pct(p.pct)} de descuento`;
  if (p?.tipo === 'recargo' && p.pct > 0) return `${pct(p.pct)} de recargo`;
  return '';
}

function diaMes(iso) {
  const m = /^\d{4}-(\d{2})-(\d{2})$/.exec(iso ?? '');
  return m ? `${Number(m[2])}/${Number(m[1])}` : null;
}

export function vigenciaTexto(p) {
  const desde = diaMes(p?.vigenciaDesde);
  const hasta = diaMes(p?.vigenciaHasta);
  if (desde && hasta) return `Del ${desde} al ${hasta}`;
  if (hasta) return `Hasta el ${hasta}`;
  if (desde) return `Desde el ${desde}`;
  return null;
}

const DIA = '(?:lunes|martes|mi[eé]rcoles|jueves|viernes|s[aá]bados?|domingos?)';
const DIAS = new RegExp(`\\blos\\s+${DIA}(?:(?:,\\s*|\\s+y\\s+)${DIA})*`, 'i');
const TOPE = /\btope\s+(?:de\s+)?\$\s?(\d{1,3}(?:\.\d{3})+|\d+)(\s+por\s+(?:compra|mes|cuenta|persona))?/i;

function capitalizar(texto) {
  return texto.charAt(0).toUpperCase() + texto.slice(1);
}

export function condicionDeTexto(textoFuente) {
  if (typeof textoFuente !== 'string') return null;
  const dias = DIAS.exec(textoFuente);
  const tope = TOPE.exec(textoFuente);
  const partes = [
    dias && capitalizar(dias[0].replace(/\s+/g, ' ')),
    tope && `Tope $${tope[1]}${tope[2] ?? ''}`,
  ].filter(Boolean);
  return partes.length ? partes.join(' · ') : null;
}

function condicionDe(p) {
  return [condicionDeTexto(p.textoFuente), vigenciaTexto(p)].filter(Boolean).join(' · ') || null;
}

const ORDEN_TIPO = { descuento: 0, cuotas_sin_interes: 1, recargo: 2 };

function magnitud(p) {
  return p.tipo === 'cuotas_sin_interes' ? p.cuotas : p.pct;
}

function claveGrupo(p) {
  const base = `${p.tipo}|${magnitud(p)}`;
  return p.tipo === 'descuento' ? `${base}|${p.medio?.nombre}` : base;
}

function tituloGrupo(tipo, medio, esReintegro) {
  if (tipo === 'cuotas_sin_interes') return 'Cuotas sin interés';
  const sustantivo = esReintegro ? 'reintegro' : 'descuento';
  if (tipo === 'descuento') return `De ${sustantivo} con ${medio}`;
  return 'De recargo';
}

function agrupar(lista, clave) {
  const grupos = new Map();
  for (const item of lista) {
    const k = clave(item);
    if (grupos.has(k)) grupos.get(k).push(item);
    else grupos.set(k, [item]);
  }
  return grupos;
}

function resumirMedio(nombre, promos) {
  const condiciones = promos.map(condicionDe);
  const unica = condiciones.every(c => c && c === condiciones[0]) ? condiciones[0] : null;
  const redes = [...new Set(promos.map(p => p.red?.nombre).filter(Boolean))];
  return { nombre, redes, condicion: unica };
}

function armarGrupo(promos) {
  const primera = promos[0];
  const porMedio = agrupar(promos, p => p.medio?.nombre ?? '');
  const medios = [...porMedio].map(([nombre, lista]) => resumirMedio(nombre, lista));
  const esReintegro = promos.some(p => /reintegro/i.test(p.textoFuente ?? ''));
  const cifra = primera.tipo === 'cuotas_sin_interes' ? String(primera.cuotas) : pct(primera.pct);
  return {
    clave: claveGrupo(primera),
    tipo: primera.tipo,
    orden: [ORDEN_TIPO[primera.tipo] ?? 3, -magnitud(primera)],
    n: promos.length,
    cifra,
    titulo: tituloGrupo(primera.tipo, medios[0].nombre, esReintegro),
    medios,
  };
}

export function agruparPromos(promos) {
  const validas = (promos ?? []).filter(p => textoPromoLarga(p));
  const grupos = [...agrupar(validas, claveGrupo).values()].map(armarGrupo);
  return grupos.sort((a, b) => a.orden[0] - b.orden[0] || a.orden[1] - b.orden[1]);
}
