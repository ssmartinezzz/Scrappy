import { useEffect, useState } from 'react';
import { fetchHistorial, fetchRecomendacion } from '../api';

const SIN_DATOS = { puntos: [], senal: null };
const PUNTOS_MAX = 30;

function pedir(cache, clave, traer) {
  if (!cache.has(clave)) cache.set(clave, traer().catch(() => null));
  return cache.get(clave);
}

export function usePrecioGuardado(entrada, { activo, cache }) {
  const [estado, setEstado] = useState({ clave: null, ...SIN_DATOS });
  const { clave, tipo, id, disponible } = entrada;

  useEffect(() => {
    if (!activo || tipo !== 'producto') return undefined;
    let montado = true;
    void Promise.all([
      pedir(cache, `historial:${id}`, () => fetchHistorial(id)),
      disponible ? pedir(cache, `senal:${id}`, () => fetchRecomendacion(id)) : null,
    ]).then(([historial, recomendacion]) => {
      if (!montado) return;
      setEstado({ clave, puntos: (historial?.puntos || []).slice(-PUNTOS_MAX), senal: recomendacion?.senal ?? null });
    });
    return () => { montado = false; };
  }, [activo, cache, clave, disponible, id, tipo]);

  return estado.clave === clave ? estado : SIN_DATOS;
}
