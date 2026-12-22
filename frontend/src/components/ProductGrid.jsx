import { useEffect, useLayoutEffect, useRef, useState, useCallback } from 'react';
import ProductCard from './ProductCard';
import ProductGridSkeleton from './ProductGridSkeleton';
import { useRetraso } from '../hooks/useRetraso';
import { usePrimeraPagina } from '../hooks/usePrimeraPagina';
import { ESPERA_ESQUELETO_MS, escalon } from '../lib/motion';

const claveDe = p => p.url || p.nombre;

export function computeBottomMargin(innerHeight) {
  const raw = Math.round((innerHeight || 0) * 1.75);
  return Math.min(2400, Math.max(600, raw));
}

export function sentinelNeedsFill(rect, innerHeight, margin) {
  if (!rect) return false;
  return rect.top <= (innerHeight || 0) + (margin || 0);
}

export default function ProductGrid({
  prods, view, meta, catStats, hasMore, total,
  comparar, favoritos, onOpenDetail, onToggleComparar, onToggleFavorito, onLoadMore, cargando = false, senal, vacio,
}) {
  const [loading, setLoading] = useState(false);
  const sinProds = !prods?.length;
  const { gen, claves } = usePrimeraPagina(prods, claveDe);
  const ultimos = useRef(prods);
  if (!sinProds) ultimos.current = prods;
  const esperando = cargando && sinProds;
  const esqueleto = useRetraso(esperando, ESPERA_ESQUELETO_MS);
  const recargando = esperando && ultimos.current.length > 0;
  const mostradas = recargando ? ultimos.current : prods;
  const comparaUrls  = new Set(comparar.map(p => p.url));
  const favoritoUrls = new Set((favoritos || []).map(f => f.url));

  const hasMoreRef    = useRef(hasMore);
  const loadingRef    = useRef(loading);
  const onLoadMoreRef = useRef(onLoadMore);
  useEffect(() => { hasMoreRef.current = hasMore; }, [hasMore]);
  useEffect(() => { loadingRef.current = loading; }, [loading]);
  useEffect(() => { onLoadMoreRef.current = onLoadMore; }, [onLoadMore]);

  const observerRef = useRef(null);
  const marginRef    = useRef(computeBottomMargin(typeof window !== 'undefined' ? window.innerHeight : 0));
  const sentinelNodeRef = useRef(null);

  const pendingRef = useRef(false);

  const triggerLoadMore = useCallback(() => {
    if (!hasMoreRef.current || loadingRef.current || pendingRef.current) return;
    pendingRef.current = true;
    setLoading(true);
    Promise.resolve(onLoadMoreRef.current?.()).finally(() => {
      setLoading(false);
      pendingRef.current = false;
    }).catch(() => {
    });
  }, []);

  useEffect(() => {
    const observer = new IntersectionObserver(
      entries => {
        if (entries[0].isIntersecting) triggerLoadMore();
      },
      { rootMargin: `0px 0px ${marginRef.current}px 0px`, threshold: 0 }
    );
    observerRef.current = observer;
    if (sentinelNodeRef.current) observer.observe(sentinelNodeRef.current);
    return () => {
      observerRef.current?.disconnect();
      observerRef.current = null;
    };
  }, [triggerLoadMore]);

  useEffect(() => {
    let raf = null;
    function onResize() {
      if (raf) return;
      raf = requestAnimationFrame(() => {
        raf = null;
        const next = computeBottomMargin(window.innerHeight);
        if (next === marginRef.current) return;
        marginRef.current = next;
        const prevObserver = observerRef.current;
        const node = sentinelNodeRef.current;
        prevObserver?.disconnect();
        const observer = new IntersectionObserver(
          entries => { if (entries[0].isIntersecting) triggerLoadMore(); },
          { rootMargin: `0px 0px ${next}px 0px`, threshold: 0 }
        );
        observerRef.current = observer;
        if (node) observer.observe(node);
      });
    }
    window.addEventListener('resize', onResize);
    return () => {
      window.removeEventListener('resize', onResize);
      if (raf) cancelAnimationFrame(raf);
    };
  }, [triggerLoadMore]);

  const sentinelRef = useCallback(node => {
    const observer = observerRef.current;
    if (sentinelNodeRef.current && observer) observer.unobserve(sentinelNodeRef.current);
    sentinelNodeRef.current = node;
    if (node && observer) observer.observe(node);
  }, []);

  useLayoutEffect(() => {
    if (!hasMoreRef.current) return;
    const node = sentinelNodeRef.current;
    if (!node) return;
    const rect = node.getBoundingClientRect();
    if (sentinelNeedsFill(rect, window.innerHeight, marginRef.current)) {
      triggerLoadMore();
    }
  }, [prods.length, triggerLoadMore]);

  if (sinProds && !cargando && !loading) {
    return (
      <div className="grid-wrap">
        {vacio ?? (
          <div className="empty-state">
            <div className="empty-icon">🔍</div>
            <div className="empty-msg">No hay productos con estos filtros</div>
          </div>
        )}
      </div>
    );
  }

  if (esqueleto) {
    return (
      <div className="grid-wrap">
        <ProductGridSkeleton etiqueta="Cargando productos..." />
      </div>
    );
  }

  return (
    <div className="grid-wrap">
      {total > 0 && (
        <div style={{ fontSize:12, color:'var(--t4)', marginBottom:12 }}>
          Mostrando {mostradas.length} de {total} productos
        </div>
      )}

      <div key={gen} className={`grid grid-prods ${view === 'list' ? 'list-mode' : ''}${recargando ? ' grid-recargando' : ''}`}
           aria-busy={recargando || undefined}>
        {mostradas.map((p, i) => {
          const clave = claveDe(p);
          const entra = claves.has(clave);
          return (
            <div key={clave} className={entra ? 'celda celda-entra' : 'celda'}
                 style={entra ? { '--i': escalon(i) } : undefined}>
              <ProductCard
                product={p}
                catStats={catStats || meta?.catStats}
                segmentoStats={meta?.segmentosStats?.[p.ml?.segmento]}
                isInComparar={comparaUrls.has(p.url)}
                isFavorito={favoritoUrls.has(p.url)}
                onOpenDetail={onOpenDetail}
                onToggleComparar={onToggleComparar}
                onToggleFavorito={onToggleFavorito}
                senal={senal}
              />
            </div>
          );
        })}
      </div>

      {!esperando && <div ref={sentinelRef} style={{ height:1, marginTop:16 }}/>}

      {loading && hasMore && !esperando && <ProductGridSkeleton />}

      {!hasMore && prods.length > 0 && (
        <div style={{ textAlign:'center', padding:'1.5rem 0', fontSize:12, color:'var(--t4)' }}>
          ✓ {prods.length} productos cargados
        </div>
      )}
    </div>
  );
}
