import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchRecomendados, sendRecomendadosFeedback, dismissCategoria } from '../api';
import ProductCard from './ProductCard';
import ProductGridSkeleton from './ProductGridSkeleton';
import { usePrimeraPagina } from '../hooks/usePrimeraPagina';
import { escalon } from '../lib/motion';
import { useRastreador } from '../lib/eventosRecomendados';

const PAGE_SIZE = 24;
const UMBRAL_VISIBLE = 0.5;

const urlDe = p => p.url;

function TarjetaRecomendada({ product, posicion, rastreador, entra, children }) {
  const ref = useRef(null);

  useEffect(() => {
    if (typeof IntersectionObserver === 'undefined' || !ref.current) return undefined;
    const observer = new IntersectionObserver(entries => {
      for (const entry of entries) {
        if (entry.isIntersecting) rastreador.entrar(product.url, posicion);
        else rastreador.salir(product.url);
      }
    }, { threshold: UMBRAL_VISIBLE });
    observer.observe(ref.current);
    return () => {
      observer.disconnect();
      rastreador.salir(product.url);
    };
  }, [product.url, posicion, rastreador]);

  return (
    <div ref={ref} className={entra ? 'recomendados-card-wrap celda-entra' : 'recomendados-card-wrap'}
         style={entra ? { '--i': escalon(posicion) } : undefined}>
      {children}
    </div>
  );
}

export function claveDeGusto(p) {
  const marca = (p.marca || '').trim();
  return marca ? `${marca}|${(p.categoria || '').trim()}` : `url:${p.url}`;
}

function FeedbackRow({ product: p, estado, onFeedback, onActualizar }) {
  if (estado) {
    return (
      <>
        <div className="recomendados-fb-sent">Guardado</div>
        {estado === 'like' && (
          <button type="button" className="outfit-fb-btn like recomendados-mas" onClick={onActualizar}>
            Más como esto
          </button>
        )}
      </>
    );
  }
  return (
    <div className="recomendados-fb-row">
      <div className="recomendados-fb-botones">
        <button type="button" className="outfit-fb-btn like" onClick={() => onFeedback(p, true)}>
          Me gusta
        </button>
        <button type="button" className="outfit-fb-btn dislike" onClick={() => onFeedback(p, false)}>
          No me gusta
        </button>
      </div>
    </div>
  );
}

const SIN_LISTA = [];
const SIN_ACCION = () => {};

export default function RecomendadosPanel({
  catStats = {},
  favoritos = SIN_LISTA,
  comparar = SIN_LISTA,
  onOpenDetail = SIN_ACCION,
  onToggleComparar = SIN_ACCION,
  onToggleFavorito = SIN_ACCION,
}) {
  const [genero, setGenero] = useState('');
  const [prods, setProds] = useState([]);
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);
  const [hasMore, setHasMore] = useState(true);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(false);
  const [votos, setVotos] = useState(() => new Map());
  const [categoriaOculta, setCategoriaOculta] = useState(null);
  const [dismissedCats, setDismissedCats] = useState(() => new Set());
  const [likesPendientes, setLikesPendientes] = useState(0);
  const loaderRef = useRef(null);
  const rastreador = useRastreador();

  const load = useCallback(async (targetPage, replace) => {
    setLoading(true);
    setError(false);
    try {
      const data = await fetchRecomendados(targetPage, PAGE_SIZE, { genero });
      if (data === null) {
        if (replace) { setProds([]); setTotal(0); setHasMore(false); }
        setError(replace);
        return;
      }
      const items = data.items || [];
      setTotal(data.total || 0);
      setProds(prev => {
        if (replace) return items;
        const vistos = new Set(prev.map(p => p.url));
        return [...prev, ...items.filter(p => !vistos.has(p.url))];
      });
      setHasMore((targetPage + 1) * PAGE_SIZE < (data.total || 0));
    } catch {
      if (replace) { setProds([]); setTotal(0); setHasMore(false); }
      setError(replace);
    } finally {
      setLoading(false);
    }
  }, [genero]);

  useEffect(() => {
    setPage(0);
    setVotos(new Map());
    setCategoriaOculta(null);
    setLikesPendientes(0);
    load(0, true);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [genero]);

  useEffect(() => {
    if (!loaderRef.current || typeof IntersectionObserver === 'undefined') return undefined;
    let pending = false;
    const observer = new IntersectionObserver(
      entries => {
        if (entries[0].isIntersecting && hasMore && !loading && !pending) {
          pending = true;
          const nextPage = page + 1;
          setPage(nextPage);
          load(nextPage, false).finally(() => { pending = false; });
        }
      },
      { rootMargin: '600px', threshold: 0 }
    );
    observer.observe(loaderRef.current);
    return () => observer.disconnect();
  }, [hasMore, loading, page, load]);

  async function handleFeedback(product, liked) {
    rastreador.registrar(liked ? 'like' : 'dislike', product.url);
    const ok = await sendRecomendadosFeedback(genero, [{ url: product.url, liked }]);
    if (!ok) return;
    setVotos(prev => new Map(prev).set(product.url, liked ? 'like' : 'dislike'));
    if (liked) {
      setLikesPendientes(n => n + 1);
    } else {
      const clave = claveDeGusto(product);
      setProds(prev => prev.filter(p => claveDeGusto(p) !== clave));
      setCategoriaOculta(product.categoria || null);
    }
  }

  function actualizarOrden() {
    setLikesPendientes(0);
    setPage(0);
    load(0, true);
  }

  async function handleDismissCategoria(categoria) {
    const ok = await dismissCategoria(categoria);
    if (ok) {
      setDismissedCats(prev => new Set(prev).add(categoria));
      setProds(prev => prev.filter(p => p.categoria !== categoria));
      setCategoriaOculta(null);
    }
  }

  const abrirDetalle = useCallback(p => {
    onOpenDetail(p, () => {
      rastreador.registrar('ver', p.url);
      rastreador.vaciar(true);
    });
  }, [onOpenDetail, rastreador]);

  const favoritoUrls = new Set(favoritos.map(f => f.url));
  const compararUrls = new Set(comparar.map(c => c.url));

  const visibleProds = prods.filter(p => !dismissedCats.has(p.categoria));
  const { gen, claves } = usePrimeraPagina(visibleProds, urlDe);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
      <div style={{
        display: 'flex', gap: 8, alignItems: 'center', padding: '1rem 1.25rem .5rem',
      }}>
        <span style={{ fontSize: '.72rem', color: 'var(--t4)', fontWeight: 600 }}>Género:</span>
        {['', 'hombre', 'mujer', 'unisex'].map(g => (
          <button key={g || 'todos'} onClick={() => setGenero(g)}
            className={`genero-pill ${genero === g ? 'active' : ''}`}>
            {g || 'todos'}
          </button>
        ))}
      </div>

      <div style={{ flex: 1, overflowY: 'auto', padding: '0 1.25rem 1.25rem' }}>
        {loading && visibleProds.length === 0 && <ProductGridSkeleton etiqueta="Armando tus recomendaciones..." />}

        {!loading && error && (
          <div style={{ color: 'var(--t4)', textAlign: 'center', padding: '3rem', fontSize: '.85rem' }}>
            No hay catálogo cargado todavía. Ejecutá un scraping para ver recomendaciones.
          </div>
        )}

        {!error && visibleProds.length === 0 && !loading && (
          <div style={{ color: 'var(--t4)', textAlign: 'center', padding: '3rem', fontSize: '.85rem' }}>
            No encontramos productos para mostrarte con este filtro.
          </div>
        )}

        {visibleProds.length > 0 && (
          <>
            <div style={{ fontSize: '.7rem', color: 'var(--t4)', margin: '0 0 10px 2px' }}>
              Mostrando {visibleProds.length} de {total} productos
            </div>
            {categoriaOculta && (
              <output className="recomendados-actualizar">
                <span>Ya no vas a ver este producto</span>
                <button type="button" onClick={() => handleDismissCategoria(categoriaOculta)}>
                  Ocultar {categoriaOculta}
                </button>
              </output>
            )}
            {likesPendientes > 0 && (
              <output className="recomendados-actualizar">
                <span>Tus me gusta ya reordenan el feed</span>
                <button type="button" onClick={actualizarOrden}>Actualizar recomendaciones</button>
              </output>
            )}
            <div key={gen} className="grid grid-prods">
              {visibleProds.map((p, i) => (
                <TarjetaRecomendada key={p.url} product={p} posicion={i} rastreador={rastreador} entra={claves.has(p.url)}>
                  <ProductCard
                    product={p}
                    catStats={catStats}
                    isInComparar={compararUrls.has(p.url)}
                    isFavorito={favoritoUrls.has(p.url)}
                    onOpenDetail={abrirDetalle}
                    onToggleComparar={onToggleComparar}
                    onToggleFavorito={onToggleFavorito}
                  />
                  <FeedbackRow
                    product={p}
                    estado={votos.get(p.url)}
                    onFeedback={handleFeedback}
                    onActualizar={actualizarOrden}
                  />
                </TarjetaRecomendada>
              ))}
            </div>

            <div ref={loaderRef} style={{ height: 1, marginTop: 16 }} />

            {loading && <ProductGridSkeleton etiqueta="Cargando más recomendaciones..." />}

            {!hasMore && visibleProds.length > 0 && (
              <div style={{ textAlign: 'center', padding: '1.5rem 0', fontSize: '.72rem', color: 'var(--t4)' }}>
                ✓ {visibleProds.length} productos cargados
              </div>
            )}
          </>
        )}
      </div>
    </div>
  );
}
