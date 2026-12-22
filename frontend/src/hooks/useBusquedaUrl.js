import { useCallback, useEffect, useRef, useState } from 'react';

const ESPERA_BUSQUEDA_MS = 350;

export function useBusquedaUrl(q, activa, cambiar) {
  const [texto, setTexto] = useState(q);
  const escrito = useRef(q);

  useEffect(() => {
    if (q === escrito.current) return;
    escrito.current = q;
    setTexto(q);
  }, [q]);

  useEffect(() => {
    if (!activa || texto === escrito.current) return undefined;
    const t = setTimeout(() => {
      escrito.current = texto;
      cambiar('q', texto, '');
    }, ESPERA_BUSQUEDA_MS);
    return () => clearTimeout(t);
  }, [texto, activa, cambiar]);

  const olvidar = useCallback(() => {
    escrito.current = '';
    setTexto('');
  }, []);

  const borrar = useCallback(() => {
    olvidar();
    cambiar('q', '', '');
  }, [olvidar, cambiar]);

  return { texto, setTexto, borrar, olvidar };
}
