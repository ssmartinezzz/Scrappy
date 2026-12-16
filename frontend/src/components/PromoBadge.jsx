import { Ticket } from 'lucide-react';
import { textoPromoCorta } from '../lib/promos';

export default function PromoBadge({ product }) {
  const texto = textoPromoCorta(product?.mejorPromo);
  if (!texto) return null;
  return (
    <span className="card-promo" title={texto}>
      <Ticket size={14} aria-hidden="true" className="card-promo-ico" />
      <span className="card-promo-txt">{texto}</span>
    </span>
  );
}
