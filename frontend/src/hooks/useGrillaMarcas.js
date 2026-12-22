import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchMarcasBrowser } from '../api';

const VACIO = { clave: null, rubro: '', marcas: [], total: 0, cursor: null, error: false, errorMas: false, gen: 0 };

export function useGrillaMarcas({ rubro, orden, q }, activa) {
  const clave = JSON.stringify([rubro, orden, q]);
  const [estado, setEstado] = useState(VACIO);
  const [intento, setIntento] = useState(0);
  const generacion = useRef(0);
  const pedida = useRef(null);
  const ocupado = useRef(false);

  useEffect(() => {
    const pedido = `${intento}${clave}`;
    if (!activa || pedida.current === pedido) return;
    pedida.current = pedido;
    const mia = ++generacion.current;
    ocupado.current = false;
    setEstado(previo => ({ ...previo, clave: null, cursor: null, error: false, errorMas: false }));
    fetchMarcasBrowser({ rubro, sort: orden, q })
      .then(d => {
        if (generacion.current !== mia) return;
        setEstado(previo => ({
          ...VACIO,
          clave,
          rubro,
          marcas: d?.marcas || [],
          total: d?.total || 0,
          cursor: d?.nextCursor || null,
          gen: previo.gen + 1,
        }));
      })
      .catch(() => {
        if (generacion.current !== mia) return;
        setEstado(previo => ({ ...VACIO, clave, rubro, error: true, gen: previo.gen }));
      });
  }, [activa, clave, intento, rubro, orden, q]);

  const vigente = estado.clave === clave;
  const cursor = vigente ? estado.cursor : null;

  const cargarMas = useCallback(async () => {
    if (ocupado.current || !cursor) return;
    const mia = generacion.current;
    ocupado.current = true;
    setEstado(previo => ({ ...previo, errorMas: false }));
    try {
      const d = await fetchMarcasBrowser({ rubro, sort: orden, q, cursor });
      if (generacion.current !== mia) return;
      setEstado(previo => {
        const vistas = new Set(previo.marcas.map(m => m.marca));
        return {
          ...previo,
          marcas: [...previo.marcas, ...(d?.marcas || []).filter(m => !vistas.has(m.marca))],
          cursor: d?.nextCursor || null,
        };
      });
    } catch {
      if (generacion.current === mia) setEstado(previo => ({ ...previo, errorMas: true }));
    } finally {
      if (generacion.current === mia) ocupado.current = false;
    }
  }, [rubro, orden, q, cursor]);

  const reintentar = useCallback(() => setIntento(n => n + 1), []);

  return { ...estado, cursor, cargando: !vigente, error: vigente && estado.error, cargarMas, reintentar };
}
