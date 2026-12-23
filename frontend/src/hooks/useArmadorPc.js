import { useEffect, useRef, useState } from 'react';
import { fetchIndices, fetchPcPreferencia, fetchPcsBuilder, fmt, savePcPreferencia } from '../api';
import {
  anotarVistos, aplicarCambio, avisoDeCambio, partesElegidas, pedidoDeCambio, revisarCambio,
} from '../lib/pcArmada';
import { ELECCION_INICIAL, aPeticion, aPreferencia, desdePreferencia } from '../lib/pcs';

const SIN_RESPUESTA = 'No se pudo armar la PC.';
const SIN_CONEXION = 'Error al conectar con el servidor.';

async function buscarCambio({ base, picks, objetivo, vistos, signal }) {
  const parcial = pedidoDeCambio(picks, objetivo, vistos);
  const consultar = excluir => fetchPcsBuilder({ ...base, ...parcial, excluir }, { signal });
  const resp = await consultar(parcial.excluir);
  const reciclar = !signal.aborted && resp && parcial.excluir.length > 1;
  if (!reciclar) return { resp, reciclado: false };
  const { fijaPerdida, encontrada } = revisarCambio(picks, resp, objetivo);
  if (fijaPerdida || encontrada) return { resp, reciclado: false };
  return { resp: await consultar(parcial.excluir.slice(-1)), reciclado: true };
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
  const [cambiando, setCambiando] = useState(null);
  const [aviso, setAviso] = useState(null);
  const [vuelta, setVuelta] = useState(null);
  const [porEntrar, setPorEntrar] = useState([]);
  const controlRef = useRef(null);

  useEffect(() => () => controlRef.current?.abort(), []);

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

  function cortar() {
    controlRef.current?.abort();
    setCambiando(null);
    setAviso(null);
    setLoading(false);
  }

  function nuevaSenal() {
    cortar();
    setError(null);
    controlRef.current = new AbortController();
    return controlRef.current.signal;
  }

  async function armarCon(nueva) {
    if (nueva.gama) savePcPreferencia(aPreferencia(nueva)).catch(() => {});
    const signal = nuevaSenal();
    setLoading(true);
    try {
      const resp = await fetchPcsBuilder({ ...aPeticion(nueva), excluir: [] }, { signal });
      if (signal.aborted) return;
      if (!resp) {
        setError(SIN_RESPUESTA);
        return;
      }
      setData(resp);
      setPedido(nueva);
      setVistos(anotarVistos({}, resp.picks ?? []));
      setVuelta(null);
      setPorEntrar(partesElegidas(resp.picks ?? []));
    } catch {
      if (!signal.aborted) setError(SIN_CONEXION);
    } finally {
      if (!signal.aborted) setLoading(false);
    }
  }

  function generar() {
    setData(null);
    return armarCon(eleccion);
  }

  function rearmar(nueva) {
    setEleccion(nueva);
    return armarCon(nueva);
  }

  function reemplazar(objetivo, nueva, previas) {
    setData(nueva);
    setPorEntrar([]);
    setVuelta({ ...objetivo, antes: data, despues: nueva });
    setVistos(anotarVistos(previas, nueva.picks));
  }

  async function cambiar(objetivo) {
    const signal = nuevaSenal();
    setCambiando(objetivo.slot);
    try {
      const { resp, reciclado } = await buscarCambio({
        base: aPeticion(pedido), picks: data.picks, objetivo, vistos, signal,
      });
      if (signal.aborted) return;
      if (!resp) {
        setError(SIN_RESPUESTA);
        return;
      }
      const { fijaPerdida, encontrada } = revisarCambio(data.picks, resp, objetivo);
      if (fijaPerdida || !encontrada) {
        setAviso({ slot: objetivo.slot, texto: avisoDeCambio(objetivo, fijaPerdida, resp.mensajes) });
        return;
      }
      const actual = data.picks.filter(p => p.slot === objetivo.slot);
      reemplazar(objetivo, resp, reciclado ? anotarVistos({ ...vistos, [objetivo.slot]: [] }, actual) : vistos);
    } catch {
      if (!signal.aborted) setError(SIN_CONEXION);
    } finally {
      if (!signal.aborted) setCambiando(null);
    }
  }

  function usarCambioMasBarato() {
    cortar();
    setError(null);
    reemplazar({ slot: data.cambioMasBarato.pick.slot, plataforma: false }, aplicarCambio(data), vistos);
  }

  function deshacer() {
    cortar();
    setError(null);
    setData(vuelta.antes);
    setVuelta(null);
    setPorEntrar([]);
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
    cortar();
    setData(null);
    setError(null);
    setPorEntrar([]);
  }

  function entro(parte) {
    setPorEntrar(previas => previas.filter(p => p !== parte));
  }

  function sinEntrada() {
    setPorEntrar([]);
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
    rearmar,
    porEntrar,
    entro,
    sinEntrada,
    cambiando,
    aviso,
    vuelta: vuelta && vuelta.despues === data ? vuelta : null,
    cambiar,
    deshacer,
    usarCambioMasBarato,
    guardar,
    volver,
  };
}
