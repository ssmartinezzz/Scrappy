import { useEffect, useRef, useState } from 'react';
import { fetchPrecioDeMercado } from '../api';

const ESPERA_TECLA_MS = 250;

export function usePrecioDeMercado(categoria, digitos) {
  const [resultado, setResultado] = useState(null);
  const [fallo, setFallo] = useState(false);
  const [esperando, setEsperando] = useState(false);
  const [fijo, setFijo] = useState(null);
  const secuencia = useRef(0);
  const precio = Number(digitos);
  const pedido = categoria && precio > 0;

  useEffect(() => {
    secuencia.current += 1;
    const mia = secuencia.current;
    if (!pedido) {
      setEsperando(false);
      setFallo(false);
      return undefined;
    }
    setEsperando(true);
    const temporizador = setTimeout(async () => {
      setFijo(precio);
      try {
        const r = await fetchPrecioDeMercado(categoria, precio);
        if (mia !== secuencia.current) return;
        setResultado(r);
        setFallo(false);
      } catch {
        if (mia === secuencia.current) setFallo(true);
      }
      if (mia === secuencia.current) setEsperando(false);
    }, ESPERA_TECLA_MS);
    return () => clearTimeout(temporizador);
  }, [categoria, precio, pedido]);

  return { resultado: pedido ? resultado : null, fallo: pedido && fallo, esperando: pedido && esperando, fijo: pedido ? fijo : null };
}
