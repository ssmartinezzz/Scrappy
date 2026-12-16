import { memo } from 'react';
import { Scale, Star } from 'lucide-react';
import { addFavorito, removeFavorito } from '../api';
import { dinero, descuentoPct } from '../lib/precioProducto';
import { veredicto } from '../lib/veredicto';
import { esSinStock } from '../lib/stock';
import PromoBadge from './PromoBadge';
import ReglaPrecio from './ReglaPrecio';
import { ImageWithFallback } from './ui/image-with-fallback';
import { thumbSrcSet, thumbUrl } from '../lib/thumb';
import { recordarFoto } from '../lib/viajeFoto';
import { destacarFavorito } from '../lib/motion';

const CARD_IMG_SIZES = '(min-width: 900px) 25vw, (min-width: 560px) 33vw, 50vw';

function EtiquetaFoto({ sinStock, descuento }) {
  if (sinStock) return <span className="card-etiqueta card-etiqueta-sin-stock">Sin stock</span>;
  if (descuento) return <span className="card-etiqueta">-{descuento}%</span>;
  return null;
}

const ProductCard = memo(function ProductCard({
  product: p,
  catStats,
  segmentoStats,
  isInComparar,
  isFavorito,
  onOpenDetail,
  onToggleComparar,
  onToggleFavorito,
}) {
  const st = segmentoStats ?? catStats?.[p.categoria];
  const sinStock = esSinStock(p);
  const descuento = descuentoPct(p);
  const veredictoCard = veredicto(p);

  function handleCardClick(e) {
    if (e.target.closest('button')) return;
    recordarFoto(e.currentTarget);
    onOpenDetail(p);
  }

  function handleCardKeyDown(e) {
    if (e.target !== e.currentTarget || (e.key !== 'Enter' && e.key !== ' ')) return;
    e.preventDefault();
    recordarFoto(e.currentTarget);
    onOpenDetail(p);
  }

  function handleCompareClick(e) {
    e.stopPropagation();
    onToggleComparar(p);
  }

  function handleFavoritoClick(e) {
    e.stopPropagation();
    if (!isFavorito) destacarFavorito(e.currentTarget);
    Promise.resolve(isFavorito
      ? removeFavorito(p.url)
      : addFavorito({ url: p.url, sitio: p.sitio, nombre: p.nombre })).catch(() => {});
    onToggleFavorito?.(p);
  }

  return (
    <div className={`card${sinStock ? ' card-sin-stock' : ''}`} role="button" tabIndex={0}
         onClick={handleCardClick} onKeyDown={handleCardKeyDown}>
      <div className="card-foto" data-card-foto>
        <ImageWithFallback
          src={thumbUrl(p.img, 480) ?? p.img}
          srcSet={thumbSrcSet(p.img)}
          sizes={CARD_IMG_SIZES}
          originalSrc={p.img}
          alt={p.nombre}
          loading="lazy"
          decoding="async"
          className="card-img"
          fadeIn
          fallbackClassName="card-img-placeholder"
          fallback={<span>{p.sitio}</span>}
        />

        <div className="card-acciones">
          <button
            type="button"
            className={`card-fav-btn${isFavorito ? ' added' : ''}`}
            aria-pressed={!!isFavorito}
            aria-label={isFavorito ? 'Quitar de favoritos' : 'Agregar a favoritos'}
            onClick={handleFavoritoClick}
          ><Star size={18} aria-hidden="true" fill={isFavorito ? 'currentColor' : 'none'} /></button>
          <button
            type="button"
            className={`card-compare-btn${isInComparar ? ' added' : ''}`}
            aria-pressed={!!isInComparar}
            aria-label={isInComparar ? 'Quitar del comparador' : 'Comparar'}
            onClick={handleCompareClick}
          ><Scale size={18} aria-hidden="true" /></button>
        </div>
      </div>

      <div className="card-info">
        <span className="card-sitio">{p.sitio}</span>
        <p className="card-name">{p.nombre}</p>

        <div className="card-precios">
          <span className="card-price">{dinero(p.precio)}</span>
          {p.precioOrig != null && <span className="card-price-orig">{dinero(p.precioOrig)}</span>}
        </div>
        {p.esPack && (
          <div className="card-pack">{dinero(p.precioUnitario)} c/u, x{p.cantidadUnidades}</div>
        )}

        <ReglaPrecio precio={p.precioUnitario ?? p.precio} stats={st} size="card" />

        <div className="card-pie">
          {veredictoCard && (
            <span className="card-veredicto" style={{ color: veredictoCard.color }}>{veredictoCard.etiqueta}</span>
          )}
          <EtiquetaFoto sinStock={sinStock} descuento={descuento} />
        </div>

        <PromoBadge product={p} />
      </div>
    </div>
  );
});

export default ProductCard;
