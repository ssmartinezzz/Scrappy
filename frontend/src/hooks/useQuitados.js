import { useCallback, useEffect, useRef, useState } from 'react';
import { onBeforeLogout } from '../lib/authSession';

const VACIO = { pendientes: [], fallidos: [], tanda: 0 };

async function borrarUno(borrar, entrada, opciones) {
  try {
    return await borrar(entrada, opciones) ? null : entrada;
  } catch {
    return entrada;
  }
}

export function useQuitados({ entradas, borrar, sacar, devolver }) {
  const [estado, setEstado] = useState(VACIO);
  const actual = useRef(estado);
  const acciones = useRef(null);
  const enCurso = useRef(Promise.resolve());
  acciones.current = { borrar, sacar, devolver };

  const cambiar = useCallback(parte => {
    actual.current = { ...actual.current, ...parte };
    setEstado(actual.current);
  }, []);

  const devolverTodas = useCallback(lista => {
    for (const entrada of lista.toReversed()) acciones.current.devolver(entrada);
  }, []);

  const enviar = useCallback(async (lote, opciones) => {
    const respuestas = await Promise.all(lote.map(e => borrarUno(acciones.current.borrar, e, opciones)));
    const fallidos = respuestas.filter(Boolean);
    if (fallidos.length === 0) return;
    devolverTodas(fallidos);
    cambiar({ fallidos: [...actual.current.fallidos, ...fallidos] });
  }, [cambiar, devolverTodas]);

  const quitar = useCallback(entrada => {
    const { pendientes, fallidos, tanda } = actual.current;
    acciones.current.sacar(entrada);
    cambiar({
      pendientes: [...pendientes, entrada],
      fallidos: fallidos.filter(f => f.clave !== entrada.clave),
      tanda: tanda + 1,
    });
  }, [cambiar]);

  const confirmar = useCallback((opciones = {}) => {
    const lote = actual.current.pendientes;
    if (lote.length > 0) {
      cambiar({ pendientes: [] });
      enCurso.current = Promise.all([enCurso.current, enviar(lote, opciones)]);
    }
    return enCurso.current;
  }, [cambiar, enviar]);

  const deshacer = useCallback(() => {
    const lote = actual.current.pendientes;
    devolverTodas(lote);
    cambiar({ pendientes: [] });
    return lote;
  }, [cambiar, devolverTodas]);

  const reintentar = useCallback(() => {
    const lote = actual.current.fallidos;
    lote.forEach(e => acciones.current.sacar(e));
    cambiar({ fallidos: [] });
    enCurso.current = Promise.all([enCurso.current, enviar(lote, {})]);
  }, [cambiar, enviar]);

  const descartar = useCallback(() => cambiar({ fallidos: [] }), [cambiar]);

  useEffect(() => {
    const presentes = new Set(entradas.map(e => e.clave));
    const vigentes = estado.pendientes.filter(p => !presentes.has(p.clave));
    if (estado === actual.current && vigentes.length < estado.pendientes.length) cambiar({ pendientes: vigentes });
  }, [entradas, estado, cambiar]);

  useEffect(() => {
    const irse = () => { void confirmar({ keepalive: true }); };
    const alOcultar = () => { if (document.visibilityState === 'hidden') irse(); };
    window.addEventListener('pagehide', irse);
    document.addEventListener('visibilitychange', alOcultar);
    return () => {
      window.removeEventListener('pagehide', irse);
      document.removeEventListener('visibilitychange', alOcultar);
      irse();
    };
  }, [confirmar]);

  useEffect(() => onBeforeLogout(() => confirmar()), [confirmar]);

  return { ...estado, quitar, confirmar, deshacer, reintentar, descartar };
}
