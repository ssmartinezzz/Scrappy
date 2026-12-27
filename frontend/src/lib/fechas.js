const SIN_DATO = '—';
const DIA_Y_MES = new Intl.DateTimeFormat('es-AR', { day: 'numeric', month: 'numeric' });

export function parseFechaApi(valor) {
  if (!valor) return null;
  const texto = String(valor).trim();
  if (!texto || texto === SIN_DATO) return null;
  const normalizado = /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}/.test(texto)
    ? texto.replace(' ', 'T')
    : texto;
  const fecha = new Date(normalizado);
  return Number.isNaN(fecha.getTime()) ? null : fecha;
}

export function fechaCorta(valor) {
  const fecha = parseFechaApi(valor);
  return fecha ? DIA_Y_MES.format(fecha) : null;
}

export function formatFecha(valor) {
  const fecha = parseFechaApi(valor);
  if (!fecha) return SIN_DATO;
  return fecha.toLocaleDateString('es-AR', { day: '2-digit', month: '2-digit', year: 'numeric' });
}

const DIA_MS = 86_400_000;

export function fechaHoraCercana(valor, ahora = new Date()) {
  const fecha = parseFechaApi(valor);
  if (!fecha) return null;
  const inicioDelDia = d => new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime();
  const dias = Math.round((inicioDelDia(ahora) - inicioDelDia(fecha)) / DIA_MS);
  const hora = fecha.toLocaleTimeString('es-AR', { hour: '2-digit', minute: '2-digit', hour12: false });
  const dia = { 0: 'Hoy', 1: 'Ayer' }[dias] ?? formatFecha(valor);
  return `${dia} ${hora}`;
}

export function formatFechaHora(valor) {
  const fecha = parseFechaApi(valor);
  if (!fecha) return SIN_DATO;
  return `${formatFecha(valor)} ${fecha.toLocaleTimeString('es-AR', {
    hour: '2-digit', minute: '2-digit', hour12: false,
  })}`;
}
