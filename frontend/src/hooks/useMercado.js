import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchMercado } from '../api';

const OTRO = { 7: 30, 30: 7 };

export function useMercado(dias) {
  const [datos, setDatos] = useState({});
  const [fallos, setFallos] = useState({});
  const enCurso = useRef(new Set());
  const guardados = useRef({});
  const montado = useRef(true);
  const [intento, setIntento] = useState(0);

  useEffect(() => {
    montado.current = true;
    return () => { montado.current = false; };
  }, []);

  const pedir = useCallback(async periodo => {
    if (enCurso.current.has(periodo)) return;
    enCurso.current.add(periodo);
    const { state, data } = await fetchMercado(periodo);
    enCurso.current.delete(periodo);
    if (!montado.current) return;
    if (state === 'ok') {
      guardados.current = { ...guardados.current, [periodo]: data };
      setDatos(guardados.current);
      setFallos(previo => ({ ...previo, [periodo]: null }));
    } else {
      setFallos(previo => ({ ...previo, [periodo]: state }));
    }
  }, []);

  useEffect(() => {
    if (guardados.current[dias]) return;
    setFallos(previo => ({ ...previo, [dias]: null }));
    void pedir(dias);
  }, [dias, intento, pedir]);

  const listo = Boolean(datos[dias]);
  useEffect(() => {
    if (listo && !guardados.current[OTRO[dias]]) void pedir(OTRO[dias]);
  }, [listo, dias, pedir]);

  const fallo = fallos[dias] ?? null;
  const actual = fallo ? null : datos[dias] ?? datos[OTRO[dias]] ?? null;
  let estado = 'cargando';
  if (fallo) estado = fallo;
  else if (listo) estado = 'ok';
  return {
    datos: actual,
    otro: datos[OTRO[dias]] ?? null,
    estado,
    cargando: !listo && !fallo,
    reintentar: () => setIntento(n => n + 1),
  };
}
