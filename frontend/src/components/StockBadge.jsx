import { fechaCorta } from '../lib/fechas';
import { esSinStock } from '../lib/stock';

export { esSinStock };

export default function StockBadge({ product }) {
  if (!esSinStock(product)) return null;
  const visto = fechaCorta(product.vistoEnStockAt);
  return (
    <span className="badge-sin-stock">
      {visto ? `Sin stock · visto el ${visto}` : 'Sin stock'}
    </span>
  );
}
