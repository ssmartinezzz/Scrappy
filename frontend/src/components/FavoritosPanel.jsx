import { useMemo, useState } from 'react';
import { LayoutGrid, List, ShoppingBag } from 'lucide-react';
import BuySignal from './BuySignal';
import { esSinStock } from './StockBadge';
import SavedOutfitCard from './SavedOutfitCard';
import SavedPcCard from './SavedPcCard';
import { TiltCarousel } from './ui/tilt-carousel';
import { ImageWithFallback } from './ui/image-with-fallback';
import { fmt } from '../api';
import { SEMANTIC } from '../lib/colors';

function ImgFallbackIcon({ size = 20 }) {
  return <ShoppingBag aria-hidden="true" size={size} className="text-t4" strokeWidth={1.5} />;
}

const VIEW_MODE_KEY = 'favoritos:viewMode';

export default function FavoritosPanel({
  favoritos, onOpenDetail, onDeleteFavorito,
  savedOutfits = [], savedPcs = [],
  onDeleteSavedOutfit, onRenameSavedOutfit,
  onDeleteSavedPc, onRenameSavedPc,
  avisos = null,
}) {
  const items = favoritos || [];

  const [viewMode, setViewMode] = useState(() => {
    if (typeof window === 'undefined') return 'carousel';
    try {
      return localStorage.getItem(VIEW_MODE_KEY) === 'list' ? 'list' : 'carousel';
    } catch {
      return 'carousel';
    }
  });

  function handleSetViewMode(mode) {
    setViewMode(mode);
    if (typeof window === 'undefined') return;
    try {
      localStorage.setItem(VIEW_MODE_KEY, mode);
    } catch {
    }
  }

  const [expandido, setExpandido] = useState(null);
  const miembrosId = (coleccion, id) => `favoritos-${coleccion}-miembros-${id}`;
  const toggle = (coleccion, id) => setExpandido(prev =>
    prev && prev.coleccion === coleccion && prev.id === id ? null : { coleccion, id });

  const slides = useMemo(() => {
    const ordenados = [...items].sort((a, b) => Number(esSinStock(a)) - Number(esSinStock(b)));
    const productos = ordenados.map(f => ({
      kind: 'product',
      id: f.url,
      title: f.nombre || f.url,
      cta: 'Ver detalle',
      image: f.img,
      descontinuado: f.descontinuado,
      sinStock: esSinStock(f),
      onActivate: () => onOpenDetail?.(f),
    }));
    const coleccion = (lista, nombreColeccion, miembrosDe, etiqueta) => lista.map(x => ({
      kind: 'outfit',
      id: `${nombreColeccion}-${x.id}`,
      title: x.nombre || etiqueta,
      cta: `Ver ${etiqueta.toLowerCase()}`,
      members: miembrosDe(x),
      expanded: expandido?.coleccion === nombreColeccion && expandido?.id === x.id,
      controlsId: miembrosId(nombreColeccion, x.id),
      onActivate: () => toggle(nombreColeccion, x.id),
    }));
    return [
      ...productos,
      ...coleccion(savedOutfits, 'outfit', o => o.slots || [], 'Outfit'),
      ...coleccion(savedPcs, 'pc', p => p.picks || [], 'PC'),
    ];
  }, [items, savedOutfits, savedPcs, onOpenDetail, expandido]);

  const esOutfit = expandido?.coleccion === 'outfit';
  const abierto = expandido && (esOutfit
    ? savedOutfits.find(o => o.id === expandido.id)
    : savedPcs.find(p => p.id === expandido.id));
  let miembrosAbiertos = [];
  if (abierto) miembrosAbiertos = (esOutfit ? abierto.slots : abierto.picks) || [];
  const hayAlgo = items.length > 0 || savedOutfits.length > 0 || savedPcs.length > 0;

  return (
    <div style={{ display:'flex', flexDirection:'column', height:'100%' }}>
      <div style={{
        padding:'.65rem 1.25rem', background:'var(--s1)',
        borderBottom:'1px solid var(--bd)',
        display:'flex', flexWrap:'wrap', gap:8, alignItems:'center',
        position:'sticky', top:0, zIndex:10,
      }}>
        <div>
          <div style={{ fontSize:'.85rem', fontWeight:800, color:'var(--t1)' }}>
            ⭐ Favoritos
          </div>
          <div style={{ fontSize:'.65rem', color:'var(--t4)' }}>
            {items.length} producto{items.length === 1 ? '' : 's'} guardado{items.length === 1 ? '' : 's'}
          </div>
        </div>

        {hayAlgo && (
          <fieldset aria-label="Modo de vista de favoritos" style={{ display:'flex', gap:8, margin:'0 0 0 auto', padding:0, border:0, minWidth:0 }}>
            <button
              type="button"
              className="favoritos-toggle-btn"
              aria-pressed={viewMode === 'carousel'}
              aria-label="Vista carrusel"
              title="Vista carrusel"
              onClick={() => handleSetViewMode('carousel')}
              style={{
                width:44, height:44, display:'flex', alignItems:'center', justifyContent:'center',
                borderRadius:8, border:'1.5px solid var(--bd2)', cursor:'pointer',
                background: viewMode === 'carousel' ? 'var(--p)' : 'var(--s2)',
                color: viewMode === 'carousel' ? 'var(--on-accent)' : 'var(--t3)',
              }}>
              <LayoutGrid size={18} aria-hidden="true" />
            </button>
            <button
              type="button"
              className="favoritos-toggle-btn"
              aria-pressed={viewMode === 'list'}
              aria-label="Vista lista"
              title="Vista lista"
              onClick={() => handleSetViewMode('list')}
              style={{
                width:44, height:44, display:'flex', alignItems:'center', justifyContent:'center',
                borderRadius:8, border:'1.5px solid var(--bd2)', cursor:'pointer',
                background: viewMode === 'list' ? 'var(--p)' : 'var(--s2)',
                color: viewMode === 'list' ? 'var(--on-accent)' : 'var(--t3)',
              }}>
              <List size={18} aria-hidden="true" />
            </button>
          </fieldset>
        )}
      </div>

      {avisos}

      <div style={{ flex:1, overflowY:'auto', padding:'1rem 1.25rem' }}>

        {!hayAlgo && (
          <div style={{ color:'var(--t4)', textAlign:'center', padding:'3rem', lineHeight:1.9 }}>
            <div>Todavía no marcaste productos como favoritos. Usá el botón ☆ en cada producto del catálogo.</div>
            <div>Todavía no guardaste ningún outfit. Armá uno en Armadores → Outfits.</div>
            <div>Todavía no guardaste ninguna PC. Armá una en Armadores → PCs.</div>
          </div>
        )}

        {hayAlgo && viewMode === 'carousel' && (
          <>
            <TiltCarousel slides={slides} />

            {abierto && (
              <section
                id={miembrosId(expandido.coleccion, abierto.id)}
                aria-label={`Componentes de ${abierto.nombre || 'Guardado'}`}
                style={{
                  marginTop:20, display:'flex', flexDirection:'column', gap:8,
                  maxWidth:480, marginLeft:'auto', marginRight:'auto',
                }}>
                <div style={{ fontSize:'.72rem', fontWeight:700, color:'var(--t3)' }}>
                  {expandido.coleccion === 'outfit' ? 'Prendas' : 'Componentes'} de "{abierto.nombre || 'Guardado'}"
                </div>
                {miembrosAbiertos.map(m => (
                  <button
                    key={m.url}
                    type="button"
                    className="favoritos-outfit-member"
                    onClick={() => onOpenDetail?.(m)}
                    style={{
                      display:'flex', alignItems:'center', gap:10, minHeight:44,
                      background:'var(--s2)', border:'1px solid var(--bd)', borderRadius:8,
                      padding:'.5rem .65rem', cursor:'pointer', textAlign:'left',
                    }}>
                    <ImageWithFallback
                      src={m.img}
                      alt={m.nombre}
                      loading="lazy"
                      className="h-11 w-11 flex-shrink-0 rounded-md border border-border object-cover"
                      fallbackClassName="flex h-11 w-11 flex-shrink-0 items-center justify-center rounded-md border border-border bg-s3"
                      fallback={<ImgFallbackIcon size={18} />}
                    />
                    <div style={{ flex:1, minWidth:0 }}>
                      <div style={{
                        fontSize:'.78rem', fontWeight:600, color:'var(--t1)',
                        overflow:'hidden', whiteSpace:'nowrap', textOverflow:'ellipsis',
                      }}>{m.nombre || '—'}</div>
                      <div style={{ fontSize:'.7rem', color:'var(--t3)' }}>{m.sitio}</div>
                    </div>
                    {m.precio > 0 && (
                      <div style={{ fontSize:'.75rem', fontWeight:700, color:'var(--p2)', flexShrink:0 }}>
                        ${fmt(m.precio)}
                      </div>
                    )}
                  </button>
                ))}
              </section>
            )}
          </>
        )}

        {hayAlgo && viewMode === 'list' && (
        <>
        {savedOutfits.length > 0 && (
          <section style={{ marginBottom:'1.5rem' }}>
            <h2 style={{ fontSize:'.85rem', fontWeight:800, color:'var(--t1)', marginBottom:12 }}>
              👕 Outfits guardados
            </h2>
            <div style={{ display:'flex', flexDirection:'column', gap:10, maxWidth:680 }}>
              {savedOutfits.map(o => (
                <SavedOutfitCard
                  key={o.id}
                  outfit={o}
                  onDelete={onDeleteSavedOutfit}
                  onRename={onRenameSavedOutfit}
                  onOpenDetail={onOpenDetail}
                />
              ))}
            </div>
          </section>
        )}

        {savedPcs.length > 0 && (
          <section style={{ marginBottom:'1.5rem' }}>
            <h2 style={{ fontSize:'.85rem', fontWeight:800, color:'var(--t1)', marginBottom:12 }}>
              🖥 PCs guardadas
            </h2>
            <div style={{ display:'flex', flexDirection:'column', gap:10, maxWidth:680 }}>
              {savedPcs.map(p => (
                <SavedPcCard
                  key={p.id}
                  pc={p}
                  onDelete={onDeleteSavedPc}
                  onRename={onRenameSavedPc}
                />
              ))}
            </div>
          </section>
        )}

        {items.length > 0 && (
          <div style={{ display:'flex', flexDirection:'column', gap:10, maxWidth:680 }}>
            {items.map(f => (
              <div key={f.url}
                className="fav-row"
                style={{
                  display:'flex', gap:10, alignItems:'flex-start',
                  background:'var(--s2)', borderRadius:10, padding:'.75rem',
                  border:'1.5px solid', cursor:'pointer',
                }}>

                <ImageWithFallback
                  src={f.img}
                  alt={f.nombre}
                  loading="lazy"
                  className="h-16 w-16 flex-shrink-0 rounded-lg border border-border object-cover"
                  fallbackClassName="flex h-16 w-16 flex-shrink-0 items-center justify-center rounded-lg border border-border bg-s3"
                  fallback={<ImgFallbackIcon size={24} />}
                />

                <div style={{ flex:1, minWidth:0, display:'flex', flexDirection:'column', gap:4 }}>
                  <div style={{ display:'flex', alignItems:'center', gap:8 }}>
                    <button
                      type="button"
                      className="fav-row-open"
                      onClick={() => onOpenDetail?.(f)}
                      style={{
                        fontSize:'.8rem', fontWeight:600, color:'var(--t1)', flex:1, minWidth:0,
                        overflow:'hidden', whiteSpace:'nowrap', textOverflow:'ellipsis',
                        display:'block', textAlign:'left', background:'none', border:'none',
                        padding:0, fontFamily:'inherit', cursor:'pointer',
                      }}>{f.nombre || f.url}</button>

                    {f.descontinuado && (
                      <span style={{
                        fontSize:'.6rem', fontWeight:700, color: SEMANTIC.negative,
                        background: `color-mix(in srgb, ${SEMANTIC.negative} 12%, transparent)`, padding:'2px 8px', borderRadius:12,
                        whiteSpace:'nowrap',
                      }}>Descontinuado</span>
                    )}
                    <button
                      onClick={e => { e.stopPropagation(); onDeleteFavorito?.(f.url); }}
                      title="Quitar de favoritos"
                      style={{
                        background:'var(--s3)', border:'1px solid var(--bd)',
                        borderRadius:6, cursor:'pointer',
                        fontSize:'.72rem', color:'var(--t2)',
                        padding:'2px 7px', flexShrink:0, lineHeight:1.4,
                      }}>✕</button>
                  </div>

                  <div style={{ display:'flex', gap:8, alignItems:'center' }}>
                    <span style={{ fontSize:'.65rem', color:'var(--t4)' }}>{f.sitio}</span>
                    {f.precio > 0 && (
                      <span style={{ fontSize:'.72rem', fontWeight:700, color:'var(--p2)' }}>
                        ${fmt(f.precio)}
                      </span>
                    )}
                  </div>

                  {!f.descontinuado && <BuySignal url={f.url}/>}
                </div>
              </div>
            ))}
          </div>
        )}
        </>
        )}
      </div>
    </div>
  );
}
