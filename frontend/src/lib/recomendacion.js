export function deflactorLabel(data) {
  return data?.indice === 'USD_OFICIAL' ? 'ajustado por dólar oficial' : 'ajustado por inflación';
}

export function notaConfianza(data) {
  if (data?.confianza === 'sin_datos') return 'sin datos de índice';
  if (data?.confianza === 'extrapolado') return `estimado (${data.diasExtrapolados} días proyectados)`;
  return null;
}
