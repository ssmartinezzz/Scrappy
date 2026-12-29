import { useEffect, useRef } from 'react';

export function useCuentaRegresiva(ms, { clave, corre, alTerminar }) {
  const restante = useRef(ms);
  const vuelta = useRef(clave);
  const terminar = useRef(alTerminar);
  terminar.current = alTerminar;

  useEffect(() => {
    if (vuelta.current !== clave) {
      vuelta.current = clave;
      restante.current = ms;
    }
    if (!corre) return undefined;
    const inicio = performance.now();
    const reloj = setTimeout(() => terminar.current(), restante.current);
    return () => {
      clearTimeout(reloj);
      restante.current = Math.max(0, restante.current - (performance.now() - inicio));
    };
  }, [ms, clave, corre]);
}
