import { useLayoutEffect, useRef } from 'react';
import { porcentaje } from '../lib/indices';
import { VIAJE_MS, reduceMovimiento } from '../lib/motion';

const suavizar = t => 1 - (1 - t) ** 3;
const texto = valor => `${porcentaje(valor)}%`;

export function useContador(valor) {
  const nodo = useRef(null);
  const mostrado = useRef(valor);
  useLayoutEffect(() => {
    const desde = mostrado.current;
    mostrado.current = valor;
    const celda = nodo.current?.firstChild;
    if (!celda || valor === null || desde === null || desde === valor || reduceMovimiento()) return undefined;
    const inicio = performance.now();
    let cuadro = 0;
    const paso = ahora => {
      const t = Math.min(1, (ahora - inicio) / VIAJE_MS);
      celda.nodeValue = texto(desde + (valor - desde) * suavizar(t));
      if (t < 1) cuadro = requestAnimationFrame(paso);
    };
    celda.nodeValue = texto(desde);
    cuadro = requestAnimationFrame(paso);
    return () => cancelAnimationFrame(cuadro);
  }, [valor]);
  return nodo;
}
