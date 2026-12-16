import { memo } from 'react';
import { Check, Star } from 'lucide-react';
import { dinero, descuentoPct } from '../lib/precioProducto';
import { ahorro, senalesPositivas } from '../lib/oportunidades';
import { alternarFavorito } from '../lib/alternarFavorito';
import { recordarFoto } from '../lib/viajeFoto';
import { thumbSrcSet, thumbUrl } from '../lib/thumb';
import { useVisibleUnaVez } from '../hooks/useVisibleUnaVez';
import ReglaPrecio from './ReglaPrecio';
import { ImageWithFallback } from './ui/image-with-fallback';

const UMBRAL_TARJETA = 0.1;

function Foto({ p, sizes }) {
  return (
    <ImageWithFallback
      src={thumbUrl(p.img, 480) ?? p.img}
      srcSet={thumbSrcSet(p.img)}
      sizes={sizes}
      originalSrc={p.img}
      alt={p.nombre}
      loading="lazy"
      decoding="async"
      className="card-img"
      fadeIn
      fallbackClassName="card-img-placeholder"
      fallback={<span>{p.sitio}</span>}
    />
  );
}

function estadisticas(p, segmentosStats) {
  const st = segmentosStats?.[p.ml?.segmento];
  return st ? { ...st, etiqueta: st.etiqueta || p.categoria } : null;
}

function Destacado({ p, segmentosStats, esFavorito, onOpenDetail, onToggleFavorito }) {
  const { ref, visto, disponible } = useVisibleUnaVez(UMBRAL_TARJETA);
  const descuento = descuentoPct(p);
  const ahorrado = ahorro(p);
  return (
    <article ref={ref} className={`opo-dest${visto || !disponible ? ' opo-dest-visto' : ''}`}>
      <div className="card-foto opo-dest-foto" data-card-foto>
        <Foto p={p} sizes="(min-width: 900px) 420px, 100vw" />
        {descuento !== null && <span className="card-etiqueta">-{descuento}%</span>}
        <div className="card-acciones">
          <button
            type="button"
            className={`card-fav-btn${esFavorito ? ' added' : ''}`}
            aria-pressed={esFavorito}
            aria-label={esFavorito ? 'Quitar de favoritos' : 'Agregar a favoritos'}
            onClick={e => alternarFavorito(e.currentTarget, p, esFavorito, onToggleFavorito)}
          ><Star size={18} aria-hidden="true" fill={esFavorito ? 'currentColor' : 'none'} /></button>
        </div>
      </div>
      <div className="opo-dest-info">
        <span className="card-sitio">{p.sitio}</span>
        <h3 className="opo-dest-nombre">{p.nombre}</h3>
        <p className="opo-dest-precios">
          <span className="opo-dest-precio">{dinero(p.precio)}</span>
          {p.precioOrig != null && <s className="opo-dest-orig">{dinero(p.precioOrig)}</s>}
        </p>
        {ahorrado !== null && <p className="opo-dest-ahorro">Ahorrás {dinero(ahorrado)}</p>}
        <div className="opo-dest-regla">
          <ReglaPrecio precio={p.precioUnitario ?? p.precio} stats={estadisticas(p, segmentosStats)} size="panel" />
        </div>
        <ul className="opo-dest-senales">
          {senalesPositivas(p).map(s => (
            <li key={s.badge}><Check size={16} aria-hidden="true" />{s.titulo}</li>
          ))}
        </ul>
        <button
          type="button"
          className="opo-dest-ver"
          onClick={e => {
            recordarFoto(e.currentTarget.closest('article'));
            onOpenDetail(p);
          }}
        >Ver detalle</button>
      </div>
    </article>
  );
}

function FilaDestacada({ p, onOpenDetail }) {
  const descuento = descuentoPct(p);
  const cantidad = senalesPositivas(p).length;
  return (
    <li>
      <button
        type="button"
        className="opo-fila-dest"
        onClick={e => {
          recordarFoto(e.currentTarget);
          onOpenDetail(p);
        }}
      >
        <span className="card-foto opo-fila-foto" data-card-foto><Foto p={p} sizes="106px" /></span>
        <span className="opo-fila-cuerpo">
          <span className="card-sitio">{p.sitio}</span>
          <span className="opo-fila-nombre">{p.nombre}</span>
          <span className="opo-fila-precios">
            <strong>{dinero(p.precio)}</strong>
            {p.precioOrig != null && <s>{dinero(p.precioOrig)}</s>}
          </span>
          <span className="opo-fila-pie">
            {descuento !== null && <span className="opo-fila-descuento">-{descuento}%</span>}
            <span className="opo-fila-senales">{cantidad} señales</span>
          </span>
        </span>
      </button>
    </li>
  );
}

const OportunidadesDestacados = memo(function OportunidadesDestacados({
  productos, segmentosStats, favoritoUrls, onOpenDetail, onToggleFavorito,
}) {
  if (!productos.length) return null;
  const [principal, ...resto] = productos;
  return (
    <section className="opo-seccion" aria-labelledby="opo-destacados">
      <div className="opo-seccion-texto">
        <h2 id="opo-destacados" className="opo-h2">Donde coinciden más señales</h2>
        <p className="opo-frase">Productos que cumplen varias señales de buena compra a la vez.</p>
      </div>
      <div className="opo-dest-grilla">
        <Destacado
          p={principal}
          segmentosStats={segmentosStats}
          esFavorito={favoritoUrls.has(principal.url)}
          onOpenDetail={onOpenDetail}
          onToggleFavorito={onToggleFavorito}
        />
        {resto.length > 0 && (
          <ul className="opo-dest-filas">
            {resto.map(p => <FilaDestacada key={p.url} p={p} onOpenDetail={onOpenDetail} />)}
          </ul>
        )}
      </div>
    </section>
  );
});

export default OportunidadesDestacados;
