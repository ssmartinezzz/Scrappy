import { useEffect, useState } from 'react';
import { fetchIndices, fetchPcPreferencia, fetchPcsBuilder, fmt, savePcPreferencia } from '../api';
import { aplicarCambio } from '../lib/pcArmada';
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
  const [pedido, setPedido] = useState(ELECCION_INICIAL);
  const [guardado, setGuardado] = useState({ data: null, estado: '' });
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

  async function pedir(nueva, previos) {
    setLoading(true);
    setError(null);
    try {
      const resp = await fetchPcsBuilder({ ...aPeticion(nueva), excluir: Object.values(previos).flat() });
      if (!resp) {
        setError('No se pudo armar la PC.');
        return;
      }
      setData(resp);
      setPedido(nueva);
      setVistos(acumularVistos(previos, resp.picks ?? []));
    } catch {
      setError('Error al conectar con el servidor.');
    } finally {
      setLoading(false);
    }
  }

  function armarCon(nueva) {
    if (nueva.gama) savePcPreferencia(aPreferencia(nueva)).catch(() => {});
    return pedir(nueva, {});
  }

  function generar() {
    setData(null);
    return armarCon(eleccion);
  }

  function regenerar() {
    return pedir(eleccion, vistos);
  }

  function rearmar(nueva) {
    setEleccion(nueva);
    return armarCon(nueva);
  }

  function usarCambioMasBarato() {
    const { pick } = data.cambioMasBarato;
    if (!(vistos[pick.slot] ?? []).includes(pick.url)) setVistos(acumularVistos(vistos, [pick]));
    setData(aplicarCambio(data));
  }

  async function guardar() {
    if (!data || !onSavePc) return;
    const marcar = estado => setGuardado({ data, estado });
    marcar('guardando');
    const { presupuesto, conGpu } = aPeticion(pedido);
    try {
      const ok = await onSavePc({
        nombre: `PC $${fmt(data.totalEstimado)}`,
        picks: data.picks,
        presupuesto,
        conGpu,
        gama: pedido.gama || null,
        totalEstimado: data.totalEstimado,
      });
      marcar(ok === false ? 'error' : 'guardada');
    } catch {
      marcar('error');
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
    vacia: !loading && !error && data !== null && !armada,
    pedido,
    estadoGuardado: guardado.data === data ? guardado.estado : '',
    generar,
    regenerar,
    rearmar,
    usarCambioMasBarato,
    guardar,
    volver,
  };
}
