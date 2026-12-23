import { useLayoutEffect, useRef } from 'react';
import { porcentaje } from '../lib/indices';
import { VIAJE_MS, reduceMovimiento } from '../lib/motion';

const suavizar = t => 1 - (1 - t) ** 3;
const porcentual = valor => `${porcentaje(valor)}%`;

export function useContador(
  valor, { formato = porcentual, duracion = VIAJE_MS, curva = suavizar, retomar = false } = {},
) {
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
      const t = Math.min(1, (ahora - inicio) / duracion);
      const visible = t < 1 ? desde + (valor - desde) * curva(t) : valor;
      if (retomar) mostrado.current = visible;
      celda.nodeValue = formato(visible);
      if (t < 1) cuadro = requestAnimationFrame(paso);
    };
    if (retomar) mostrado.current = desde;
    celda.nodeValue = formato(desde);
    cuadro = requestAnimationFrame(paso);
    return () => cancelAnimationFrame(cuadro);
  }, [valor]);
  return nodo;
}
