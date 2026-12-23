import { useEffect, useState } from 'react';
import { fetchIndices, fetchPcPreferencia, fetchPcsBuilder, fmt, savePcPreferencia } from '../api';
import { ELECCION_INICIAL, aPeticion, aPreferencia, desdePreferencia } from '../lib/pcs';

const VISTOS_POR_SLOT = 4;

function acumularVistos(previos, picks) {
  const siguientes = { ...previos };
  for (const p of picks) {
    if (!p.url) continue;
    const yaVistos = siguientes[p.slot] ?? [];
    siguientes[p.slot] = yaVistos.includes(p.url)
      ? [p.url]
      : [...yaVistos, p.url].slice(-VISTOS_POR_SLOT);
  }
  return siguientes;
}

function tieneContenido(data) {
  return [data?.picks, data?.sinStock, data?.sinCompatible].some(lista => lista?.length > 0);
}

export function useArmadorPc(onSavePc) {
  const [eleccion, setEleccion] = useState(ELECCION_INICIAL);
  const [cotizacionUsd, setCotizacionUsd] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [data, setData] = useState(null);
  const [saving, setSaving] = useState(false);
  const [vistos, setVistos] = useState({});

  useEffect(() => {
    let vivo = true;
    fetchPcPreferencia()
      .then(pref => {
        if (vivo && pref) setEleccion(desdePreferencia(pref));
      })
      .catch(() => {});
    return () => { vivo = false; };
  }, []);

  useEffect(() => {
    let vivo = true;
    fetchIndices()
      .then(d => {
        if (!vivo) return;
        const usd = d?.usd;
        if (!usd || usd.confianza === 'sin_datos' || !usd.ultimoValor) return;
        setCotizacionUsd(usd.ultimoValor);
      })
      .catch(() => {});
    return () => { vivo = false; };
  }, []);

  async function generar(acumulando = false) {
    setLoading(true);
    setError(null);
    if (!acumulando) {
      setData(null);
      if (eleccion.gama) savePcPreferencia(aPreferencia(eleccion)).catch(() => {});
    }
    const previos = acumulando ? vistos : {};
    try {
      const resp = await fetchPcsBuilder({ ...aPeticion(eleccion), excluir: Object.values(previos).flat() });
      if (!resp) {
        setError('No se pudo armar la PC.');
        return;
      }
      setData(resp);
      setVistos(acumularVistos(previos, resp.picks ?? []));
    } catch {
      setError('Error al conectar con el servidor.');
    } finally {
      setLoading(false);
    }
  }

  async function guardar() {
    if (!data || !onSavePc || saving) return;
    setSaving(true);
    const { presupuesto, conGpu } = aPeticion(eleccion);
    try {
      await onSavePc({
        nombre: `PC $${fmt(data.totalEstimado)}`,
        picks: data.picks,
        presupuesto,
        conGpu,
        gama: eleccion.gama || null,
        totalEstimado: data.totalEstimado,
      });
    } finally {
      setSaving(false);
    }
  }

  function volver() {
    setData(null);
    setError(null);
  }

  const armada = tieneContenido(data);

  return {
    eleccion,
    setEleccion,
    cotizacionUsd,
    loading,
    error,
    data,
    armada,
    vacia: data !== null && !armada,
    saving,
    generar,
    guardar,
    volver,
  };
}
