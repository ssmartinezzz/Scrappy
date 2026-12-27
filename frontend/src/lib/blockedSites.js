const BLOQUEO = /\bHTTP (?:403|429)\b|bloqueado por la tienda/i;

export function esBloqueo(fallido) {
  return BLOQUEO.test(String(fallido?.error ?? ''));
}

const MAX_MOTIVO = 80;

export function motivoCorto(error) {
  const texto = String(error ?? '').trim();
  if (!texto) return '';
  const http = /\bHTTP (\d{3})\b/i.exec(texto);
  if (http) return `HTTP ${http[1]}`;
  if (/has been closed/i.test(texto)) return 'Navegador cerrado';
  if (/time(?:d )?out/i.test(texto)) return 'Timeout';
  const mensaje = /message='([^\n']+)/.exec(texto);
  const linea = (mensaje ? mensaje[1] : texto.split('\n')[0]).trim();
  return linea.length > MAX_MOTIVO ? `${linea.slice(0, MAX_MOTIVO - 1)}…` : linea;
}

export function agruparPorCausa(fallidos) {
  const { bloqueados, reintentables } = clasificarFallidos(fallidos);
  return [
    { causa: 'error', nombre: 'Error', sitios: reintentables.filter(f => !f.porDeadline) },
    { causa: 'tiempo', nombre: 'Tiempo agotado', sitios: reintentables.filter(f => f.porDeadline) },
    { causa: 'bloqueado', nombre: 'Bloqueado', nota: 'En unas horas', sitios: bloqueados },
  ].filter(g => g.sitios.length > 0);
}

export function clasificarFallidos(fallidos) {
  const lista = fallidos || [];
  return {
    bloqueados: lista.filter(esBloqueo),
    reintentables: lista.filter(f => !esBloqueo(f)),
  };
}
