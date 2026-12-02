const SIN_DATO = '—';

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

export function formatFecha(valor) {
  const fecha = parseFechaApi(valor);
  if (!fecha) return SIN_DATO;
  return fecha.toLocaleDateString('es-AR', { day: '2-digit', month: '2-digit', year: 'numeric' });
}

export function formatFechaHora(valor) {
  const fecha = parseFechaApi(valor);
  if (!fecha) return SIN_DATO;
  return `${formatFecha(valor)} ${fecha.toLocaleTimeString('es-AR', {
    hour: '2-digit', minute: '2-digit', hour12: false,
  })}`;
}
