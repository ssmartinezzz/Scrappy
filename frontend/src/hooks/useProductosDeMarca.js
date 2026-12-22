import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchData } from '../api';

const PAGE_SIZE = 48;
const MINIMOS_SIZE = 10;
const SIN_NADA = {};
const VACIO = { clave: null, prods: [], total: 0, cursor: null, error: false, errorMas: false, segmentosStats: SIN_NADA };

export function useProductosDeMarca({ marca, categoria, badge, orden }) {
  const clave = JSON.stringify([marca, categoria, badge, orden]);
  const [estado, setEstado] = useState(VACIO);
  const [intento, setIntento] = useState(0);
  const generacion = useRef(0);
  const ocupado = useRef(false);
  const cursor = useRef(null);
  const pedidos = useRef(null);

  const filtros = useCallback(extra => ({
    marca,
    ...(categoria && { categoria }),
    ...(badge && { badge }),
    size: PAGE_SIZE,
    orden,
    ...extra,
  }), [marca, categoria, badge, orden]);

  useEffect(() => {
    if (!marca) return undefined;
    const mia = ++generacion.current;
    const control = new AbortController();
    pedidos.current = control;
    ocupado.current = false;
    cursor.current = null;
    setEstado(previo => ({ ...previo, clave: null, error: false, errorMas: false }));
    const fallar = () => {
      if (generacion.current === mia) setEstado({ ...VACIO, clave, error: true });
    };
    fetchData(filtros({ page: 0 }), { signal: control.signal })
      .then(d => {
        if (generacion.current !== mia) return;
        if (!d) {
          fallar();
          return;
        }
        cursor.current = d.nextCursor || null;
        setEstado({
          ...VACIO,
          clave,
          prods: d.productos || [],
          total: d.meta?.total || 0,
          cursor: cursor.current,
          segmentosStats: d.meta?.segmentosStats || SIN_NADA,
        });
      })
      .catch(fallar);
    return () => {
      generacion.current += 1;
      control.abort();
    };
  }, [marca, clave, intento, filtros]);

  const cargarMas = useCallback(async () => {
    if (ocupado.current || !cursor.current) return;
    const mia = generacion.current;
    ocupado.current = true;
    setEstado(previo => ({ ...previo, errorMas: false }));
    let d = null;
    try {
      d = await fetchData(filtros({ cursor: cursor.current }), { signal: pedidos.current?.signal });
    } catch {
      d = null;
    }
    if (generacion.current !== mia) return;
    ocupado.current = false;
    if (!d) {
      setEstado(previo => ({ ...previo, errorMas: true }));
      return;
    }
    cursor.current = d.nextCursor || null;
    setEstado(previo => {
      const vistos = new Set(previo.prods.map(p => p.url));
      return {
        ...previo,
        prods: [...previo.prods, ...(d.productos || []).filter(p => !vistos.has(p.url))],
        cursor: d.nextCursor || null,
        segmentosStats: { ...previo.segmentosStats, ...d.meta?.segmentosStats },
      };
    });
  }, [filtros]);

  const reintentar = useCallback(() => setIntento(n => n + 1), []);
  const vigente = estado.clave === clave;

  return {
    ...estado,
    prods: vigente ? estado.prods : [],
    total: vigente ? estado.total : 0,
    hayMas: vigente && !!estado.cursor,
    cargando: !vigente,
    error: vigente && estado.error,
    cargarMas,
    reintentar,
  };
}

export function useMinimosDeMarca(marca) {
  const [estado, setEstado] = useState({ de: null, prods: [] });

  useEffect(() => {
    if (!marca) return undefined;
    const control = new AbortController();
    let cancelado = false;
    fetchData({ marca, badge: 'all_time_low', size: MINIMOS_SIZE, page: 0, orden: 'precio_asc' }, { signal: control.signal })
      .then(d => { if (!cancelado) setEstado({ de: marca, prods: d?.productos || [] }); })
      .catch(() => { if (!cancelado) setEstado({ de: marca, prods: [] }); });
    return () => {
      cancelado = true;
      control.abort();
    };
  }, [marca]);

  return estado.de === marca ? estado.prods : [];
}
