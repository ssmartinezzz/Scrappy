import { useEffect, useMemo, useState, useRef } from 'react';
import { Area, AreaChart, XAxis, YAxis } from 'recharts';
import { Link } from 'react-router-dom';
import * as DialogPrimitive from '@radix-ui/react-dialog';
import { fetchHistorial, fetchProductoDetalle, fmt, BADGE_LABELS, buscarExterno, EXTERNAL_SEARCH } from '../api';
import BuySignal from './BuySignal';
import StockBadge from './StockBadge';
import PromosDetalle from './PromosDetalle';
import { Dialog, DialogOverlay, DialogTitle } from './ui/dialog';
import { SEG_COLORS, SEMANTIC, gaugeColor } from '../lib/colors';
import { highlightPrices } from '../lib/richText';
import { dominioPrecio, etiquetaDia, serieDiaria, serieEnRango } from '../lib/serieHistorial';

const MERCADOLIBRE_YELLOW = '#f0c000';

function ExternalCue() {
  return <span aria-hidden="true" className="text-[.85em]">↗</span>;
}

function zScoreText(zScore) {
  if (zScore === undefined) return '—';
  const sign = zScore > 0 ? '+' : '';
  return `${sign}${Number(zScore).toFixed(2)}`;
}

function gaugeLabel(c) {
  if (c <= 20) return 'Muy barato';
  if (c <= 40) return 'Barato';
  if (c <= 60) return 'Normal';
  if (c <= 80) return 'Caro';
  return 'Muy caro';
}

function Gauge({ score = 50 }) {
  const c = Math.min(100, Math.max(0, score));
  const r = 52, cx = 70, cy = 70;
  const rad = ((c / 100) * 180 - 180) * Math.PI / 180;
  const x = cx + r * Math.cos(rad), y = cy + r * Math.sin(rad);
  const color = gaugeColor(c);
  const label = gaugeLabel(c);
  return (
    <svg width="140" height="85" viewBox="0 0 140 85">
      <path d={`M18,70 A${r},${r} 0 0,1 122,70`} fill="none" stroke="var(--s3)" strokeWidth="10" strokeLinecap="round"/>
      <path d={`M18,70 A${r},${r} 0 0,1 ${x.toFixed(1)},${y.toFixed(1)}`}
            fill="none" stroke={color} strokeWidth="10" strokeLinecap="round"/>
      <text x="70" y="68" textAnchor="middle" fontSize="18" fontWeight="700" fill="var(--t1)">{c}</text>
      <text x="70" y="80" textAnchor="middle" fontSize="9" fill="var(--t4)">{label}</text>
    </svg>
  );
}

function BoxPlot({ precio, st }) {
  if (!st?.fence_high) return null;
  const W = 280, H = 40, PAD = 10;
  const lo = Math.max(0, st.fence_low || 0), hi = st.fence_high;
  const sc = v => PAD + Math.min(W-PAD*2, Math.max(0, (v-lo)/(hi-lo)*(W-PAD*2)));
  return (
    <svg width={W} height={H} viewBox={`0 0 ${W} ${H}`} style={{ overflow:'visible' }}>
      <line x1={PAD} y1="20" x2={sc(hi)} y2="20" stroke="var(--t4)" strokeWidth="1.5"/>
      <rect x={sc(st.q1)} y="12" width={Math.max(2,sc(st.q3)-sc(st.q1))} height="16"
            fill="color-mix(in srgb, var(--p) 20%, transparent)" stroke="var(--p)" strokeWidth="1.5" rx="2"/>
      <line x1={sc(st.median)} y1="11" x2={sc(st.median)} y2="29" stroke="var(--p2)" strokeWidth="2"/>
      <circle cx={sc(precio)} cy="20" r="5" fill={SEMANTIC.warn} stroke="var(--s1)" strokeWidth="1.5"/>
      {[['Q1',sc(st.q1)],['Med',sc(st.median)],['Q3',sc(st.q3)]].map(([l,x])=>(
        <text key={l} x={x} y="38" textAnchor="middle" fontSize="8" fill="var(--t4)">{l}</text>
      ))}
    </svg>
  );
}

function Sparkline({ hist }) {
  const puntos = hist?.puntos;
  const serie = useMemo(() => {
    if (!puntos?.length) return null;
    const s = serieEnRango(puntos, 'Todo');
    return s.hasta > s.desdeDatos ? { ...s, desde: s.desdeDatos } : null;
  }, [puntos]);
  if (!serie) return <div className="text-[.72rem] text-t4">Sin historial aún</div>;

  const filas = serieDiaria(serie);
  const { domain } = dominioPrecio(serie.stats.min, serie.stats.max);
  const delta = serie.stats.deltaPct;
  let dc = 'var(--t4)';
  if (delta !== 0) dc = delta < 0 ? 'var(--g)' : 'var(--r)';
  return (
    <div className="w-[280px]">
      <AreaChart width={280} height={60} data={filas} margin={{ top: 4, right: 4, bottom: 0, left: 4 }}>
        <defs><linearGradient id="sg" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor="var(--p)" stopOpacity=".3"/>
          <stop offset="100%" stopColor="var(--p)" stopOpacity="0"/>
        </linearGradient></defs>
        <XAxis dataKey="t" type="number" domain={[serie.desde, serie.hasta]} hide/>
        <YAxis domain={domain} hide/>
        <Area type="monotone" dataKey="precio" connectNulls stroke="var(--p)" strokeWidth={2}
              fill="url(#sg)" dot={false} isAnimationActive={false}/>
      </AreaChart>
      <div className="flex justify-between text-[.6rem]">
        <span className="text-t4">${fmt(filas[0].vigente)} · {etiquetaDia(serie.desde)}</span>
        <span style={{ color: dc }}>${fmt(filas.at(-1).vigente)} · hoy</span>
      </div>
      {delta !== 0 && (
        <div style={{ color: dc }} className="text-[.65rem] text-right">
          {delta > 0 ? '+' : ''}{delta}% vs inicio
        </div>
      )}
    </div>
  );
}

function PreciosExternos({ product }) {
  const [data,    setData]    = useState(null);
  const [loading, setLoading] = useState(false);
  const { nombre, precio, url } = product;

  async function cargar() {
    setLoading(true);
    const res = await buscarExterno(nombre, url);
    setData(res);
    setLoading(false);
  }

  const delta = (mlPrecio) => {
    if (!precio || !mlPrecio) return null;
    const d = ((mlPrecio - precio) / precio * 100).toFixed(1);
    let color = 'var(--t3)';
    if (+d < 0) color = 'var(--g)';
    else if (+d > 5) color = 'var(--r)';
    return { d, color };
  };

  const items     = data?.resultados || [];
  const searchUrl = data?.searchUrl  || EXTERNAL_SEARCH.mercadolibre(nombre);
  const queryUsada = data?.queryUsada;

  return (
    <div>
      <div className="detail-section-title">💹 Comparativa de precios</div>

      <div className="flex flex-wrap gap-1.5 mb-[.75rem]">
        <a href={searchUrl} target="_blank" rel="noopener noreferrer"
           aria-label="Buscar en MercadoLibre (se abre en una pestaña nueva)"
           style={{ borderColor: MERCADOLIBRE_YELLOW, color: MERCADOLIBRE_YELLOW,
                    background: `color-mix(in srgb, ${MERCADOLIBRE_YELLOW} 10%, transparent)` }}
           className="flex items-center gap-1 rounded-btn border-[1.5px]
                      px-[.75rem] py-1.5 text-[.72rem] font-bold no-underline">
          🛒 Buscar en MercadoLibre <ExternalCue />
        </a>
        <a href={EXTERNAL_SEARCH.amazon(nombre)} target="_blank" rel="noopener noreferrer"
           aria-label="Buscar en Amazon (se abre en una pestaña nueva)"
           className="flex items-center gap-1 rounded-btn border-[1.5px] border-border
                      bg-s2 px-[.75rem] py-1.5 text-[.72rem] font-semibold text-t2 no-underline">
          📦 Amazon <ExternalCue />
        </a>
        <a href={EXTERNAL_SEARCH.google(nombre)} target="_blank" rel="noopener noreferrer"
           aria-label="Buscar en Google Shopping (se abre en una pestaña nueva)"
           className="flex items-center gap-1 rounded-btn border-[1.5px] border-border
                      bg-s2 px-[.75rem] py-1.5 text-[.72rem] font-semibold text-t2 no-underline">
          🔍 Google Shopping <ExternalCue />
        </a>
      </div>

      {data === null && !loading && (
        <button className="btn-sm btn-outline w-full px-[8px] py-[8px] text-[.78rem]"
          onClick={cargar}>
          📊 Ver precios en MercadoLibre (automático)
        </button>
      )}

      {loading && (
        <div className="py-[.5rem] text-center text-[.75rem] text-t4">
          Buscando precios...
        </div>
      )}

      {data !== null && (
        <div className="flex flex-col gap-1.5">
          {queryUsada && (
            <div className="mb-0.5 text-[.62rem] text-t4">
              🔎 Query usada: <em className="text-t3">{queryUsada}</em>
            </div>
          )}

          {items.length === 0 && (
            <div className="flex flex-col gap-1.5 rounded-lg border border-border bg-s2 p-2.5 text-[.75rem] text-t3">
              <span>Sin resultados automáticos. Buscá directamente:</span>
              <a href={searchUrl} target="_blank" rel="noopener noreferrer"
                 aria-label="Ver resultados en MercadoLibre (se abre en una pestaña nueva)"
                 style={{ color: MERCADOLIBRE_YELLOW }}
                 className="flex items-center gap-1 font-bold no-underline">
                🛒 Ver resultados en MercadoLibre <ExternalCue />
              </a>
            </div>
          )}

          {items.length > 0 && (
            <>
              <div className="flex items-center justify-between rounded-lg border border-border bg-s2 px-[.75rem] py-[.5rem] text-[.72rem]">
                <span className="text-t4">📍 Precio scrapeado (este sitio)</span>
                <strong className="text-t1">${fmt(precio)}</strong>
              </div>

              {items.map(item => {
                const d = delta(item.precio);
                return (
                  <a key={item.url} href={item.url} target="_blank" rel="noopener noreferrer"
                     aria-label={`Ver "${item.titulo}" en MercadoLibre (se abre en una pestaña nueva)`}
                     className="flex items-center gap-2.5 rounded-lg border border-border bg-s2 px-[.75rem] py-[.5rem] no-underline">
                    {item.thumbnail && (
                      <img src={item.thumbnail.replace('http://','https://')}
                           alt="" width="36" height="36"
                           className="flex-shrink-0 rounded object-cover"
                           onError={e=>e.target.style.display='none'} />
                    )}
                    <div className="min-w-0 flex-1">
                      <div className="overflow-hidden whitespace-nowrap text-ellipsis text-[.7rem] text-t2">
                        {item.titulo}
                      </div>
                      <div className="mt-0.5 text-[.63rem] text-t4">
                        {item.condicion === 'new' ? 'Nuevo' : 'Usado'} · MercadoLibre
                      </div>
                    </div>
                    <div className="flex-shrink-0 text-right">
                      <div className="text-[.82rem] font-bold text-t1">
                        ${fmt(item.precio)}
                      </div>
                      {d && (
                        <div style={{ color: d.color }} className="text-[.65rem]">
                          {+d.d > 0 ? '+' : ''}{d.d}%
                        </div>
                      )}
                    </div>
                  </a>
                );
              })}

              <a href={searchUrl} target="_blank" rel="noopener noreferrer"
                 aria-label="Ver todos los resultados en MercadoLibre (se abre en una pestaña nueva)"
                 className="flex items-center justify-end gap-1 text-right text-[.68rem] text-primary2 no-underline">
                Ver todos los resultados en MercadoLibre <ExternalCue />
              </a>
            </>
          )}
        </div>
      )}
    </div>
  );
}


const cat = (p, st) => st?.etiqueta || p.categoria || 'su categoría';

function percentilItem(ml, p, st) {
  if (ml.pctil === undefined) return null;
  const pct = ml.pctil;
  if (pct <= 10)
    return { icon:'🏆', color: SEMANTIC.positive, text: `Está en el ${pct}° percentil — uno de los más baratos de ${st?.etiqueta || 'su categoría'}` };
  if (pct <= 25)
    return { icon:'💚', color: SEMANTIC.positive, text: `Precio en el cuartil inferior — más barato que el ${100-pct}% del mercado` };
  if (pct <= 50)
    return { icon:'◉', color:'var(--p2)', text: `Por debajo de la mediana — más barato que la mitad del catálogo en ${cat(p, st)}` };
  if (pct <= 75)
    return { icon:'⚠️', color: SEMANTIC.warn, text: `Precio por encima de la mediana (percentil ${pct}°) en ${cat(p, st)}` };
  return { icon:'📈', color: SEMANTIC.negative, text: `Precio alto — percentil ${pct}°, más caro que el ${pct}% del mercado` };
}

const esPositivo = v => v > 0;

function mediaItem(st, precioComp, p) {
  if (!st?.mean || !esPositivo(precioComp)) return null;
  const diffTxt = ((precioComp - st.mean) / st.mean * 100).toFixed(1);
  const diffPct = Number(diffTxt);
  const mediaTxt = Math.round(st.mean).toLocaleString('es-AR');
  if (diffPct < -15)
    return { icon:'💰', color: SEMANTIC.positive, text: `${Math.abs(diffPct)}% más barato que la media de ${cat(p, st)} ($${mediaTxt})` };
  if (diffPct < 0)
    return { icon:'◎', color:'var(--t3)', text: `Ligeramente por debajo de la media ($${mediaTxt}) de ${cat(p, st)}` };
  if (diffPct > 15)
    return { icon:'💎', color: SEMANTIC.warn, text: `${diffTxt}% más caro que la media — podría ser premium o tener características especiales` };
  return null;
}

function medianaItem(st, precioComp, p) {
  if (!st?.median || !esPositivo(precioComp)) return null;
  const diffMed = Number(((precioComp - st.median) / st.median * 100).toFixed(1));
  if (Math.abs(diffMed) <= 5) return null;
  const dir = diffMed < 0 ? 'por debajo' : 'por encima';
  const col = diffMed < 0 ? SEMANTIC.positive : SEMANTIC.warn;
  return { icon: diffMed < 0 ? '📉' : '📊', color: col,
    text: `${Math.abs(diffMed)}% ${dir} de la mediana ($${Math.round(st.median).toLocaleString('es-AR')}) de ${cat(p, st)}` };
}

function zScoreItem(ml) {
  if (ml.zScore === undefined) return null;
  const z = ml.zScore;
  if (z <= -2)
    return { icon:'⚡', color: SEMANTIC.positive, text: `Z-score ${z.toFixed(2)}: estadísticamente muy barato — posible error de precio o promoción especial` };
  if (z <= -1)
    return { icon:'✅', color: SEMANTIC.positive, text: `Z-score ${z.toFixed(2)}: precio bien por debajo del promedio ajustado` };
  if (z >= 2)
    return { icon:'🔴', color: SEMANTIC.negative, text: `Z-score ${z.toFixed(2)}: estadísticamente caro — outlier superior` };
  return null;
}

function cvItem(st, p) {
  if (st?.cv === undefined) return null;
  const sujeto = st.etiqueta ? 'El segmento ' + st.etiqueta : 'La categoría ' + (p.categoria || '');
  if (st.cv > 80)
    return { icon:'ℹ️', color:'var(--t4)', text: `${sujeto} tiene alta variabilidad (CV=${st.cv}%) — los precios varían mucho, comparar individualmente` };
  if (st.cv < 30)
    return { icon:'📌', color:'var(--t4)', text: `${st.etiqueta ? 'Segmento homogéneo' : 'Categoría homogénea'} (CV=${st.cv}%) — los precios son consistentes, esta comparación es muy confiable` };
  return null;
}

function tendenciaItem(ml) {
  if (ml.tendencia === 'bajando')
    return { icon:'📉', color: SEMANTIC.positive, text: 'El precio viene bajando en los últimos días — buena oportunidad' };
  if (ml.tendencia === 'subiendo')
    return { icon:'📈', color: SEMANTIC.warn, text: 'El precio está subiendo — conviene comprar pronto' };
  return null;
}

function PriceContext({ product: p, st }) {
  const ml  = p.ml || {};
  const precioComp = p.precioUnitario ?? p.precio;
  const items = [
    percentilItem(ml, p, st),
    mediaItem(st, precioComp, p),
    medianaItem(st, precioComp, p),
    zScoreItem(ml),
    cvItem(st, p),
    tendenciaItem(ml),
  ].filter(Boolean);

  if (!items.length) return null;

  return (
    <div>
      <div className="detail-section-title">🧠 Contexto de precio</div>
      <div className="flex flex-col gap-1.5">
        {items.slice(0, 4).map(item => (
          <div key={item.text} style={{ border: `1px solid color-mix(in srgb, ${item.color} 13%, transparent)` }}
               className="flex items-start gap-2.5 rounded-lg bg-s2 px-[.75rem] py-[.5rem] text-[.73rem] text-t3">
            <span className="flex-shrink-0 text-[.85rem]">{item.icon}</span>
            <span>{highlightPrices(item.text, item.color)}</span>
          </div>
        ))}
      </div>
    </div>
  );
}

export default function DetailPanel({
  product, catStats, onClose,
  isFavorito = false, isInComparar = false, compararLleno = false,
  onToggleFavorito, onToggleComparar,
}) {
  const [hist, setHist] = useState(null);

  const [vivo, setVivo] = useState(null);
  const [promos, setPromos] = useState([]);
  const [segmentoStats, setSegmentoStats] = useState(null);
  useEffect(() => {
    setVivo(null);
    setPromos([]);
    setSegmentoStats(null);
    if (!product.key) return;
    let montado = true;
    fetchProductoDetalle(product.key)
      .then(d => {
        if (!montado) return;
        if (!product.ml && d?.producto) setVivo(d.producto);
        if (Array.isArray(d?.promos)) setPromos(d.promos);
        if (d?.segmentoStats) setSegmentoStats(d.segmentoStats);
      })
      .catch(() => {});
    return () => { montado = false; };
  }, [product.key, product.ml]);

  const p = vivo ? { ...vivo, ...product } : product;

  const ml  = p.ml || {};
  let badgeList = [];
  if (ml.badges?.length) badgeList = ml.badges;
  else if (ml.badge) badgeList = [ml.badge];
  const st  = segmentoStats ?? catStats?.[p.categoria];

  useEffect(() => {
    if (product.url) fetchHistorial(product.url).then(setHist).catch(() => setHist(null));
  }, [product.url]);

  const touchStart  = useRef(null);
  const isDragging  = useRef(false);

  const handleTouchStart = (e) => {
    touchStart.current = {
      x: e.touches[0].clientX,
      y: e.touches[0].clientY,
      t: performance.now(),
    };
    isDragging.current = false;
  };

  const handleTouchMove = (e) => {
    if (!touchStart.current) return;
    const dx = e.touches[0].clientX - touchStart.current.x;
    const dy = e.touches[0].clientY - touchStart.current.y;
    if (dx > 0 && Math.abs(dx) > 2 * Math.abs(dy)) {
      isDragging.current = true;
      e.currentTarget.style.transform = `translateX(${dx}px)`;
      e.currentTarget.style.transition = 'none';
    }
  };

  const handleTouchEnd = (e) => {
    if (!touchStart.current || !isDragging.current) {
      touchStart.current = null;
      return;
    }
    const el  = e.currentTarget;
    const dx  = e.changedTouches[0].clientX - touchStart.current.x;
    const dt  = performance.now() - touchStart.current.t;
    const vel = dx / dt;
    touchStart.current = null;
    isDragging.current = false;
    if (dx >= 80 || (dx >= 40 && vel >= 0.5)) {
      onClose();
    } else {
      el.style.transition = 'transform .2s ease';
      el.style.transform  = 'translateX(0)';
    }
  };

  let tituloComparar = 'Comparar';
  if (isInComparar) tituloComparar = 'Quitar del comparador';
  else if (compararLleno) tituloComparar = 'El comparador admite hasta 4 productos';

  return (
    <Dialog open modal onOpenChange={next => { if (!next) onClose(); }}>
      <DialogPrimitive.Portal>
        <DialogOverlay className="detail-backdrop" />
      </DialogPrimitive.Portal>
      <DialogPrimitive.Content
        onEscapeKeyDown={onClose}
        onPointerDownOutside={onClose}
        className="detail-panel outline-none"
        onTouchStart={handleTouchStart}
        onTouchMove={handleTouchMove}
        onTouchEnd={handleTouchEnd}
      >
        <div className="detail-header">
          <DialogTitle asChild><h3>{p.nombre}</h3></DialogTitle>
          {onToggleFavorito && (
            <button
              type="button"
              className={`detail-action-btn detail-fav-btn${isFavorito ? ' added' : ''}`}
              aria-pressed={isFavorito}
              aria-label={isFavorito ? 'Quitar de favoritos' : 'Agregar a favoritos'}
              title={isFavorito ? 'Quitar de favoritos' : 'Agregar a favoritos'}
              onClick={() => onToggleFavorito(product)}
            >{isFavorito ? '★' : '☆'}</button>
          )}
          {onToggleComparar && (
            <button
              type="button"
              className={`detail-action-btn detail-compare-btn${isInComparar ? ' added' : ''}`}
              aria-pressed={isInComparar}
              aria-label={isInComparar ? 'Quitar del comparador' : 'Comparar'}
              title={tituloComparar}
              disabled={compararLleno && !isInComparar}
              onClick={() => onToggleComparar(product)}
            >⚖</button>
          )}
          <button className="detail-close" onClick={onClose}>✕</button>
        </div>

        {p.img && (
          <img className="detail-img" src={p.img} alt={p.nombre}
               onError={e => { e.target.style.display='none'; }} />
        )}

        <div className="detail-body">
          {(badgeList.length > 0 || p.stock === 'sin_stock') && (
            <div style={{ display:'flex', flexWrap:'wrap', gap:6 }}>
              <StockBadge product={p} />
              {badgeList.map(b => (
                BADGE_LABELS[b] && (
                  <span key={b} className={`badge-ml badge-${b}`}>{BADGE_LABELS[b]}</span>
                )
              ))}
            </div>
          )}

          {p.segmento?.etiqueta && (
            <div className="text-[.7rem] text-t4" title={p.segmento.ruta?.map(n => n.etiqueta).join(' › ')}>
              {p.segmento.etiqueta}
            </div>
          )}

          {ml.scoreP !== undefined && (
            <div className="gauge-wrap"><Gauge score={ml.scoreP} /></div>
          )}

          <div className="detail-stat-grid">
            <div className="detail-stat">
              <div className="detail-stat-val">ARS ${fmt(p.precio)}</div>
              <div className="detail-stat-lbl">Precio scrapeado</div>
            </div>
            <div className="detail-stat">
              <div className="detail-stat-val"
                   style={{ color: SEG_COLORS[ml.segment] || 'var(--t3)' }}>
                {(ml.segment || '—').toUpperCase()}
              </div>
              <div className="detail-stat-lbl">Segmento</div>
            </div>
            <div className="detail-stat">
              <div className="detail-stat-val">{ml.pctil !== undefined ? `${ml.pctil}°` : '—'}</div>
              <div className="detail-stat-lbl">{st?.etiqueta ? 'Percentil segmento' : 'Percentil cat.'}</div>
            </div>
            <div className="detail-stat">
              <div className="detail-stat-val">
                {zScoreText(ml.zScore)}
              </div>
              <div className="detail-stat-lbl">Z-score</div>
            </div>
          </div>

          {st && (
            <div>
              <div className="detail-section-title">Distribución en {st.etiqueta || p.categoria || '—'}</div>
              <BoxPlot precio={p.precio} st={st} />
              <div className="mt-1 flex flex-wrap gap-2">
                {[['Mediana',fmt(st.median)],['Media',fmt(st.mean)],
                  ['Moda',fmt(st.mode)],['CV',`${st.cv}%`]].map(([l,v])=>(
                  <span key={l} className="text-[.7rem] text-t4">
                    {l}: <strong className="text-t2">{v}</strong>
                  </span>
                ))}
              </div>
            </div>
          )}

          <PromosDetalle promos={promos} />

          <PriceContext product={p} st={st} />

          <div>
            <div className="detail-section-title">Historial de precio</div>
            <Sparkline hist={hist} />
            {p?.key && (
              <Link
                to={`/historial/${p.key}`}
                onClick={onClose}
                className="text-[.7rem] text-primary underline"
              >
                Ver historial completo →
              </Link>
            )}
          </div>

          {p?.url && <BuySignal url={p.url}/>}
          <PreciosExternos product={p} />

          {p.url && (
            <a href={p.url} target="_blank" rel="noopener noreferrer"
               aria-label={`Ver en ${p.sitio} (se abre en una pestaña nueva)`}
               className="btn-primary flex items-center justify-center gap-1.5 text-center no-underline">
              Ver en {p.sitio} <ExternalCue />
            </a>
          )}
        </div>
      </DialogPrimitive.Content>
    </Dialog>
  );
}
