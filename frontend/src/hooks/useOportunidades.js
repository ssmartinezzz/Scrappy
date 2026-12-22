import { useEffect, useState } from 'react';
import { fetchData } from '../api';
import { EXCLUIR_CATEGORIAS, SENALES_OTRAS, SENALES_POSITIVAS } from '../lib/oportunidades';

const TAMANO_PRINCIPAL = 32;
const SIN_VALORES = {};

const alcance = rubro => ({ rubro, excluirCategoria: EXCLUIR_CATEGORIAS });

async function contar(rubro, filtros, signal) {
  try {
    const r = await fetchData({ ...alcance(rubro), ...filtros, size: 1 }, { signal });
    return r ? (r.meta?.total ?? 0) : null;
  } catch {
    return null;
  }
}

async function leerPrincipales(rubro, signal) {
  const respuestas = await Promise.all(SENALES_POSITIVAS.map(s => (
    fetchData({ badge: s.badge, ...alcance(rubro), orden: s.orden, size: TAMANO_PRINCIPAL }, { signal })
  )));
  if (respuestas.some(r => !r)) throw new Error('oportunidades');
  return respuestas;
}

function armarPrincipal(respuestas) {
  const listas = {};
  const totales = {};
  SENALES_POSITIVAS.forEach((s, i) => {
    listas[s.badge] = respuestas[i].productos || [];
    totales[s.badge] = respuestas[i].meta?.total || 0;
  });
  const segmentosStats = Object.assign({}, ...respuestas.map(r => r.meta?.segmentosStats));
  return { listas, totales, segmentosStats };
}

async function leerTodo(rubro, aplicar, signal) {
  const principal = armarPrincipal(await leerPrincipales(rubro, signal));
  const total = contar(rubro, {}, signal);
  SENALES_OTRAS.forEach(s => {
    void contar(rubro, { badge: s.badge }, signal).then(n => { if (n !== null) aplicar({ [s.badge]: n }); });
  });
  const sinNada = SENALES_POSITIVAS.every(s => principal.totales[s.badge] === 0);
  if (sinNada) {
    const n = await total;
    if (n !== null) aplicar({ total: n });
  } else {
    void total.then(n => { if (n !== null) aplicar({ total: n }); });
  }
  return principal;
}

export function useOportunidades(rubro) {
  const [principal, setPrincipal] = useState(null);
  const [extra, setExtra] = useState({ rubro, valores: SIN_VALORES });
  const [cargando, setCargando] = useState(true);
  const [intento, setIntento] = useState(0);

  useEffect(() => {
    let vigente = true;
    const pedidos = new AbortController();
    setCargando(true);
    setPrincipal(previo => (previo?.error ? null : previo));
    const aplicar = cambio => {
      if (!vigente) return;
      setExtra(previo => ({
        rubro, valores: { ...(previo.rubro === rubro ? previo.valores : SIN_VALORES), ...cambio },
      }));
    };
    leerTodo(rubro, aplicar, pedidos.signal).then(
      r => { if (vigente) { aplicar(SIN_VALORES); setPrincipal(r); setCargando(false); } },
      () => { if (vigente) { aplicar(SIN_VALORES); setPrincipal({ error: true }); setCargando(false); } },
    );
    return () => { vigente = false; pedidos.abort(); };
  }, [rubro, intento]);

  return { principal, extra: extra.valores, cargando, reintentar: () => setIntento(n => n + 1) };
}
