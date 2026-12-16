import { useCallback, useSyncExternalStore } from 'react';

function disponible() {
  return typeof window !== 'undefined' && typeof window.matchMedia === 'function';
}

export function useMediaQuery(consulta, inicial = true) {
  const suscribir = useCallback(aviso => {
    if (!disponible()) return () => {};
    const lista = window.matchMedia(consulta);
    lista.addEventListener('change', aviso);
    return () => lista.removeEventListener('change', aviso);
  }, [consulta]);
  const leer = useCallback(() => (disponible() ? window.matchMedia(consulta).matches : inicial), [consulta, inicial]);
  return useSyncExternalStore(suscribir, leer, () => inicial);
}
