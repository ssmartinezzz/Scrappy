import { useReducer, useEffect, useLayoutEffect, useCallback, useMemo, useRef, useState, lazy, Suspense } from 'react';
import { useNavigate, useLocation, Outlet, useOutletContext } from 'react-router-dom';
import { readStatus } from '../lib/readStatus';
import { useSalidaDiferida } from '../hooks/useSalidaDiferida';
import { useMlStatus, useScrapeStatus, useStreamEvent } from '../hooks/EventStreamProvider';
import { fetchData, fetchFacets, fetchFavoritos, addFavorito, removeFavorito, deleteProducto,
         fetchMlEstado, startMlTraining, renormalizarCatalogo,
         fetchSavedOutfits, saveOutfit, deleteSavedOutfit, renameOutfit,
         fetchSavedPcs, savePc, deleteSavedPc, renamePc,
         fetchTendencias } from '../api';
import Topbar        from './Topbar';
import PrimaryNav    from './nav/PrimaryNav';
import NavDrawer     from './nav/NavDrawer';
import SearchHero    from './SearchHero';
import CatalogoFilterBar from './CatalogoFilterBar';
import SinResultados from './filtros/SinResultados';
import { useEsperaAgrupada } from '../hooks/useEsperaAgrupada';
import useStickyFilterBar from '../hooks/useStickyFilterBar';
import ProductGrid   from './ProductGrid';
import RouteFallback from './RouteFallback';
import { CompareBar, CompareModal } from './CompareComponents';
import { CONFIG_DEFAULT } from '../lib/scrapeDefaults';
import { useAuth } from '../auth/AuthProvider';
import { useInterruptedRun } from '../hooks/useInterruptedRun';
import InterruptedRunBanner from './InterruptedRunBanner';
import { useFailedLastRun } from '../hooks/useFailedLastRun';
import FailedLastRunBanner from './FailedLastRunBanner';
import AvisosBajaPrecio from './AvisosBajaPrecio';

const GpuTrainingOverlay = lazy(() => import('./GpuTrainingOverlay'));
const DetailPanel    = lazy(() => import('./DetailPanel'));
const AgentChatPanel = lazy(() => import('./AgentChatPanel'));

const MercadoPanel    = lazy(() => import('./mercado/MercadoPanel'));
const OportunidadesPanel = lazy(() => import('./OportunidadesPanel'));
const OportunidadesBadgePage = lazy(() => import('./OportunidadesBadgePage'));
const PicksPanel     = lazy(() => import('./PicksPanel'));
const MarcasPanel    = lazy(() => import('./MarcasPanel'));
const FavoritosPanel = lazy(() => import('./FavoritosPanel'));
const OutfitsPanel   = lazy(() => import('./OutfitsPanel'));
const FinanPanel     = lazy(() => import('./FinanPanel'));
const RecomendadosPanel = lazy(() => import('./RecomendadosPanel'));
const SuplementosPanel  = lazy(() => import('./SuplementosPanel'));
const PcsPanel          = lazy(() => import('./PcsPanel'));
const CronjobsPage      = lazy(() => import('./CronjobsPage'));
const UsuariosAdminPanel = lazy(() => import('./UsuariosAdminPanel'));
const PriceHistoryPage  = lazy(() => import('./PriceHistoryPage'));

const PAGE_SIZE = 48;
const ESPERA_AGRUPADA_MS = 250;

const GUARDADOS = {
  producto: { coleccion: 'favoritos', campo: 'url' },
  outfit: { coleccion: 'savedOutfits', campo: 'id' },
  pc: { coleccion: 'savedPcs', campo: 'id' },
};

const init = {
  view:         'grid',
  busq:         '',
  sitioFiltro:  '',
  rubroFiltro:  '',
  marca:        [],
  badge:        '',
  segment:      '',
  genero:       '',
  categorias:   [],
  talles:       [],
  gymrat:       false,
  gymSubcats:   {},
  gymSubcatFiltro: null,
  pack:         false,
  subCategoria: [],
  fit:          '',
  estampado:    '',
  deporte:      '',
  escote:       '',
  colorDominante: '',
  precioMin:    undefined,
  precioMax:    undefined,
  orden:        'precio_desc',
  pag:          0,
  agrupar:      false,
  hasMore:      true,
  prods:        [],
  totalProds:   0,
  meta:         {},
  facets:       {},
  catStats:     {},
  detailProd:   null,
  detailOnVer:  null,
  comparar:     [],
  compareOpen:  false,
  favoritos:    [],
  savedOutfits: [],
  savedPcs:     [],
  scrapeStatus: 'IDLE',
  scrapeMsg:    '',
  progreso:     null,
  config:       CONFIG_DEFAULT,
};

function toggleIn(list, v) {
  return list.includes(v) ? list.filter(x => x !== v) : [...list, v];
}

function filterParams(f) {
  const campos = [
    ['q', f.busq, f.busq],
    ['sitio', f.sitioFiltro, f.sitioFiltro],
    ['rubro', f.rubroFiltro, f.rubroFiltro],
    ['marca', f.marca.length > 0, f.marca],
    ['badge', f.badge, f.badge],
    ['segment', f.segment, f.segment],
    ['genero', f.genero, f.genero],
    ['categoria', f.categorias.length > 0, f.categorias],
    ['talle', f.talles.length > 0, f.talles],
    ['gymrat', f.gymrat, true],
    ['pack', f.pack, true],
    ['precioMin', f.precioMin !== undefined, f.precioMin],
    ['precioMax', f.precioMax !== undefined, f.precioMax],
    ['subCategoria', f.subCategoria.length > 0, f.subCategoria],
    ['fit', f.fit, f.fit],
    ['estampado', f.estampado, f.estampado],
    ['deporte', f.deporte, f.deporte],
    ['escote', f.escote, f.escote],
    ['colorDominante', f.colorDominante, f.colorDominante],
  ];
  const params = {};
  for (const [clave, viaja, valor] of campos) {
    if (viaja) params[clave] = valor;
  }
  return params;
}

function aplicarFiltro(state, { payload, agrupar }) {
  if (Object.entries(payload).every(([campo, valor]) => Object.is(state[campo], valor))) return state;
  const subsViejas = 'categorias' in payload && !('subCategoria' in payload);
  return {
    ...state, ...payload, ...(subsViejas && { subCategoria: [] }),
    pag: 0, prods: [], hasMore: true, agrupar: !!agrupar,
  };
}

function reducer(state, action) {
  switch (action.type) {
    case 'SET':          return { ...state, ...action.payload };
    case 'SET_FILTER':   return aplicarFiltro(state, action);
    case 'RESET_FILTERS': return {
      ...state,
      busq:'', sitioFiltro:'', rubroFiltro:'', marca:[], badge:'',
      segment:'', genero:'', categorias:[], talles:[], gymrat:false,
      gymSubcats:{}, gymSubcatFiltro:null, pack:false, subCategoria:[],
      precioMin:undefined, precioMax:undefined,
      fit:'', estampado:'', deporte:'', escote:'', colorDominante:'',
      pag:0, prods:[], hasMore:true, agrupar:false,
    };
    case 'TOGGLE_TALLE': {
      const t = state.talles;
      return { ...state, talles: toggleIn(t, action.v), pag:0, prods:[], hasMore:true, agrupar:true };
    }
    case 'TOGGLE_CAT': {
      const c = state.categorias;
      return { ...state, categorias: toggleIn(c, action.v), subCategoria:[], pag:0, prods:[], hasMore:true, agrupar:true };
    }
    case 'TOGGLE_MARCA': {
      const m = state.marca;
      return { ...state, marca: toggleIn(m, action.v), pag:0, prods:[], hasMore:true, agrupar:true };
    }
    case 'TOGGLE_SUBCAT': {
      const sc = state.subCategoria;
      return { ...state, subCategoria: toggleIn(sc, action.v), pag:0, prods:[], hasMore:true, agrupar:true };
    }
    case 'TOGGLE_COMPARAR': {
      const exists = state.comparar.some(p => p.url === action.prod.url);
      if (exists) return { ...state, comparar: state.comparar.filter(p=>p.url!==action.prod.url) };
      if (state.comparar.length >= 4) return state;
      return { ...state, comparar: [...state.comparar, action.prod] };
    }
    case 'TOGGLE_FAVORITO': {
      const exists = state.favoritos.some(f => f.url === action.prod.url);
      if (exists) return { ...state, favoritos: state.favoritos.filter(f=>f.url!==action.prod.url) };
      return { ...state, favoritos: [{
        url: action.prod.url, sitio: action.prod.sitio, nombre: action.prod.nombre,
        img: action.prod.img, precio: action.prod.precio, precioOrig: action.prod.precioOrig,
        key: action.prod.key, rubro: action.prod.rubro, categoria: action.prod.categoria, ml: action.prod.ml,
        descontinuado: false,
        stock: action.prod.stock, vistoEnStockAt: action.prod.vistoEnStockAt,
      }, ...state.favoritos] };
    }
    case 'SACAR_GUARDADO': {
      const { coleccion, campo } = GUARDADOS[action.tipo];
      return { ...state, [coleccion]: state[coleccion].filter(x => x[campo] !== action.id) };
    }
    case 'DEVOLVER_GUARDADO': {
      const { coleccion, campo } = GUARDADOS[action.tipo];
      const lista = state[coleccion];
      if (lista.some(x => x[campo] === action.item[campo])) return state;
      return { ...state, [coleccion]: lista.toSpliced(action.indice, 0, action.item) };
    }
    case 'SET_FAVORITOS':      return { ...state, favoritos: action.payload || [] };
    case 'SET_SAVED_OUTFITS':  return { ...state, savedOutfits: action.payload || [] };
    case 'ADD_SAVED_OUTFIT':
      return { ...state, savedOutfits: [action.payload, ...state.savedOutfits] };
    case 'RENAME_SAVED_OUTFIT':
      return {
        ...state,
        savedOutfits: state.savedOutfits.map(o =>
          o.id === action.id ? { ...o, nombre: action.nombre } : o),
      };
    case 'SET_SAVED_PCS':     return { ...state, savedPcs: action.payload || [] };
    case 'ADD_SAVED_PC':
      return { ...state, savedPcs: [action.payload, ...state.savedPcs] };
    case 'RENAME_SAVED_PC':
      return {
        ...state,
        savedPcs: state.savedPcs.map(p =>
          p.id === action.id ? { ...p, nombre: action.nombre } : p),
      };
    case 'ADD_FAVORITO':
      return {
        ...state,
        favoritos: state.favoritos.some(f => f.url === action.payload.url)
          ? state.favoritos
          : [action.payload, ...state.favoritos],
      };
    case 'REMOVE_PROD': {
      return {
        ...state,
        prods: state.prods.filter(p => p.url !== action.url),
        totalProds: Math.max(0, state.totalProds - 1),
      };
    }
    case 'APPEND_PRODS': {
      const MAX_PRODS = 300;
      const seenUrls  = new Set(state.prods.map(p => p.url));
      const incoming  = (action.payload.prods || []).filter(p => !seenUrls.has(p.url));
      const newProds  = [...state.prods, ...incoming];
      const capped    = newProds.length > MAX_PRODS ? newProds.slice(-MAX_PRODS) : newProds;
      const total     = action.payload.total ?? state.totalProds;

      const gymSubcats = {};
      capped.filter(p => p.gymrat).forEach(p => {
        const sub = (p.categoria ? p.categoria : 'Ropa') + ' Gym';
        gymSubcats[sub] = (gymSubcats[sub] || 0) + 1;
      });

      return {
        ...state,
        prods:      capped,
        totalProds: total,
        meta:       fusionarMeta(state.meta, action.payload.meta),
        gymSubcats,
        pag:        state.pag + 1,
        hasMore:    newProds.length < total,
      };
    }
    case 'OPEN_DETAIL':   return { ...state, detailProd: action.prod, detailOnVer: action.onVer ?? null };
    case 'CLOSE_DETAIL':  return { ...state, detailProd: null, detailOnVer: null };
    default: return state;
  }
}

function fusionarMeta(previa, nueva) {
  if (!nueva) return previa;
  return { ...nueva, segmentosStats: { ...previa?.segmentosStats, ...nueva.segmentosStats } };
}

function CatalogoRoute() {
  const { S, set, setFilter, dispatch, loadNextPage, cargandoPrimera, gpuTraining, triggerGpuTraining, isAdmin } = useOutletContext();
  const { hidden: filterBarHidden, heroRef } = useStickyFilterBar();

  const visibleProds = S.gymSubcatFiltro
    ? S.prods.filter(p => {
        if (!p.gymrat) return false;
        const sub = (p.categoria ? p.categoria : 'Ropa') + ' Gym';
        return sub === S.gymSubcatFiltro;
      })
    : S.prods;

  const handleOpenDetail = useCallback(
    prod => dispatch({ type: 'OPEN_DETAIL', prod }), [dispatch]);
  const handleToggleComparar = useCallback(
    prod => dispatch({ type: 'TOGGLE_COMPARAR', prod }), [dispatch]);
  const handleToggleFavorito = useCallback(
    prod => dispatch({ type: 'TOGGLE_FAVORITO', prod }), [dispatch]);

  const gpuRunning = !!gpuTraining?.running;

  return (
    <>
      {isAdmin && (
        <div className="gpu-fab">
          <button
            onClick={triggerGpuTraining}
            disabled={gpuRunning}
            className="gpu-fab-btn"
            style={{
              padding:'12px 20px', borderRadius:999,
              border:'1px solid var(--p)',
              background: gpuRunning ? 'var(--s3)' : 'var(--p)',
              color: gpuRunning ? 'var(--t3)' : 'var(--on-accent)',
              fontWeight:800, fontSize:'.82rem',
              cursor: gpuRunning ? 'not-allowed' : 'pointer',
              boxShadow:'0 4px 18px color-mix(in srgb, var(--p) 35%, transparent)',
              transition:'opacity .15s',
            }}
          >
            {gpuRunning ? 'Entrenando...' : 'Construir índice visual'}
          </button>
        </div>
      )}

      <SearchHero
        ref={heroRef}
        busq={S.busq} view={S.view} orden={S.orden} total={S.totalProds}
        onBusq={v => setFilter({ busq:v })}
        onView={v => set({ view:v })}
        onOrden={v => setFilter({ orden:v })}
      />
      <CatalogoFilterBar hidden={filterBarHidden} />
      <ProductGrid
        prods={visibleProds}
        view={S.view}
        meta={S.meta}
        catStats={S.catStats}
        hasMore={S.gymSubcatFiltro ? false : S.hasMore}
        total={S.gymSubcatFiltro ? visibleProds.length : S.totalProds}
        comparar={S.comparar}
        favoritos={S.favoritos}
        onOpenDetail={handleOpenDetail}
        onToggleComparar={handleToggleComparar}
        onToggleFavorito={handleToggleFavorito}
        onLoadMore={loadNextPage}
        cargando={cargandoPrimera}
        vacio={<SinResultados />}
      />
    </>
  );
}

function PicksRoute() {
  const { dispatch } = useOutletContext();
  return <PicksPanel onProductClick={prod => dispatch({ type:'OPEN_DETAIL', prod })}/>;
}

function MarcasRoute() {
  const { S, ...acciones } = useAccionesDeProducto();
  return <MarcasPanel favoritos={S.favoritos} comparar={S.comparar} {...acciones}/>;
}

function HistorialRoute() {
  return <PriceHistoryPage/>;
}

function MercadoRoute() {
  return <MercadoPanel/>;
}

function useAccionesDeProducto() {
  const { S, dispatch } = useOutletContext();
  const onProductClick = useCallback(prod => dispatch({ type: 'OPEN_DETAIL', prod }), [dispatch]);
  const onToggleComparar = useCallback(prod => dispatch({ type: 'TOGGLE_COMPARAR', prod }), [dispatch]);
  const onToggleFavorito = useCallback(prod => dispatch({ type: 'TOGGLE_FAVORITO', prod }), [dispatch]);
  return { S, onProductClick, onToggleComparar, onToggleFavorito };
}

function OportunidadesRoute() {
  const { S, ...acciones } = useAccionesDeProducto();
  return <OportunidadesPanel favoritos={S.favoritos} comparar={S.comparar} {...acciones}/>;
}

function OportunidadesBadgeRoute() {
  const { S, ...acciones } = useAccionesDeProducto();
  return <OportunidadesBadgePage favoritos={S.favoritos} comparar={S.comparar} {...acciones}/>;
}

function FavoritosRoute() {
  const { S, dispatch } = useOutletContext();
  return (
    <FavoritosPanel
      favoritos={S.favoritos}
      onOpenDetail={prod => dispatch({ type:'OPEN_DETAIL', prod })}
      onSacar={({ tipo, id }) => dispatch({ type: 'SACAR_GUARDADO', tipo, id })}
      onDevolver={({ tipo, item, indice }) => dispatch({ type: 'DEVOLVER_GUARDADO', tipo, item, indice })}
      onDeleteFavorito={removeFavorito}
      avisos={<AvisosBajaPrecio />}
      savedOutfits={S.savedOutfits || []}
      savedPcs={S.savedPcs || []}
      onDeleteSavedOutfit={deleteSavedOutfit}
      onRenameSavedOutfit={async (id, nombre) => {
        await renameOutfit(id, nombre);
        dispatch({ type: 'RENAME_SAVED_OUTFIT', id, nombre });
      }}
      onDeleteSavedPc={deleteSavedPc}
      onRenameSavedPc={async (id, nombre) => {
        await renamePc(id, nombre);
        dispatch({ type: 'RENAME_SAVED_PC', id, nombre });
      }}
    />
  );
}

function OutfitsRoute() {
  const { S, dispatch } = useOutletContext();
  return (
    <OutfitsPanel
      favoritos={S.favoritos || []}
      savedOutfits={S.savedOutfits || []}
      onAddFavorito={(item) => {
        Promise.resolve(addFavorito(item)).catch(() => {});
        dispatch({ type: 'ADD_FAVORITO', payload: item });
      }}
      onSaveOutfit={async (payload) => {
        const result = await saveOutfit(payload);
        if (result?.ok) {
          dispatch({ type: 'ADD_SAVED_OUTFIT', payload: {
            id: result.id,
            nombre: result.nombre,
            totalEstimado: result.totalEstimado,
            slots: payload.slots || [],
            suplementos: payload.suplementos || [],
            createdAt: new Date().toISOString(),
          }});
        }
      }}
    />
  );
}

function FinanRoute() {
  return <FinanPanel/>;
}

function RecomendadosRoute() {
  const { S, dispatch } = useOutletContext();
  const handleOpenDetail = useCallback(
    (prod, onVer) => dispatch({ type: 'OPEN_DETAIL', prod, onVer }), [dispatch]);
  const handleToggleComparar = useCallback(
    prod => dispatch({ type: 'TOGGLE_COMPARAR', prod }), [dispatch]);
  const handleToggleFavorito = useCallback(
    prod => dispatch({ type: 'TOGGLE_FAVORITO', prod }), [dispatch]);
  return (
    <RecomendadosPanel
      catStats={S.catStats}
      favoritos={S.favoritos}
      comparar={S.comparar}
      onOpenDetail={handleOpenDetail}
      onToggleComparar={handleToggleComparar}
      onToggleFavorito={handleToggleFavorito}
    />
  );
}

function SuplementosRoute() {
  return <SuplementosPanel/>;
}
function PcsRoute() {
  const { dispatch } = useOutletContext();
  return (
    <PcsPanel
      onSavePc={async (payload) => {
        const result = await savePc(payload);
        if (result?.ok) {
          dispatch({ type: 'ADD_SAVED_PC', payload: {
            id: result.id,
            nombre: result.nombre,
            presupuesto: payload.presupuesto,
            conGpu: payload.conGpu,
            gama: payload.gama ?? null,
            picks: payload.picks || [],
            totalEstimado: result.totalEstimado,
            createdAt: new Date().toISOString(),
          }});
        }
        return Boolean(result?.ok);
      }}
    />
  );
}

function CronjobsRoute() {
  return <CronjobsPage/>;
}

function UsuariosAdminRoute() {
  return <UsuariosAdminPanel/>;
}

export {
  reducer as appLayoutReducer,
  CatalogoRoute as CatalogoPanelRoute, PicksRoute as PicksPanelRoute,
  MarcasRoute as MarcasPanelRoute,
  RecomendadosRoute as RecomendadosPanelRoute,
  MercadoRoute as MercadoPanelRoute,
  HistorialRoute as HistorialPanelRoute,
  OportunidadesRoute as OportunidadesPanelRoute,
  OportunidadesBadgeRoute as OportunidadesBadgePanelRoute,
  FavoritosRoute as FavoritosPanelRoute,
  OutfitsRoute as OutfitsPanelRoute, FinanRoute as FinanPanelRoute,
  SuplementosRoute as SuplementosPanelRoute,
  PcsRoute as PcsPanelRoute,
  CronjobsRoute as CronjobsPanelRoute,
  UsuariosAdminRoute as UsuariosAdminPanelRoute,
};

export default function AppLayout() {
  const { isAdmin } = useAuth();
  const interrumpida = useInterruptedRun(isAdmin);
  const ultimaCorridaFallida = useFailedLastRun(isAdmin);
  const [S, dispatch] = useReducer(reducer, init);
  const set      = payload => dispatch({ type:'SET', payload });
  const setFilter = payload => dispatch({ type:'SET_FILTER', payload });
  const loadingRef = useRef(false);
  const loadSeqRef = useRef(0);
  const pedidoRef = useRef(null);
  const agendar = useEsperaAgrupada(ESPERA_AGRUPADA_MS);
  const [cargandoPrimera, setCargandoPrimera] = useState(true);
  const navigate = useNavigate();
  const location = useLocation();
  const topbarRef = useRef(null);
  const tabbarRef  = useRef(null);
  const headerRef  = useRef(null);

  const [gpuTraining, setGpuTraining] = useState(null);
  const gpuWatching = useRef(false);

  const [statusForBanner, setStatusForBanner] = useState();
  const [mlEstado, setMlEstado] = useState();
  const liveScrape = useScrapeStatus();
  const liveMl = useMlStatus();
  const mlBanner = (statusForBanner !== undefined && mlEstado !== undefined)
    ? { st: liveScrape ?? statusForBanner, ml: liveMl.estado ?? mlEstado }
    : null;

  useStreamEvent('training', ts => {
    if (!gpuWatching.current) return;
    if (ts.running) {
      setGpuTraining(prev => ({
        ...prev, running:true, phase:ts.phase, pct:ts.pct,
        msg:ts.msg, startedAt:ts.startedAt, error:null, success:false,
      }));
      return;
    }
    gpuWatching.current = false;
    if (ts.phase === 'error') {
      setGpuTraining(prev => ({
        ...prev, running:false, phase:ts.phase,
        msg: ts.msg, error: ts.msg || 'Error desconocido', success:false,
      }));
    } else {
      setGpuTraining(prev => ({
        ...prev, running:false, phase:ts.phase, msg: ts.msg,
        error:null, success:true,
      }));
    }
  });

  const triggerGpuTraining = useCallback(async () => {
    if (gpuTraining?.running) return;
    setGpuTraining({ running:true, phase:'renormalizando', pct:0, msg:'Actualizando categorías y marcas con las reglas más recientes...', startedAt:new Date().toISOString(), error:null, success:false });
    try {
      const renormalizado = await renormalizarCatalogo();
      if (!renormalizado) {
        setGpuTraining(prev => ({ ...prev, running:false, error:'No se pudo actualizar las categorías (hay un scraping o un pipeline ML en curso, o la escritura falló). Reintentá en un momento.' }));
        return;
      }
      setGpuTraining(prev => ({ ...prev, phase:'starting', msg:'' }));
      gpuWatching.current = true;
      const started = await startMlTraining(true, 8);
      if (!started) {
        gpuWatching.current = false;
        setGpuTraining(prev => ({ ...prev, running:false, error:'No se pudo iniciar el entrenamiento (el backend rechazó la solicitud).' }));
        return;
      }
    } catch {
      gpuWatching.current = false;
      setGpuTraining(prev => ({ ...prev, running:false, error:'No se pudo iniciar el entrenamiento (error de red).' }));
    }
  }, [gpuTraining]);

  const closeGpuOverlay = useCallback(() => {
    gpuWatching.current = false;
    setGpuTraining(null);
  }, []);

  useEffect(() => {
    if (gpuTraining?.success) {
      const t = setTimeout(() => setGpuTraining(null), 2500);
      return () => clearTimeout(t);
    }
  }, [gpuTraining?.success]);

  useLayoutEffect(() => {
    const topbarNode = topbarRef.current;
    const tabbarNode = tabbarRef.current;
    const headerNode = headerRef.current;
    if (!topbarNode || !tabbarNode || !headerNode) return;
    const update = () => {
      document.documentElement.style.setProperty('--topbar-h', topbarNode.offsetHeight + 'px');
      document.documentElement.style.setProperty('--tabbar-h', tabbarNode.offsetHeight + 'px');
      document.documentElement.style.setProperty('--sticky-offset', headerNode.offsetHeight + 'px');
    };
    const ro = new ResizeObserver(update);
    ro.observe(headerNode);
    ro.observe(topbarNode);
    ro.observe(tabbarNode);
    update();
    return () => ro.disconnect();
  }, []);

  useEffect(() => {
    const val = S.comparar.length > 0 ? '64px' : '0px';
    document.documentElement.style.setProperty('--compare-bar-h', val);
  }, [S.comparar.length]);

  const loadSavedOutfits = useCallback(async () => {
    const data = await fetchSavedOutfits();
    dispatch({ type: 'SET_SAVED_OUTFITS', payload: data || [] });
  }, []);

  const loadSavedPcs = useCallback(async () => {
    const data = await fetchSavedPcs();
    dispatch({ type: 'SET_SAVED_PCS', payload: data || [] });
  }, []);

  useEffect(() => {
    loadSavedOutfits();
    loadSavedPcs();
    const hasHandedStatus = location.state != null && 'status' in location.state;
    if (hasHandedStatus) {
      navigate(location.pathname + location.search + location.hash, { replace: true, state: null });
    }
    const statusPromise = hasHandedStatus ? Promise.resolve(location.state.status) : readStatus();
    void statusPromise.then(st => {
      setStatusForBanner(st ?? null);
      if (st?.tieneData) {
        set({ scrapeStatus:st.status, scrapeMsg:st.mensaje });
        loadFacets();
        loadFavoritos();
      }
    });
    fetchMlEstado().then(e => {
      setMlEstado(e ?? null);
      if (e?.training?.running) {
        const ts = e.training;
        setGpuTraining({ running:true, phase:ts.phase, pct:ts.pct, msg:ts.msg, startedAt:ts.startedAt, error:null, success:false });
        gpuWatching.current = true;
      }
    }).catch(() => setMlEstado(null));
  }, []);

  const loadFacets = useCallback(async () => {
    const f = await fetchFacets();
    if (f) set({ facets: f });
  }, []);

  const loadFavoritos = useCallback(async () => {
    const f = await fetchFavoritos();
    dispatch({ type:'SET_FAVORITOS', payload: f || [] });
  }, []);

  useLayoutEffect(() => {
    if (S.pag !== 0) return;
    pedidoRef.current?.abort();
    loadSeqRef.current += 1;
    loadingRef.current = true;
    setCargandoPrimera(true);
    agendar(loadFirstPage, S.agrupar);
  }, [S.busq, S.sitioFiltro, S.rubroFiltro, S.marca, S.badge,
      S.segment, S.genero, S.categorias, S.talles, S.gymrat, S.pack,
      S.precioMin, S.precioMax, S.orden, S.subCategoria,
      S.fit, S.estampado, S.deporte, S.escote, S.colorDominante]);

  const prevScrapeStatusRef = useRef();
  const tendenciasSeqRef = useRef(0);
  useEffect(() => () => { tendenciasSeqRef.current = -1; }, []);
  useEffect(() => {
    const prev = prevScrapeStatusRef.current;
    prevScrapeStatusRef.current = S.scrapeStatus;
    const justFinished = prev === 'RUNNING' && (S.scrapeStatus === 'DONE' || S.scrapeStatus === 'ERROR');
    if (prev !== undefined && !justFinished) return;
    const seq = ++tendenciasSeqRef.current;
    void (async () => {
      const { state, data } = await fetchTendencias();
      if (seq === tendenciasSeqRef.current && state === 'ok' && data?.distribucionCategorias) {
        dispatch({ type: 'SET', payload: { catStats: data.distribucionCategorias } });
      }
    })();
  }, [S.scrapeStatus]);

  useEffect(() => {
    if (!liveScrape) return;
    set({ scrapeStatus: liveScrape.status, scrapeMsg: liveScrape.mensaje, progreso: liveScrape.progreso });
  }, [liveScrape?.status, liveScrape?.mensaje, liveScrape?.progreso]);

  const buildParams = useCallback((page) => ({
    page, size: PAGE_SIZE, orden: S.orden,
    ...filterParams({
      busq: S.busq, sitioFiltro: S.sitioFiltro, rubroFiltro: S.rubroFiltro,
      marca: S.marca, badge: S.badge, segment: S.segment, genero: S.genero,
      categorias: S.categorias, talles: S.talles, gymrat: S.gymrat, pack: S.pack,
      precioMin: S.precioMin, precioMax: S.precioMax, subCategoria: S.subCategoria,
      fit: S.fit, estampado: S.estampado, deporte: S.deporte, escote: S.escote, colorDominante: S.colorDominante,
    }),
  }), [S.busq, S.sitioFiltro, S.rubroFiltro, S.marca, S.badge, S.segment,
       S.genero, S.categorias, S.talles, S.gymrat, S.pack,
       S.precioMin, S.precioMax, S.orden, S.subCategoria,
       S.fit, S.estampado, S.deporte, S.escote, S.colorDominante]);

  const loadPage = useCallback(async (page) => {
    const seq = ++loadSeqRef.current;
    const pedido = new AbortController();
    pedidoRef.current = pedido;
    loadingRef.current = true;
    setCargandoPrimera(page === 0);
    try {
      const data = await fetchData(buildParams(page), { signal: pedido.signal });
      if (seq !== loadSeqRef.current || !data) return;
      dispatch({ type:'APPEND_PRODS', payload:{
        prods: data.productos||[], total: data.meta?.total||0, meta: data.meta||{}
      }});
    } catch (error) {
      if (!pedido.signal.aborted) throw error;
    } finally {
      if (seq === loadSeqRef.current) {
        loadingRef.current = false;
        setCargandoPrimera(false);
      }
    }
  }, [buildParams]);

  const loadFirstPage = useCallback(() => loadPage(0), [loadPage]);

  const loadNextPage = useCallback(async () => {
    if (loadingRef.current || !S.hasMore || S.pag === 0) return;
    await loadPage(S.pag);
  }, [loadPage, S.pag, S.hasMore]);

  const cerrarDetalle = useCallback(() => dispatch({ type: 'CLOSE_DETAIL' }), []);
  const detalleAbierto = useMemo(
    () => (S.detailProd ? { prod: S.detailProd, onVer: S.detailOnVer } : null),
    [S.detailProd, S.detailOnVer],
  );
  const detalle = useSalidaDiferida(detalleAbierto);

  const handleDeleteProducto = useCallback(async prod => {
    const ok = await deleteProducto(prod.url);
    if (!ok) return;
    dispatch({ type: 'REMOVE_PROD', url: prod.url });
    dispatch({ type: 'CLOSE_DETAIL' });
  }, []);

  const handlePanelFavorito = useCallback((prod, yaFavorito) => {
    const guardado = yaFavorito
      ? removeFavorito(prod.url)
      : addFavorito({ url: prod.url, sitio: prod.sitio, nombre: prod.nombre });
    Promise.resolve(guardado).catch(() => {});
    dispatch({ type: 'TOGGLE_FAVORITO', prod });
  }, []);

  const onReScrape = useCallback(() => {
    set({ scrapeStatus:'IDLE' });
    navigate('/splash');
  }, [navigate]);

  return (
    <div className="app-shell">
      <header className="app-header" ref={headerRef}>
        <div ref={topbarRef}>
        <Topbar
          meta={S.meta}
          facets={S.facets}
          rubroFiltro={S.rubroFiltro}
          onRubroChange={v => setFilter({ rubroFiltro:v, sitioFiltro:'' })}
          onReScrape={onReScrape}
          canScrape={isAdmin}
          mlBanner={mlBanner}
          menu={<NavDrawer className="shrink-0 md:hidden" />}
        />
        </div>
        <PrimaryNav ref={tabbarRef} />
      </header>
      <div className="layout">
        <div className="content">

          <InterruptedRunBanner
            run={interrumpida.run}
            busy={interrumpida.busy}
            error={interrumpida.error}
            onDismiss={interrumpida.dismiss}
            onRetomar={async () => { if (await interrumpida.retomar()) navigate('/splash'); }}
          />
          <FailedLastRunBanner
            run={ultimaCorridaFallida.run}
            busy={ultimaCorridaFallida.busy}
            error={ultimaCorridaFallida.error}
            onDismiss={ultimaCorridaFallida.dismiss}
            onRetry={async () => { if (await ultimaCorridaFallida.reintentar()) navigate('/splash'); }}
          />

          <Suspense fallback={<RouteFallback/>}>
            <Outlet context={{
              S, set, setFilter, dispatch, loadNextPage, cargandoPrimera,
              loadFavoritos,
              gpuTraining, triggerGpuTraining,
              isAdmin,
            }}/>
          </Suspense>
        </div>
      </div>

      {detalle.valor && (
        <Suspense fallback={null}>
          <DetailPanel key={detalle.aperturas} product={detalle.valor.prod} catStats={S.catStats}
                       cerrando={detalle.saliendo}
                       onClose={cerrarDetalle}
                       onCerrado={detalle.terminar}
                       isFavorito={S.favoritos.some(f => f.url === detalle.valor.prod.url)}
                       isInComparar={S.comparar.some(c => c.url === detalle.valor.prod.url)}
                       compararLleno={S.comparar.length >= 4}
                       onToggleFavorito={prod => handlePanelFavorito(prod, S.favoritos.some(f => f.url === prod.url))}
                       onToggleComparar={prod => dispatch({ type:'TOGGLE_COMPARAR', prod })}
                       onVer={detalle.valor.onVer ?? undefined}
                       onDelete={isAdmin ? handleDeleteProducto : undefined}/>
        </Suspense>
      )}
      {S.comparar.length > 0 && (
        <CompareBar items={S.comparar}
          onRemove={prod => dispatch({ type:'TOGGLE_COMPARAR', prod })}
          onClear={() => set({ comparar:[] })}
          onCompare={() => set({ compareOpen:true })}/>
      )}
      {S.compareOpen && (
        <CompareModal items={S.comparar} onClose={() => set({ compareOpen:false })}/>
      )}

      {gpuTraining && (
        <Suspense fallback={null}>
          <GpuTrainingOverlay training={gpuTraining} onClose={closeGpuOverlay}/>
        </Suspense>
      )}

      {isAdmin && (
        <Suspense fallback={null}>
          <AgentChatPanel />
        </Suspense>
      )}
    </div>
  );
}
