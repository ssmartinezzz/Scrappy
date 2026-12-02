const BLOQUEO = /\bHTTP (?:403|429)\b|bloqueado por la tienda/i;

export function esBloqueo(fallido) {
  return BLOQUEO.test(String(fallido?.error ?? ''));
}

export function clasificarFallidos(fallidos) {
  const lista = fallidos || [];
  return {
    bloqueados: lista.filter(esBloqueo),
    reintentables: lista.filter(f => !esBloqueo(f)),
  };
}
