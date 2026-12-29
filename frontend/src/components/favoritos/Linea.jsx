import { dinero } from '../../lib/precioProducto';

const MARGEN = 5;

export default function Linea({ puntos, ancho, alto }) {
  if (puntos.length < 2) return null;
  const precios = puntos.map(p => p.precio);
  const min = Math.min(...precios);
  const rango = Math.max(...precios) - min;
  const util = { x: ancho - 2 * MARGEN, y: alto - 2 * MARGEN };
  const lugares = precios.map((precio, i) => ({
    x: MARGEN + (i / (precios.length - 1)) * util.x,
    y: rango === 0 ? alto / 2 : MARGEN + (1 - (precio - min) / rango) * util.y,
  }));
  const ultimo = lugares.at(-1);
  return (
    <svg className="fav-linea" width={ancho} height={alto} viewBox={`0 0 ${ancho} ${alto}`} role="img"
      aria-label={`Historial: de ${dinero(precios[0])} a ${dinero(precios.at(-1))}`}>
      <polyline points={lugares.map(l => `${l.x.toFixed(1)},${l.y.toFixed(1)}`).join(' ')} />
      <circle cx={ultimo.x} cy={ultimo.y} r="3.5" />
    </svg>
  );
}
