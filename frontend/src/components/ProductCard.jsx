import { memo } from 'react';
import { BADGE_LABELS, fmt, addFavorito, removeFavorito } from '../api';
import { SEÑAL_CONFIG, gaugeColor } from '../lib/colors';
import FinanBadge from './FinanBadge';
import StockBadge, { esSinStock } from './StockBadge';
import PromoBadge, { MediosPago } from './PromoBadge';
import { ImageWithFallback } from './ui/image-with-fallback';
import { thumbSrcSet, thumbUrl } from '../lib/thumb';

const CARD_IMG_SIZES = '(min-width: 900px) 260px, (min-width: 560px) 220px, 50vw';

function gymSubcat(product) {
  if (!product?.gymrat) return null;
  return (product.categoria ? product.categoria : 'Ropa') + ' Gym';
}

function SenalBadge({ senal, compact }) {
  if (!senal?.senal || senal.senal === 'sin_datos') return null;
  const cfg = SEÑAL_CONFIG[senal.senal];
  if (!cfg) return null;
  return (
    <span
      className={compact ? 'badge-compact' : 'badge-senal badge-senal-lg'}
      style={{ background: cfg.bg, borderColor: cfg.border, color: 'var(--t1)' }}
      title={`${cfg.label} · ${senal.scoreCompra}/100`}
    >
      {cfg.icon} {compact ? senal.scoreCompra : `${senal.scoreCompra}/100 · ${cfg.label}`}
    </span>
  );
}

function PackBadge({ product: p, catStats, compact }) {
  if (!p.esPack) return null;
  const st = catStats?.[p.categoria];
  let ahorro = null;
  if (st?.median > 0 && p.precioUnitario > 0) {
    const pct = Math.round((st.median - p.precioUnitario) / st.median * 100);
    if (pct > 5) ahorro = pct;
  }
  const ahorroTxt = ahorro ? ` · precio unitario ${ahorro}% más barato que la mediana de ${p.categoria}` : '';
  const title = `Pack x${p.cantidadUnidades}${ahorroTxt}`;
  if (compact) {
    return <span className="badge-compact" title={title}>📦{ahorro ? ` -${ahorro}%` : ''}</span>;
  }
  return (
    <span className="badge-pack" title={ahorro ? title : undefined}>
      📦 Pack x{p.cantidadUnidades}{ahorro ? ` · -${ahorro}%` : ''}
    </span>
  );
}

function PriceBar({ precio, catStats, categoria }) {
  const st = catStats?.[categoria];
  if (!st) return null;
  if (!st.fence_high || st.fence_high <= 0) return null;
  const pct = Math.min(100, Math.max(0, (precio / st.fence_high) * 100));
  const color = gaugeColor(pct);
  return (
    <div className="card-price-bar">
      <div className="card-price-bar-fill"
           style={{ width: `${pct}%`, background: color }} />
    </div>
  );
}

function BadgeCluster({ p, ml, badge, catStats }) {
  const hasSenal = p.senal?.senal && p.senal.senal !== 'sin_datos' && SEÑAL_CONFIG[p.senal.senal];

  let primary = null;
  if (badge) primary = <span key="ml" className={`badge-ml badge-${ml.badge}`}>{badge}</span>;
  else if (hasSenal) primary = <SenalBadge key="senal" senal={p.senal} />;

  const secondaryBadgeKey = ml.badges?.[1];
  const secondaryBadgeLabel = secondaryBadgeKey && BADGE_LABELS[secondaryBadgeKey];

  const secondary = [
    secondaryBadgeLabel && (
      <span key="ml2" className="badge-compact" title={secondaryBadgeLabel}>
        {secondaryBadgeLabel.split(' ')[0]}
      </span>
    ),
    badge && hasSenal && <SenalBadge key="senal" senal={p.senal} compact />,
    gymSubcat(p) && <span key="gym" className="badge-compact" title={gymSubcat(p)}>🏋️</span>,
    p.senalFinanciacion?.senal && <FinanBadge key="finan" finan={p.senalFinanciacion} compact />,
    p.esPack && <PackBadge key="pack" product={p} catStats={catStats} compact />,
  ].filter(Boolean);

  if (!primary && secondary.length === 0) return null;
  const visibleSecondary = secondary.slice(0, 3);
  const overflow = secondary.length - visibleSecondary.length;

  return (
    <div className="flex flex-col items-start gap-1">
      {primary}
      {(visibleSecondary.length > 0 || overflow > 0) && (
        <div className="flex flex-wrap items-center gap-1">
          {visibleSecondary}
          {overflow > 0 && (
            <span className="badge-compact" style={{ background: 'rgba(0,0,0,.55)', color: '#fff', borderColor: 'transparent' }}>
              +{overflow}
            </span>
          )}
        </div>
      )}
    </div>
  );
}

const ProductCard = memo(function ProductCard({
  product: p,
  catStats,
  isInComparar,
  isFavorito,
  onOpenDetail,
  onToggleComparar,
  onToggleFavorito,
  onDelete,
}) {
  const ml    = p.ml || {};
  const badge = ml.badge && BADGE_LABELS[ml.badge];

  function handleCardClick(e) {
    if (e.target.closest('.card-compare-btn') ||
        e.target.closest('.card-fav-btn') ||
        e.target.closest('.card-delete-btn') ||
        e.target.closest('.ver-btn')) return;
    onOpenDetail(p);
  }

  function handleCardKeyDown(e) {
    if (e.target !== e.currentTarget || (e.key !== 'Enter' && e.key !== ' ')) return;
    e.preventDefault();
    onOpenDetail(p);
  }

  function handleCompareClick(e) {
    e.stopPropagation();
    onToggleComparar(p);
  }

  function handleFavoritoClick(e) {
    e.stopPropagation();
    Promise.resolve(isFavorito
      ? removeFavorito(p.url)
      : addFavorito({ url: p.url, sitio: p.sitio, nombre: p.nombre })).catch(() => {});
    onToggleFavorito?.(p);
  }

  function handleDeleteClick(e) {
    e.stopPropagation();
    if (window.confirm('¿Eliminar este producto de tu catálogo? Puede volver a aparecer si el sitio lo sigue vendiendo en el próximo scraping.')) {
      onDelete(p);
    }
  }

  return (
    <div className={`card${esSinStock(p) ? ' card-sin-stock' : ''}`} role="button" tabIndex={0}
         onClick={handleCardClick} onKeyDown={handleCardKeyDown}>
      <div className="card-img-wrap aspect-[3/4]">
        <ImageWithFallback
          src={thumbUrl(p.img, 480) ?? p.img}
          srcSet={thumbSrcSet(p.img)}
          sizes={CARD_IMG_SIZES}
          originalSrc={p.img}
          alt={p.nombre}
          loading="lazy"
          decoding="async"
          className="card-img"
          fallbackClassName="card-img-placeholder"
          fallback={<><span>👕</span><span className="text-[.6rem] text-t4">{p.sitio}</span></>}
        />

        {esSinStock(p) && (
          <div className="card-stock-overlay"><StockBadge product={p} /></div>
        )}

        <div className="absolute bottom-2 right-2 z-[3] flex gap-1.5">
          <button
            className={`card-fav-btn ${isFavorito ? 'added' : ''}`}
            onClick={handleFavoritoClick}
            title="Favorito"
          >{isFavorito ? '★' : '☆'}</button>
          <button
            className={`card-compare-btn ${isInComparar ? 'added' : ''}`}
            onClick={handleCompareClick}
            title="Comparar"
          >⚖</button>
          {onDelete && (
            <button
              className="card-delete-btn"
              onClick={handleDeleteClick}
              title="Eliminar producto"
            >🗑</button>
          )}
        </div>
      </div>

      <div className="card-body">
        <p className="card-name">{p.nombre}</p>

        {p.talles?.length > 0 && (
          <div className="card-talles">
            {p.talles.slice(0, 5).map(t => (
              <span key={t} className="talle-chip">{t}</span>
            ))}
            {p.talles.length > 5 && <span className="talle-chip">+{p.talles.length - 5}</span>}
          </div>
        )}

        <div className="card-prices">
          {p.precioOrig != null && (
            <div className="card-price-orig">ARS ${fmt(p.precioOrig)}</div>
          )}
          <div className="card-price">ARS ${fmt(p.precio)}</div>
          {p.esPack && (
            <div className="card-price-unit">
              ARS ${fmt(p.precioUnitario)} c/u · x{p.cantidadUnidades}
            </div>
          )}
          <PriceBar precio={p.precioUnitario ?? p.precio} catStats={catStats} categoria={p.categoria} />
        </div>

        {p.url && (
          <a className="ver-btn" href={p.url} target="_blank" rel="noopener noreferrer"
             onClick={e => e.stopPropagation()}>
            Ver producto →
          </a>
        )}

        <div className="card-badges-footer">
          <span className="badge-sitio">{p.sitio}</span>
          {p.descuento && <span className="badge-oferta">OFERTA</span>}
          <PromoBadge product={p} />
          <BadgeCluster p={p} ml={ml} badge={badge} catStats={catStats} />
          <MediosPago medios={p.medios} />
        </div>

        <span className="card-detail-hint" aria-hidden="true">📊 Ver detalle</span>
      </div>
    </div>
  );
});

export default ProductCard;
