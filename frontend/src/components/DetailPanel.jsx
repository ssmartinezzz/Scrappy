import { useEffect, useMemo, useRef, useState } from 'react';
import { ExternalLink, Scale, Star, Trash2, X } from 'lucide-react';
import * as DialogPrimitive from '@radix-ui/react-dialog';
import { fetchHistorial, fetchProductoDetalle } from '../api';
import { Dialog, DialogTitle } from './ui/dialog';
import StockBadge from './StockBadge';
import PromosDetalle from './PromosDetalle';
import FinanBadge from './FinanBadge';
import VeredictoPanel from './VeredictoPanel';
import HistorialPrecio from './HistorialPrecio';
import PreciosExternos from './PreciosExternos';
import ComoEvaluamos from './ComoEvaluamos';
import { useRecomendacion } from '../hooks/useRecomendacion';
import { useArrastreCierre } from '../hooks/useArrastreCierre';
import { useViajeFoto } from '../hooks/useViajeFoto';
import { CIERRE_MS, MARGEN_CIERRE_MS, destacarFavorito } from '../lib/motion';
import { dinero, descuentoPct } from '../lib/precioProducto';
import { veredicto } from '../lib/veredicto';

const CONFIRMAR_ELIMINAR = '¿Eliminar este producto de tu catálogo? Puede volver a aparecer si el sitio lo sigue vendiendo en el próximo scraping.';

function badgesDe(ml) {
  if (ml.badges?.length) return ml.badges;
  return ml.badge ? [ml.badge] : [];
}

function tituloComparar(isInComparar, compararLleno) {
  if (isInComparar) return 'Quitar del comparador';
  return compararLleno ? 'El comparador admite hasta 4 productos' : 'Comparar';
}

function Cabecera({ p }) {
  const descuento = descuentoPct(p);
  return (
    <section className="detail-cabecera">
      <span className="detail-sitio">{p.sitio}</span>
      <DialogTitle asChild><h2 className="detail-titulo">{p.nombre}</h2></DialogTitle>
      {p.segmento?.etiqueta && (
        <div className="detail-segmento" title={p.segmento.ruta?.map(n => n.etiqueta).join(' › ')}>
          {p.segmento.etiqueta}
        </div>
      )}
      <div className="detail-precio-fila">
        <span className="detail-precio">{dinero(p.precio)}</span>
        {p.precioOrig != null && <span className="detail-precio-orig">{dinero(p.precioOrig)}</span>}
        {descuento != null && <span className="detail-descuento">-{descuento}%</span>}
        <StockBadge product={p} />
      </div>
      {p.esPack && (
        <div className="detail-pack">{dinero(p.precioUnitario)} c/u, x{p.cantidadUnidades}</div>
      )}
    </section>
  );
}

function Talles({ talles }) {
  if (!talles?.length) return null;
  return (
    <section className="detail-seccion">
      <h3 className="detail-h">Talles</h3>
      <ul className="detail-talles">
        {talles.map(t => <li key={t} className="talle-chip">{t}</li>)}
      </ul>
    </section>
  );
}

function Acciones({ product, isFavorito, isInComparar, compararLleno, onToggleFavorito, onToggleComparar, onClose }) {
  return (
    <div className="detail-acciones">
      {onToggleFavorito && (
        <button
          type="button"
          className={`detail-action-btn detail-fav-btn${isFavorito ? ' added' : ''}`}
          aria-pressed={isFavorito}
          aria-label={isFavorito ? 'Quitar de favoritos' : 'Agregar a favoritos'}
          title={isFavorito ? 'Quitar de favoritos' : 'Agregar a favoritos'}
          onClick={e => {
            if (!isFavorito) destacarFavorito(e.currentTarget);
            onToggleFavorito(product);
          }}
        ><Star size={22} aria-hidden="true" fill={isFavorito ? 'currentColor' : 'none'} /></button>
      )}
      {onToggleComparar && (
        <button
          type="button"
          className={`detail-action-btn detail-compare-btn${isInComparar ? ' added' : ''}`}
          aria-pressed={isInComparar}
          aria-label={isInComparar ? 'Quitar del comparador' : 'Comparar'}
          title={tituloComparar(isInComparar, compararLleno)}
          disabled={compararLleno && !isInComparar}
          onClick={() => onToggleComparar(product)}
        ><Scale size={22} aria-hidden="true" /></button>
      )}
      <button type="button" className="detail-action-btn detail-cerrar" aria-label="Cerrar" onClick={onClose}>
        <X size={22} aria-hidden="true" />
      </button>
    </div>
  );
}

export default function DetailPanel({
  product, catStats, onClose, cerrando = false, onCerrado,
  isFavorito = false, isInComparar = false, compararLleno = false,
  onToggleFavorito, onToggleComparar, onVer, onDelete,
}) {
  const [hist, setHist] = useState(product.url ? undefined : null);
  const [cargandoDetalle, setCargandoDetalle] = useState(Boolean(product.key));
  const [vivo, setVivo] = useState(null);
  const [promos, setPromos] = useState([]);
  const [segmentoStats, setSegmentoStats] = useState(null);
  const panelRef = useRef(null);
  const scrollRef = useRef(null);
  const zonaRef = useRef(null);
  const [abridor] = useState(() => document.activeElement);

  useEffect(() => {
    setVivo(null);
    setPromos([]);
    setSegmentoStats(null);
    setCargandoDetalle(Boolean(product.key));
    if (!product.key) return;
    let montado = true;
    fetchProductoDetalle(product.key)
      .then(d => {
        if (!montado) return;
        if (!product.ml && d?.producto) setVivo(d.producto);
        if (Array.isArray(d?.promos)) setPromos(d.promos);
        if (d?.segmentoStats) setSegmentoStats(d.segmentoStats);
      })
      .catch(() => {})
      .finally(() => { if (montado) setCargandoDetalle(false); });
    return () => { montado = false; };
  }, [product.key, product.ml]);

  const p = vivo ? { ...vivo, ...product } : product;
  const ml = p.ml || {};
  const st = segmentoStats ?? catStats?.[p.categoria];
  const statsPanel = useMemo(
    () => (st ? { ...st, etiqueta: st.etiqueta || p.categoria } : null),
    [st, p.categoria],
  );
  const precioComp = p.precioUnitario ?? p.precio;
  const veredictoCard = veredicto(p);
  const recomendacion = useRecomendacion(p.url);

  useEffect(() => {
    if (!product.url) return;
    setHist(undefined);
    fetchHistorial(product.url).then(h => setHist(h ?? null)).catch(() => setHist(null));
  }, [product.url]);

  useEffect(() => {
    if (!cerrando) return undefined;
    const panel = panelRef.current;
    const alTerminar = e => { if (e.target === panel) onCerrado(); };
    panel.addEventListener('animationend', alTerminar);
    const temporizador = setTimeout(onCerrado, CIERRE_MS + MARGEN_CIERRE_MS);
    return () => {
      panel.removeEventListener('animationend', alTerminar);
      clearTimeout(temporizador);
    };
  }, [cerrando, onCerrado]);

  useArrastreCierre({ zonaRef, panelRef, scrollRef, onClose });
  useViajeFoto({ zonaRef, panelRef, cerrando });

  const estado = cerrando ? 'cerrando' : 'abierto';

  return (
    <Dialog open modal onOpenChange={next => { if (!next) onClose(); }}>
      <DialogPrimitive.Portal>
        <DialogPrimitive.Overlay className="detail-backdrop" data-estado={estado} />
      </DialogPrimitive.Portal>
      <DialogPrimitive.Content
        ref={panelRef}
        onEscapeKeyDown={onClose}
        onPointerDownOutside={onClose}
        onCloseAutoFocus={e => {
          e.preventDefault();
          abridor?.focus?.({ preventScroll: true });
        }}
        data-estado={estado}
        className="detail-panel outline-none"
      >
        <div className="detail-scroll" ref={scrollRef}>
          <div className="detail-foto-zona" ref={zonaRef}>
            <span className="detail-asa" aria-hidden="true" />
            {p.img ? (
              <img className="detail-img" data-detalle-foto src={p.img} alt={p.nombre}
                   onError={e => { e.target.style.display = 'none'; }} />
            ) : (
              <span className="detail-foto-vacia">{p.sitio}</span>
            )}
          </div>
          <Acciones
            product={product} isFavorito={isFavorito} isInComparar={isInComparar} compararLleno={compararLleno}
            onToggleFavorito={onToggleFavorito} onToggleComparar={onToggleComparar} onClose={onClose}
          />

          <div className="detail-body">
            <Cabecera p={p} />
            <VeredictoPanel
              precio={precioComp} stats={statsPanel} recomendacion={recomendacion}
              veredictoCard={veredictoCard}
              otrosBadges={badgesDe(ml).filter(b => b !== veredictoCard?.clave)}
            />
            <Talles talles={p.talles} />
            <HistorialPrecio hist={hist} productKey={p.key} onClose={onClose} />
            <PromosDetalle promos={promos} cargando={cargandoDetalle} />
            {p.senalFinanciacion?.senal && (
              <section className="detail-seccion">
                <h3 className="detail-h">Financiación</h3>
                <FinanBadge finan={p.senalFinanciacion} />
              </section>
            )}
            <PreciosExternos product={p} />
            <ComoEvaluamos st={st} data={recomendacion.data} indices={recomendacion.indices} />
            {onDelete && (
              <button type="button" className="detail-eliminar"
                      onClick={() => { if (window.confirm(CONFIRMAR_ELIMINAR)) onDelete(p); }}>
                <Trash2 size={18} aria-hidden="true" />
                Eliminar del catálogo
              </button>
            )}
          </div>
        </div>

        {p.url && (
          <div className="detail-footer">
            <a href={p.url} target="_blank" rel="noopener noreferrer" onClick={onVer}
               aria-label={`Ver en ${p.sitio} (se abre en una pestaña nueva)`} className="detail-ver-btn">
              Ver en {p.sitio} <ExternalLink size={20} aria-hidden="true" />
            </a>
          </div>
        )}
      </DialogPrimitive.Content>
    </Dialog>
  );
}
