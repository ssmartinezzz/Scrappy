export function unirSeries(tiendas) {
  const filas = new Map();
  for (const { id, puntos } of tiendas) {
    for (const { t, precio } of puntos) {
      const fila = filas.get(t) ?? { t };
      fila[id] = precio;
      filas.set(t, fila);
    }
  }
  return [...filas.values()].sort((a, b) => a.t - b.t);
}

export function anexarSeries(filas, tiendas) {
  if (!tiendas.length) return filas;
  const porT = new Map(filas.map(f => [f.t, { ...f }]));
  for (const extra of unirSeries(tiendas)) {
    const { t, ...valores } = extra;
    porT.set(t, Object.assign(porT.get(t) ?? { t }, valores));
  }
  return [...porT.values()].sort((a, b) => a.t - b.t);
}

export function masBarato(tiendas) {
  let mejor = null;
  for (const t of tiendas) {
    if (t.stock === 'sin_stock') continue;
    if (!mejor || t.precio < mejor.precio) mejor = t;
  }
  return mejor ? mejor.id : null;
}

export function vigentesEn(tiendas, t) {
  const out = {};
  for (const { id, puntos } of tiendas) {
    let vigente = null;
    for (const p of puntos) {
      if (p.t > t) break;
      vigente = p.precio;
    }
    out[id] = vigente;
  }
  return out;
}

export function recortarAVentana(puntos, desde, hasta) {
  const previo = puntos.findLast(p => p.t < desde);
  const dentro = puntos.filter(p => p.t >= desde && p.t <= hasta);
  if (previo && (!dentro.length || dentro[0].t > desde)) dentro.unshift({ t: desde, precio: previo.precio });
  return dentro;
}
