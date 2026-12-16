const MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'];
const MESES_CORTOS = ['ene', 'feb', 'mar', 'abr', 'may', 'jun', 'jul', 'ago', 'sep', 'oct', 'nov', 'dic'];
const FORMATO_PCT = new Intl.NumberFormat('es-AR', { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const FORMATO_ENTERO = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 0 });
const BASE_COSTO = 100000;
const MESES_VENTANA = 12;
const CAMBIO_MINIMO = 0.05;

const esNumero = n => typeof n === 'number' && Number.isFinite(n);

export function partesDeFecha(fecha) {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(fecha ?? ''));
  if (!m) return null;
  const [anio, mes, dia] = [Number(m[1]), Number(m[2]), Number(m[3])];
  return mes >= 1 && mes <= 12 ? { anio, mes, dia } : null;
}

export function mesLargo(fecha) {
  const p = partesDeFecha(fecha);
  return p ? MESES[p.mes - 1] : null;
}

export function mesCorto(fecha) {
  const p = partesDeFecha(fecha);
  return p ? MESES_CORTOS[p.mes - 1] : null;
}

export function mesYAnio(fecha) {
  const p = partesDeFecha(fecha);
  return p ? `${MESES[p.mes - 1]} de ${p.anio}` : null;
}

export function diaYMesCorto(fecha) {
  const p = partesDeFecha(fecha);
  return p ? `${p.dia} ${MESES_CORTOS[p.mes - 1]}` : null;
}

export function diaBarraMes(fecha) {
  const p = partesDeFecha(fecha);
  return p ? `${p.dia}/${p.mes}` : null;
}

export function esHoy(fecha, ahora = new Date()) {
  const p = partesDeFecha(fecha);
  return !!p && p.anio === ahora.getFullYear() && p.mes === ahora.getMonth() + 1 && p.dia === ahora.getDate();
}

export function porcentaje(valor) {
  return esNumero(valor) ? FORMATO_PCT.format(valor) : null;
}

export function porcentajeConSigno(valor) {
  const texto = porcentaje(valor);
  if (texto === null) return null;
  if (Math.abs(valor) < CAMBIO_MINIMO) return '0,0%';
  return valor > 0 ? `+${texto}%` : `−${FORMATO_PCT.format(Math.abs(valor))}%`;
}

export function pesos(valor) {
  return esNumero(valor) ? `$${FORMATO_ENTERO.format(valor)}` : null;
}

export function variacionesMensuales(ultimos) {
  if (!Array.isArray(ultimos) || ultimos.length < 2) return [];
  const valores = ultimos.map(u => u?.valor);
  if (!valores.every(v => esNumero(v) && v > 0)) return [];
  return ultimos.slice(1).map((u, i) => ({ fecha: u.fecha, pct: (valores[i + 1] / valores[i] - 1) * 100 }));
}

export function extremoDeUltimaVariacion(variaciones) {
  if (!Array.isArray(variaciones) || variaciones.length < MESES_VENTANA) return null;
  const ventana = variaciones.slice(-MESES_VENTANA).map(v => v.pct);
  const ultima = ventana.at(-1);
  const previas = ventana.slice(0, -1);
  if (previas.every(p => ultima < p)) return 'la más baja en 12 meses';
  if (previas.every(p => ultima > p)) return 'la más alta en 12 meses';
  return null;
}

export function costoHoy(interanual) {
  return esNumero(interanual) ? BASE_COSTO * (1 + interanual / 100) : null;
}

function sentidoDelCambio(variacion) {
  if (!esNumero(variacion) || Math.abs(variacion) < CAMBIO_MINIMO) return 'igual';
  return variacion > 0 ? 'sube' : 'baja';
}

export function frasePrecioDolar(variacion) {
  if (!esNumero(variacion)) return null;
  const sentido = sentidoDelCambio(variacion);
  if (sentido === 'igual') return 'sin cambios en un mes';
  const verbo = sentido === 'sube' ? 'subió' : 'bajó';
  return `${verbo} ${FORMATO_PCT.format(Math.abs(variacion))}% en un mes`;
}

function datosUtiles(serie) {
  return !!serie && serie.confianza !== 'sin_datos';
}

export function tieneInflacion(ipc) {
  return datosUtiles(ipc) && esNumero(ipc.variacionMensual);
}

export function tieneDolar(usd) {
  return datosUtiles(usd) && esNumero(usd.ultimoValor);
}

export function puntosDeLinea(ultimos) {
  const valores = (ultimos ?? []).map(u => u?.valor);
  if (valores.length < 2 || !valores.every(esNumero)) return [];
  const min = Math.min(...valores);
  const rango = Math.max(...valores) - min;
  return valores.map((v, i) => ({
    x: (i / (valores.length - 1)) * 100,
    y: rango === 0 ? 50 : 100 - ((v - min) / rango) * 100,
  }));
}
