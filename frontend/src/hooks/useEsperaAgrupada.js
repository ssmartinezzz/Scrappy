import { useCallback, useEffect, useRef } from 'react';

export function useEsperaAgrupada(ms) {
  const espera = useRef(null);
  useEffect(() => () => clearTimeout(espera.current), []);
  return useCallback((tarea, agrupada) => {
    clearTimeout(espera.current);
    if (agrupada) espera.current = setTimeout(tarea, ms);
    else tarea();
  }, [ms]);
}
