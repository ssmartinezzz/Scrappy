import { useCallback, useEffect, useState } from 'react';
import { fetchMarcasBrowser } from '../api';

const SIN_PEDIDO = { de: null, info: null, error: false };

export function useInfoMarca(buscada, deLaLista) {
  const clave = buscada.toLowerCase();
  const [pedido, setPedido] = useState(SIN_PEDIDO);
  const [intento, setIntento] = useState(0);
  const hayEnLista = !!deLaLista;

  useEffect(() => {
    if (!clave || hayEnLista) return undefined;
    let cancelado = false;
    setPedido(SIN_PEDIDO);
    fetchMarcasBrowser({ marca: clave })
      .then(d => { if (!cancelado) setPedido({ de: clave, info: d?.marcas?.[0] ?? null, error: false }); })
      .catch(() => { if (!cancelado) setPedido({ de: clave, info: null, error: true }); });
    return () => { cancelado = true; };
  }, [clave, hayEnLista, intento]);

  const reintentar = useCallback(() => setIntento(n => n + 1), []);
  const respondido = !hayEnLista && pedido.de === clave;
  const info = deLaLista ?? (respondido ? pedido.info : null);

  return {
    info,
    error: respondido && pedido.error,
    desconocida: respondido && !pedido.error && !pedido.info,
    reintentar,
  };
}
