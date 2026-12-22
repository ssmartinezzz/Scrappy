import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchMejoresPicks } from '../api';
import { deporteLabel } from '../lib/deportes';
import { dinero } from '../lib/precioProducto';
import PickCard from './PickCard';
import CategoryPicksCarousel from './CategoryPicksCarousel';
import Segmento from './picks/Segmento';
import Volver from './picks/Volver';

const productos = n => `${n.toLocaleString('es-AR')} ${n === 1 ? 'producto' : 'productos'}`;

const MODOS = [{ key: 'carousel', label: 'Carrusel' }, { key: 'list', label: 'Grilla' }];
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

function Chips({ etiqueta, opciones, valor, onElegir }) {
  return (
    <fieldset className="pic-filtro" aria-label={etiqueta}>
      {opciones.map(o => (
        <button key={o.valor || 'todos'} type="button" onClick={() => onElegir(o.valor)} title={o.titulo}
          aria-pressed={valor === o.valor} className={`pic-chip${valor === o.valor ? ' active' : ''}`}>
          {o.texto}{o.cuenta > 0 && <span className="pic-chip-cuenta" aria-hidden="true"> {o.cuenta.toLocaleString('es-AR')}</span>}
        </button>
      ))}
    </fieldset>
  );
}

function opcionesDeSub(chips, subs) {
  const cuentas = new Map((subs || []).map(s => [s.valor, s.count]));
  return [
    { valor: '', texto: 'Todos' },
    ...chips.map(c => {
      const valor = c.value ?? c;
      const cuenta = cuentas.get(valor) ?? 0;
      return { valor, texto: c.label ?? c, cuenta, titulo: cuenta > 0 ? productos(cuenta) : undefined };
    }),
  ];
}

const conCuenta = (texto, count) => (typeof count === 'number' ? `${texto} (${count})` : texto);

export default function CategoryPicksView({ cat, onBack, onProductClick, pickFilters, subChips, destino = 'Picks', sub: subControlado, onSubChange,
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
  const cuenta = filtrado && total !== null ? total : (cat.count || 0);
  const centinela = fin ? null : <div ref={setSentinel} className="picks-sentinel" />;
  const tarjeta = pick => <PickCard key={pick.url} pick={pick} mediana={cat.mediana} onClick={onProductClick}/>;

  return (
    <div className="pic pic-detalle">
      <div className="pic-volver-fijo"><Volver destino={destino} onVolver={onBack} /></div>
      <header className="pic-titulo">
        <h1 className="mar-h1" tabIndex={-1}>{cat.categoria}</h1>
        <p className="mar-sub">{productos(cuenta)}{cat.mediana > 0 && `, precio del medio ${dinero(cat.mediana)}`}</p>
      </header>

      <div className="pic-barra">
        <div className="pic-filtros">
          {subChips?.length > 0 && (
            <Chips etiqueta="Subcategoría" opciones={opcionesDeSub(subChips, cat.subCategorias)} valor={sub} onElegir={v => setSub(v)} />
          )}
          {deportes?.length > 0 && (
            <Chips etiqueta="Deporte" valor={deporte} onElegir={v => setDeporte(v)}
              opciones={[{ valor: '', texto: 'Todos los deportes' },
                ...deportes.map(d => ({ valor: d.valor, texto: conCuenta(deporteLabel(d.valor), d.count) }))]} />
          )}
          {sub && capacidades.length > 0 && (
            <Chips etiqueta={cubetas.titulo || 'Capacidad'} valor={capacidad} onElegir={v => setCapacidad(v)}
              opciones={[{ valor: '', texto: 'Todas' },
                ...capacidades.map(c => ({ valor: c.slug, texto: conCuenta(c.label, c.count) }))]} />
          )}
        </div>
        <Segmento etiqueta="Modo de vista" opciones={MODOS} valor={viewMode} onElegir={elegirModo} />
      </div>

      <div className="pic-cuerpo">
        {todos.length === 0 && fin && (
          <p className="picks-empty">{mensajeVacio(capacidad, deporte, sub)}</p>
        )}
        {todos.length > 0 && viewMode === 'carousel' && (
          <CategoryPicksCarousel key={listaKey} title={cat.categoria} className="pic-carrusel-productos" items={todos}
            total={cuenta} trailing={centinela} renderItem={tarjeta} />
        )}
        {todos.length > 0 && viewMode === 'list' && <div className="picks-grid">{todos.map(tarjeta)}</div>}
        {(todos.length === 0 || viewMode === 'list') && centinela}
      </div>
    </div>
  );
}
