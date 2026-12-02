import { parseFechaApi } from '../lib/fechas';

export function esSinStock(p) {
  return p?.stock === 'sin_stock';
}

function fechaCorta(valor) {
  const fecha = parseFechaApi(valor);
  return fecha ? fecha.toLocaleDateString('es-AR', { day: 'numeric', month: 'numeric' }) : null;
}

export default function StockBadge({ product }) {
  if (!esSinStock(product)) return null;
  const visto = fechaCorta(product.vistoEnStockAt);
  return (
    <span className="badge-sin-stock">
      {visto ? `Sin stock · visto el ${visto}` : 'Sin stock'}
    </span>
  );
}
