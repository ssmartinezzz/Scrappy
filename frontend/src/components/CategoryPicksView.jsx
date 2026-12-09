import { useCallback, useEffect, useRef, useState } from 'react';
import { LayoutGrid, List } from 'lucide-react';
import { fetchMejoresPicks, fmt } from '../api';
import { deporteLabel } from '../lib/deportes';
import PickCard from './PickCard';
import CategoryPicksCarousel from './CategoryPicksCarousel';

export function tagline(cat, pick, mediana) {
  if (!pick) return '';
  const badge = pick.badge;
  const pctil = pick.pctil;
  const unitVal = pick.precioUnitario ?? pick.precio;
  const pct = mediana > 0 ? ((mediana - unitVal) / mediana * 100).toFixed(0) : null;

  if (badge === 'all_time_low')  return 'Nunca estuvo tan barato — mínimo histórico';
  if (badge === 'verified_deal') return 'Descuento verificado estadísticamente';
  if (pct && pct >= 25)  return `Un ${pct}% más barato que la media de ${cat}`;
  if (pct && pct >= 10)  return `Por debajo de la media — buena relación precio/calidad`;
  if (pctil && pctil <= 15) return `Percentil ${pctil}° — entre los más accesibles`;
  if (pick.segment === 'premium') return 'La opción premium más accesible ahora mismo';
  return `El mejor precio/calidad en ${cat} en este momento`;
}

const productos = n => `${n.toLocaleString('es-AR')} ${n === 1 ? 'producto' : 'productos'}`;

const VIEW_MODE_KEY = 'picks:viewMode';

function leerModo() {
  try {
    return localStorage.getItem(VIEW_MODE_KEY) === 'list' ? 'list' : 'carousel';
  } catch {
    return 'carousel';
  }
}

function mensajeVacio(capacidad, deporte, sub) {
  if (capacidad) return 'Sin productos con esta capacidad todavía.';
  if (deporte) return 'Sin productos para este deporte todavía.';
  if (sub) return 'Sin productos en esta subcategoría todavía.';
  return 'Todavía no hay productos para esta categoría.';
}

function useFiltro(valorControlado, onChange, alCambiar) {
  const [local, setLocal] = useState('');
  const controlado = onChange !== undefined;
  const valor = controlado ? (valorControlado ?? '') : local;
  const elegir = (nuevo, ...opciones) => {
    if (controlado) onChange(nuevo, ...opciones); else setLocal(nuevo);
    alCambiar();
  };
  return [valor, elegir, setLocal];
}

export default function CategoryPicksView({ cat, onBack, onProductClick, pickFilters, subChips, migas, sub: subControlado, onSubChange,
  capacidad: capControlada, onCapacidadChange, deportes, deporte: deporteControlado, onDeporteChange }) {
  const [capElegida, setCapacidad, setCapLocal] = useFiltro(capControlada, onCapacidadChange, () => {});
  const limpiarCapacidad = () => { if (onCapacidadChange === undefined) setCapLocal(''); };
  const [sub, setSub, setSubLocal] = useFiltro(subControlado, onSubChange, limpiarCapacidad);
  const [deporte, setDeporte, setDeporteLocal] = useFiltro(deporteControlado, onDeporteChange, limpiarCapacidad);
  const capacidad = sub ? capElegida : '';
  const filtrado = Boolean(sub || deporte);
  const [viewMode, setViewMode] = useState(leerModo);
  const elegirModo = modo => {
    setViewMode(modo);
    try { localStorage.setItem(VIEW_MODE_KEY, modo); } catch { }
  };

  const filtros = pickFilters || { rubro: '', gymrat: false, genero: '' };
  const filtrosKey = `${filtros.rubro}|${filtros.gymrat}|${filtros.genero}`;
  const subKey = `${cat.categoria}|${filtrosKey}|${sub}|${deporte}`;
  const listaKey = `${subKey}|${capacidad}`;
  const [lista, setLista] = useState({ key: listaKey, extra: [], cursor: null, fin: false, total: null });
  const vigente = lista.key === listaKey ? lista : { key: listaKey, extra: [], cursor: null, fin: false, total: null };
  const { extra, cursor, fin, total } = vigente;
  const [cubetas, setCubetas] = useState({ key: subKey, items: [], titulo: '' });
  const capacidades = cubetas.key === subKey ? cubetas.items : [];
  const cargando = useRef(null);
  const [sentinel, setSentinel] = useState(null);

  useEffect(() => { setSubLocal(''); setCapLocal(''); setDeporteLocal(''); }, [cat.categoria, filtrosKey]);

  const cargarMas = useCallback(async () => {
    if (cargando.current === listaKey) return;
    cargando.current = listaKey;
    try {
      const page = await fetchMejoresPicks(cat.categoria, { ...filtros, subCategoria: sub, ...(deporte ? { deporte } : {}), ...(capacidad ? { capacidad } : {}), cursor });
      if (sub && Array.isArray(page?.capacidades)) setCubetas({ key: subKey, items: page.capacidades, titulo: page.capacidadTitulo || '' });
      setLista(prev => {
        const base = prev.key === listaKey ? prev : { key: listaKey, extra: [], cursor: null, fin: false, total: null };
        const vistos = new Set([...(filtrado ? [] : cat.picks || []), ...base.extra].map(p => p.url));
        const nextCursor = page?.nextCursor || null;
        return {
          key: listaKey,
          extra: [...base.extra, ...(page?.picks || []).filter(p => !vistos.has(p.url))],
          cursor: nextCursor,
          fin: !nextCursor,
          total: typeof page?.total === 'number' ? page.total : base.total,
        };
      });
    } catch {
    } finally {
      if (cargando.current === listaKey) cargando.current = null;
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [listaKey, cursor]);

  useEffect(() => {
    if (fin) return;
    const el = sentinel;
    if (!el) return;
    const observer = new IntersectionObserver(
      entries => { if (entries[0].isIntersecting) cargarMas(); },
      { rootMargin: '600px', threshold: 0 }
    );
    observer.observe(el);
    return () => observer.disconnect();
  }, [fin, cargarMas, sentinel]);

  const capHuerfana = Boolean(capacidad && cubetas.key === subKey && cubetas.items.length > 0
    && !cubetas.items.some(c => c.slug === capacidad));
  useEffect(() => {
    if (capHuerfana) setCapacidad('', { replace: true });
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [capHuerfana]);

  const todos = filtrado ? extra : [...(cat.picks || []), ...extra];
  const firstPick = todos[0];
  const centinela = fin ? null : <div ref={setSentinel} className="picks-sentinel" />;
  const modoBtn = (modo, etiqueta, Icono) => (
    <button type="button" className={`picks-view-btn${viewMode === modo ? ' active' : ''}`}
      aria-pressed={viewMode === modo} aria-label={etiqueta} title={etiqueta} onClick={() => elegirModo(modo)}>
      <Icono size={18} aria-hidden="true" />
    </button>
  );

  return (
    <div className="picks-catdetail">
      <nav className="picks-crumbbar" aria-label="Ubicación">
        <button onClick={onBack} className="picks-back-btn">
          ← Volver
        </button>
        <ol className="picks-crumbs">
          {(migas || []).map(m => (
            <li key={m.label}>
              <button type="button" className="picks-crumb" onClick={m.onClick}>{m.label}</button>
            </li>
          ))}
          <li aria-current="page" className="picks-crumb-actual">{cat.categoria}</li>
        </ol>
      </nav>

      <h2 className="picks-catdetail-title">
        {cat.categoria}
      </h2>
      <p className="picks-catdetail-meta">
        {productos(filtrado && total !== null ? total : (cat.count || 0))} · mediana ${fmt(cat.mediana)}
      </p>
      {firstPick && (
        <p className="picks-catdetail-tagline">
          "{tagline(cat.categoria, firstPick, cat.mediana)}"
        </p>
      )}

      <div className="picks-catdetail-toolbar">
        {subChips?.length > 0 && (
          <fieldset className="picks-subchips" aria-label="Subcategoría">
            {['', ...subChips].map(chip => {
              const valor = chip.value ?? chip;
              return (
                <button key={valor || 'todos'} type="button" onClick={() => setSub(valor)}
                  className={`picks-rubro-btn${sub === valor ? ' active' : ''}`}
                >{valor ? (chip.label ?? chip) : 'Todos'}</button>
              );
            })}
          </fieldset>
        )}
        {deportes?.length > 0 && (
          <fieldset className="picks-subchips" aria-label="Deporte">
            {[{ valor: '' }, ...deportes].map(d => (
              <button key={d.valor || 'todos'} type="button" onClick={() => setDeporte(d.valor)}
                className={`picks-rubro-btn${deporte === d.valor ? ' active' : ''}`}
              >{d.valor ? `${deporteLabel(d.valor)} (${d.count})` : 'Todos los deportes'}</button>
            ))}
          </fieldset>
        )}
        {sub && capacidades.length > 0 && (
          <fieldset className="picks-subchips" aria-label={cubetas.titulo || 'Capacidad'}>
            {[{ slug: '', label: 'Todas' }, ...capacidades].map(c => (
              <button key={c.slug || 'todas'} type="button" onClick={() => setCapacidad(c.slug)}
                className={`picks-rubro-btn${capacidad === c.slug ? ' active' : ''}`}
              >{c.label}{c.slug && typeof c.count === 'number' ? ` (${c.count})` : ''}</button>
            ))}
          </fieldset>
        )}
        <fieldset className="picks-view-toggle" aria-label="Modo de vista">
          {modoBtn('carousel', 'Vista carrusel', LayoutGrid)}
          {modoBtn('list', 'Vista lista', List)}
        </fieldset>
      </div>

      {todos.length === 0 && fin && (
        <div className="picks-empty">
          {mensajeVacio(capacidad, deporte, sub)}
        </div>
      )}

      {todos.length > 0 && viewMode === 'carousel' && (
        <CategoryPicksCarousel
          title={cat.categoria}
          items={todos}
          trailing={centinela}
          renderItem={pick => (
            <PickCard pick={pick} mediana={cat.mediana} onClick={onProductClick}/>
          )}
        />
      )}

      {todos.length > 0 && viewMode === 'list' && (
        <div className="picks-grid">
          {todos.map(pick => (
            <PickCard key={pick.url} pick={pick} mediana={cat.mediana} onClick={onProductClick}/>
          ))}
        </div>
      )}
      {(todos.length === 0 || viewMode === 'list') && centinela}
    </div>
  );
}
