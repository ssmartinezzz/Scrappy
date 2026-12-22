import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { fetchMejores } from '../api';
import CategoryPicksView from './CategoryPicksView';
import Aviso from './marcas/Aviso';
import VistaRubro from './picks/VistaRubro';
import VistaRubros from './picks/VistaRubros';
import Volver from './picks/Volver';
import { useBusquedaUrl } from '../hooks/useBusquedaUrl';
import { RUBROS, rubroLabel } from '../lib/rubros';
import { subChipsDe, chipPorSlug } from '../lib/subcategorias';
import { canonicalFromSlug, slugify } from '../lib/cat';
import { ORDENES_DE_PICKS } from '../lib/picks';

const RUBROS_ENTRADA = RUBROS.filter(r => r.key);

const GYMRAT = 'gymrat';
const GYMRAT_ENTRADA = { key: GYMRAT, label: 'Gymrat' };
const ENTRADAS = [...RUBROS_ENTRADA, GYMRAT_ENTRADA];
const CHIPS = [...RUBROS, GYMRAT_ENTRADA];

const GENEROS = [{ key: 'hombre', label: 'Hombre' }, { key: 'mujer', label: 'Mujer' }];

const claveCache = (rubro, genero) => (rubro === GYMRAT && genero ? `${GYMRAT}:${genero}` : rubro);

const TODOS = 'todos';
const RUBRO_KEYS_ENTRADA = new Set(RUBROS_ENTRADA.map(r => r.key));
const RUBROS_RENOMBRADOS = { perfumeria: 'belleza' };

function leerRuta(resto) {
  const [primero, segundo, tercero, cuarto] = (resto || '').split('/').filter(Boolean);
  if (!primero) return { rubro: null };
  if (RUBROS_RENOMBRADOS[primero]) {
    return { rubro: undefined, renombrado: ['/picks', RUBROS_RENOMBRADOS[primero], segundo, tercero].filter(Boolean).join('/') };
  }
  if (primero === TODOS) return { rubro: '', catSlug: segundo, subSlug: tercero, capSlug: cuarto };
  if (primero === GYMRAT) {
    if (GENEROS.some(g => g.key === segundo)) return { rubro: GYMRAT, genero: segundo, catSlug: tercero };
    return { rubro: GYMRAT, catSlug: segundo };
  }
  if (RUBRO_KEYS_ENTRADA.has(primero)) return { rubro: primero, catSlug: segundo, subSlug: tercero, capSlug: cuarto };
  return { rubro: undefined, legado: primero };
}

function rutaDe(rubro, genero, categoria, sub, capacidad, deporte) {
  const partes = ['/picks', rubro === '' ? TODOS : rubro];
  if (rubro === GYMRAT && (genero || categoria)) partes.push(genero || GENEROS[0].key);
  if (categoria) partes.push(slugify(categoria));
  if (categoria && sub && rubro !== GYMRAT) partes.push(slugify(sub));
  if (categoria && sub && capacidad && rubro !== GYMRAT) partes.push(capacidad);
  const ruta = partes.join('/');
  return categoria && deporte ? `${ruta}?deporte=${encodeURIComponent(deporte)}` : ruta;
}

const cargarPicks = (key, genero) => {
  if (key !== GYMRAT) return fetchMejores(key);
  return fetchMejores('', genero ? { gymrat: true, genero } : { gymrat: true });
};

function usePicksPorRubro(clave, rubro, genero) {
  const [byRubro, setByRubro] = useState({});
  const [resumenListo, setResumenListo] = useState(false);
  const pedidos = useRef(new Set());

  useEffect(() => {
    let cancelled = false;
    Promise.all(ENTRADAS.map(r =>
      cargarPicks(r.key).then(d => [r.key, Array.isArray(d) ? d : []])
    )).then(pares => {
      if (cancelled) return;
      setByRubro(prev => ({ ...Object.fromEntries(pares), ...prev }));
      setResumenListo(true);
    }).catch(() => {
    });
    return () => { cancelled = true; };
  }, []);

  useEffect(() => {
    if (clave === null || byRubro[clave] || pedidos.current.has(clave)) return;
    pedidos.current.add(clave);
    cargarPicks(rubro, rubro === GYMRAT ? genero : '').then(d => {
      setByRubro(prev => ({ ...prev, [clave]: Array.isArray(d) ? d : [] }));
    }).catch(() => {
    }).finally(() => pedidos.current.delete(clave));
  }, [clave, rubro, genero, byRubro]);

  return { byRubro, resumenListo };
}

function useRedireccionLegado(legado, resumenListo, byRubro) {
  const navigate = useNavigate();
  const destino = useMemo(() => {
    if (!legado || !resumenListo) return null;
    const rubroDueno = RUBROS_ENTRADA.find(r => canonicalFromSlug(legado, byRubro[r.key]));
    return rubroDueno ? rutaDe(rubroDueno.key, '', canonicalFromSlug(legado, byRubro[rubroDueno.key]).categoria) : null;
  }, [legado, resumenListo, byRubro]);
  useEffect(() => {
    if (destino) navigate(destino, { replace: true });
  }, [destino, navigate]);
  return destino;
}

function tituloDe(rubro) {
  if (rubro === GYMRAT) return GYMRAT_ENTRADA.label;
  return rubro === '' ? 'Todos los rubros' : rubroLabel(rubro);
}

const pickFiltersDe = (rubro, genero) => (rubro === GYMRAT
  ? { rubro: '', gymrat: true, genero }
  : { rubro: rubro || '', gymrat: false, genero: '' });

function DetalleCategoria({ cat, buscando, rubro, genero, subSlug, capSlug, deporte, onNavegar, destino, onBack, onProductClick }) {
  const subChips = cat && rubro !== GYMRAT ? subChipsDe(cat) : undefined;
  const chip = subSlug ? chipPorSlug(subChips, subSlug) : undefined;
  const subHuerfano = Boolean(cat && subSlug && !chip);
  const subValor = chip ? (chip.value ?? chip) : '';
  const onSubChange = useCallback((valor, opts) => onNavegar(valor, '', opts), [onNavegar]);
  const onCapacidadChange = useCallback((valor, opts) => onNavegar(subValor, valor, opts), [onNavegar, subValor]);
  const deportes = cat?.deportes;
  const deporteHuerfano = Boolean(cat && deporte && !(deportes || []).some(d => d.valor === deporte));
  const deporteValor = deporte && !deporteHuerfano ? deporte : '';
  const onDeporteChange = useCallback((valor, opts) => onNavegar(subValor, '', opts, valor), [onNavegar, subValor]);
  useEffect(() => {
    if (subHuerfano) onSubChange('', { replace: true });
  }, [subHuerfano, onSubChange]);
  useEffect(() => {
    if (deporteHuerfano) onDeporteChange('', { replace: true });
  }, [deporteHuerfano, onDeporteChange]);
  if (cat) return (
    <div className="picks-scroll picks-scroll--detalle">
      <CategoryPicksView cat={cat} onBack={onBack} destino={destino}
                          onProductClick={onProductClick}
                          subChips={subChips}
                          sub={subValor}
                          onSubChange={onSubChange}
                          capacidad={subValor ? (capSlug || '') : ''}
                          onCapacidadChange={onCapacidadChange}
                          deportes={deportes}
                          deporte={deporteValor}
                          onDeporteChange={onDeporteChange}
                          pickFilters={pickFiltersDe(rubro, genero)}/>
    </div>
  );
  return (
    <div className="picks-scroll">
      <div className="pic">
        <Volver destino={destino} onVolver={onBack} />
        {buscando
          ? <p className="mar-sub" role="status">Cargando…</p>
          : <Aviso titulo="No encontramos esta categoría" texto="Puede que ya no exista o que el enlace esté desactualizado." />}
      </div>
    </div>
  );
}

function useVuelta(vista, clave) {
  const raizRef = useRef(null);
  const previa = useRef(vista);
  const guardado = useRef({ clave: null, top: 0, busqueda: '' });

  useLayoutEffect(() => {
    const anterior = previa.current;
    previa.current = vista;
    if (anterior === vista) return;
    const raiz = raizRef.current;
    const scroll = raiz.querySelector('.picks-scroll');
    scroll.scrollTop = vista === `grilla:${guardado.current.clave}` ? guardado.current.top : 0;
    if (anterior.startsWith('grilla:') && vista.startsWith('grilla:')) return;
    raiz.querySelector('h1')?.focus({ preventScroll: true });
  }, [vista]);

  const guardar = useCallback(busqueda => {
    guardado.current = { clave, top: raizRef.current.querySelector('.picks-scroll').scrollTop, busqueda };
  }, [clave]);
  const busquedaDe = useCallback(() => (guardado.current.clave === clave ? guardado.current.busqueda : ''), [clave]);

  return { raizRef, guardar, busquedaDe };
}

function vistaDe(rubro, clave, catSlug) {
  if (rubro === null) return 'rubros';
  return catSlug || rubro === undefined ? 'detalle' : `grilla:${clave}`;
}

export default function PicksPanel({ onProductClick }) {
  const { '*': resto } = useParams();
  const navigate = useNavigate();
  const { state } = useLocation();
  const [params, setParams] = useSearchParams();
  const deporte = params.get('deporte') || '';
  const q = params.get('q') ?? '';
  const pedido = params.get('orden');
  const orden = ORDENES_DE_PICKS.some(o => o.v === pedido) ? pedido : ORDENES_DE_PICKS[0].v;
  const { rubro, genero: generoRuta, catSlug, subSlug, capSlug, legado, renombrado } = leerRuta(resto);
  const genero = generoRuta || GENEROS[0].key;

  const clave = rubro == null ? null : claveCache(rubro, genero);
  const { byRubro, resumenListo } = usePicksPorRubro(clave, rubro, genero);
  const destinoLegado = useRedireccionLegado(legado, resumenListo, byRubro);
  useEffect(() => {
    if (renombrado) navigate(renombrado, { replace: true });
  }, [renombrado, navigate]);

  const cambiar = useCallback((nombre, valor, omitir) => {
    setParams(previo => {
      const siguiente = new URLSearchParams(previo);
      if (valor === omitir) siguiente.delete(nombre);
      else siguiente.set(nombre, valor);
      return siguiente;
    }, { replace: true, state });
  }, [setParams, state]);
  const busqueda = useBusquedaUrl(q, !catSlug && rubro !== undefined, cambiar);
  const { olvidar, texto } = busqueda;
  const posicionRubros = useRef(0);
  const { raizRef, guardar, busquedaDe } = useVuelta(vistaDe(rubro, clave, catSlug), clave);

  const irARubro = useCallback((key, gen) => {
    olvidar();
    const conOrden = orden === ORDENES_DE_PICKS[0].v ? '' : `?orden=${orden}`;
    navigate(rutaDe(key, gen) + conOrden);
  }, [olvidar, navigate, orden]);

  const abrirCategoria = useCallback((key, categoria, sub) => {
    const siguiente = new URLSearchParams(params);
    if (texto.trim()) siguiente.set('q', texto);
    else siguiente.delete('q');
    guardar(siguiente.size > 0 ? `?${siguiente}` : '');
    olvidar();
    navigate(rutaDe(key, key === GYMRAT ? generoRuta : '', categoria, sub));
  }, [params, texto, guardar, olvidar, navigate, generoRuta]);

  const cats = clave === null ? [] : byRubro[clave];

  function contenido() {
    if (rubro === undefined) return (
      <DetalleCategoria buscando={!resumenListo || Boolean(destinoLegado)} destino="Rubros"
                        onBack={() => navigate('/picks')} onProductClick={onProductClick}/>
    );
    if (catSlug) {
      const catActual = canonicalFromSlug(catSlug, cats);
      return (
        <DetalleCategoria cat={catActual} buscando={!cats} rubro={rubro} genero={genero}
                          subSlug={rubro === GYMRAT ? undefined : subSlug}
                          capSlug={rubro === GYMRAT ? undefined : capSlug}
                          deporte={deporte}
                          onNavegar={(sub, cap, opts, dep = deporte) => navigate(rutaDe(rubro, generoRuta, catActual?.categoria, sub, cap, dep), opts)}
                          destino={tituloDe(rubro)}
                          onBack={() => navigate(rutaDe(rubro, generoRuta) + busquedaDe())} onProductClick={onProductClick}/>
      );
    }
    if (rubro === null) return (
      <div className="picks-scroll">
        <VistaRubros entradas={ENTRADAS} rubros={RUBROS_ENTRADA} byRubro={byRubro} cargando={!resumenListo}
          busqueda={busqueda} posicion={posicionRubros} onRubro={irARubro} onAbrir={abrirCategoria} />
      </div>
    );
    return (
      <div className="picks-scroll">
        <VistaRubro clave={clave} rubro={rubro} titulo={tituloDe(rubro)} cats={cats} byRubro={byRubro}
          entradas={RUBROS_ENTRADA} chips={CHIPS}
          generos={rubro === GYMRAT ? GENEROS : undefined} genero={genero}
          orden={orden} busqueda={busqueda}
          onVolver={() => navigate('/picks')}
          onRubro={irARubro}
          onGenero={g => irARubro(GYMRAT, g)}
          onOrden={v => cambiar('orden', v, ORDENES_DE_PICKS[0].v)}
          onAbrir={(categoria, sub, key = rubro) => abrirCategoria(key, categoria, sub)} />
      </div>
    );
  }

  return <div className="picks-panel" ref={raizRef}>{contenido()}</div>;
}
