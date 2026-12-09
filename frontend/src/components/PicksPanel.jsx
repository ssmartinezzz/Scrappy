import { useEffect, useState, useCallback, useRef, useMemo } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import { fetchMejores, fmt } from '../api';
import { SEMANTIC } from '../lib/colors';
import { CategoryCard } from './ui/category-card';
import { RubroCard } from './ui/rubro-card';
import CategoryPicksView, { tagline } from './CategoryPicksView';
import CategoryPicksCarousel from './CategoryPicksCarousel';
import { RUBROS, rubroLabel } from '../lib/rubros';
import { subChipsDe, chipPorSlug } from '../lib/subcategorias';
import { canonicalFromSlug, slugify } from '../lib/cat';


const INITIAL_BATCH = 9;
const BATCH_STEP     = 9;

const RUBRO_THEME = {
  indumentaria: '14 62% 47%',
  tecnologia:   '222 40% 30%',
  suplementos:  '147 46% 33%',
  oficina:      '36 60% 30%',
  construccion: '20 18% 38%',
  hogar:        '340 35% 42%',
  deporte:      '203 62% 34%',
  juguetes:     '45 78% 38%',
  libros:       '262 38% 40%',
  belleza:      '322 38% 42%',
  electrodomesticos: '178 46% 30%',
  celulares:    '95 45% 34%',
  gymrat:       '0 68% 38%',
};
const RUBROS_ENTRADA = RUBROS.filter(r => r.key);

const GYMRAT = 'gymrat';
const GYMRAT_ENTRADA = { key: GYMRAT, icon: '🏋', label: 'Gymrat' };
const ENTRADAS = [...RUBROS_ENTRADA, GYMRAT_ENTRADA];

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

function CategoryBanner({ cat, onClick }) {
  const pick1 = cat.picks?.[0];
  const img   = cat.imgCat || pick1?.img || '';

  return (
    <CategoryCard
      imageUrl={img}
      title={cat.categoria}
      subtitle={tagline(cat.categoria, pick1, cat.mediana)}
      count={cat.count || 0}
      onClick={() => onClick(cat)}
    >
      {pick1 && (
        <p className="mt-2 font-mono text-sm font-extrabold" style={{ color: SEMANTIC.positive }}>
          desde ${fmt(pick1.precio)}
          {pick1.esPack && (
            <span className="card-price-unit"> · ${fmt(pick1.precioUnitario)} c/u · x{pick1.cantidadUnidades}</span>
          )}
        </p>
      )}
    </CategoryCard>
  );
}

function CategorySearchBar({ value, onChange }) {
  return (
    <input
      className="picks-search"
      value={value}
      onChange={e => onChange(e.target.value)}
      placeholder="Buscar categoría..."
      aria-label="Buscar categoría"
    />
  );
}

function resumenRubro(cats) {
  const lista = cats || [];
  const conImagen = lista.find(c => c.imgCat || c.picks?.[0]?.img);
  return {
    img: conImagen ? (conImagen.imgCat || conImagen.picks[0].img) : '',
    categorias: lista.length,
    productos: lista.reduce((acc, c) => acc + (c.count || 0), 0),
  };
}

function RubroCarousel({ byRubro, cargando, onSelect }) {
  return (
    <div className="picks-immersive">
      <div className="picks-header">
        <div className="picks-title">Picks</div>
        <div className="picks-subtitle">Elegí un rubro, o Gymrat para todo lo de gym</div>
      </div>

      <div className="picks-main">
        <CategoryPicksCarousel
          title="Rubros"
          subtitle={cargando ? 'Cargando…' : undefined}
          items={ENTRADAS}
          className="picks-rubro-carousel"
          renderItem={r => {
            const { img, categorias, productos } = resumenRubro(byRubro[r.key]);
            let picksStats = `${categorias} categorías · ${productos.toLocaleString('es-AR')} productos`;
            if (!categorias) picksStats = cargando ? 'Cargando…' : 'Sin picks todavía';
            return (
              <RubroCard
                imageUrl={img}
                icon={r.icon}
                title={r.label}
                themeColor={RUBRO_THEME[r.key]}
                stats={picksStats}
                onClick={() => onSelect(r.key)}
              />
            );
          }}
        />
      </div>
    </div>
  );
}

function PicksGallery({ cats, busq, onSelectCat, subtitulo = 'Un producto por categoría' }) {
  const [visibleCount, setVisibleCount] = useState(INITIAL_BATCH);
  const sentinelRef = useRef(null);

  const filtered = useMemo(() => (
    (busq
      ? cats.filter(c => c.categoria.toLowerCase().includes(busq.toLowerCase()))
      : [...cats]
    ).sort((a, b) => a.categoria.localeCompare(b.categoria, 'es', { sensitivity: 'base' }))
  ), [cats, busq]);

  useEffect(() => {
    setVisibleCount(INITIAL_BATCH);
  }, [filtered]);

  const visible = filtered.slice(0, visibleCount);

  useEffect(() => {
    if (visibleCount >= filtered.length) return;
    const el = sentinelRef.current;
    if (!el) return;

    const observer = new IntersectionObserver(
      entries => {
        if (entries[0].isIntersecting) {
          setVisibleCount(v => Math.min(v + BATCH_STEP, filtered.length));
        }
      },
      { rootMargin: '600px', threshold: 0 }
    );
    observer.observe(el);
    return () => observer.disconnect();
  }, [visibleCount, filtered.length]);

  return (
    <div className="picks-immersive">
      <div className="picks-header">
        <div className="picks-title">Picks</div>
        <div className="picks-subtitle">{subtitulo}</div>
      </div>

      <div className="picks-main">
        {filtered.length === 0 && proximos.length === 0 ? (
          <div className="picks-empty">
            Sin resultados para "{busq}". Probá otra búsqueda.
          </div>
        ) : (
          <>
            <div className="picks-grid">
              {visible.map(cat => (
                <CategoryBanner key={cat.categoria} cat={cat} onClick={onSelectCat} />
              ))}
            </div>
            {visibleCount < filtered.length && (
              <div ref={sentinelRef} className="picks-sentinel" />
            )}
          </>
        )}
      </div>
    </div>
  );
}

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

function migasDe(rubro, generoRuta, navigate) {
  const migas = [{ label: 'Picks', onClick: () => navigate('/picks') }];
  if (rubro === GYMRAT) {
    migas.push({ label: GYMRAT_ENTRADA.label, onClick: () => navigate(rutaDe(GYMRAT)) });
    if (generoRuta) migas.push({
      label: GENEROS.find(g => g.key === generoRuta)?.label ?? generoRuta,
      onClick: () => navigate(rutaDe(GYMRAT, generoRuta)),
    });
  } else {
    migas.push({ label: rubro === '' ? 'Todos' : rubroLabel(rubro), onClick: () => navigate(rutaDe(rubro)) });
  }
  return migas;
}

const pickFiltersDe = (rubro, genero) => (rubro === GYMRAT
  ? { rubro: '', gymrat: true, genero }
  : { rubro: rubro || '', gymrat: false, genero: '' });

function DetalleCategoria({ cat, buscando, rubro, genero, subSlug, capSlug, deporte, onNavegar, migas, onBack, onProductClick }) {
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
      <CategoryPicksView cat={cat} onBack={onBack} migas={migas}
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
  if (buscando) return (
    <div className="picks-scroll">
      <div className="picks-state-msg">Cargando…</div>
    </div>
  );
  return (
    <div className="picks-scroll">
      <div className="picks-catdetail">
        <button onClick={onBack} className="picks-back-btn">← Volver</button>
        <div className="picks-state-msg">
          No encontramos esta categoría. Puede que ya no exista o que el enlace esté desactualizado.
        </div>
      </div>
    </div>
  );
}

export default function PicksPanel({ onProductClick }) {
  const { '*': resto } = useParams();
  const navigate = useNavigate();
  const { search } = useLocation();
  const deporte = new URLSearchParams(search).get('deporte') || '';
  const { rubro, genero: generoRuta, catSlug, subSlug, capSlug, legado, renombrado } = leerRuta(resto);
  const genero = generoRuta || GENEROS[0].key;
  const [busq, setBusq] = useState('');

  const clave = rubro == null ? null : claveCache(rubro, genero);
  const { byRubro, resumenListo } = usePicksPorRubro(clave, rubro, genero);
  const destinoLegado = useRedireccionLegado(legado, resumenListo, byRubro);
  useEffect(() => {
    if (renombrado) navigate(renombrado, { replace: true });
  }, [renombrado, navigate]);

  const abrirRubro = useCallback(key => {
    setBusq('');
    navigate(rutaDe(key));
  }, [navigate]);

  const cats = clave === null ? [] : byRubro[clave];
  const loading = clave !== null && !cats;

  if (rubro === undefined) return (
    <DetalleCategoria buscando={!resumenListo || Boolean(destinoLegado)}
                      onBack={() => navigate('/picks')} onProductClick={onProductClick}/>
  );

  if (catSlug) {
    const catActual = canonicalFromSlug(catSlug, cats);
    return (
    <DetalleCategoria cat={catActual} buscando={loading} rubro={rubro} genero={genero}
                      subSlug={rubro === GYMRAT ? undefined : subSlug}
                      capSlug={rubro === GYMRAT ? undefined : capSlug}
                      deporte={deporte}
                      onNavegar={(sub, cap, opts, dep = deporte) => navigate(rutaDe(rubro, generoRuta, catActual?.categoria, sub, cap, dep), opts)}
                      migas={migasDe(rubro, generoRuta, navigate)}
                      onBack={() => navigate(rutaDe(rubro, generoRuta))} onProductClick={onProductClick}/>
    );
  }

  if (rubro === null) return (
    <div className="picks-panel">
      <div className="picks-scroll">
        <RubroCarousel byRubro={byRubro} cargando={!resumenListo} onSelect={abrirRubro} />
      </div>
    </div>
  );

  return (
    <div className="picks-panel">
      <div className="picks-rubro-bar">
        <button onClick={() => navigate('/picks')} className="picks-rubro-back"
          aria-label="Volver a los rubros">← Rubros</button>
        {RUBROS.map(r => (
          <button key={r.key} onClick={() => abrirRubro(r.key)}
            className={`picks-rubro-btn${rubro===r.key ? ' active' : ''}`}
          >{r.icon} {r.label}</button>
        ))}
        <button onClick={() => abrirRubro(GYMRAT)}
          className={`picks-rubro-btn${rubro===GYMRAT ? ' active' : ''}`}
        >{GYMRAT_ENTRADA.icon} {GYMRAT_ENTRADA.label}</button>
        {rubro === GYMRAT && (
          <div className="picks-genero" role="group" aria-label="Género">
            {GENEROS.map(g => (
              <button key={g.key} onClick={() => navigate(rutaDe(GYMRAT, g.key))}
                className={`picks-rubro-btn${genero===g.key ? ' active' : ''}`}
              >{g.label}</button>
            ))}
          </div>
        )}
        <CategorySearchBar value={busq} onChange={setBusq} />
      </div>

      <div className="picks-scroll">
        {loading && (
          <div className="picks-state-msg">
            Cargando…
          </div>
        )}
        {!loading && cats.length === 0 && (
          <div className="picks-state-msg">
            Sin datos. Ejecutá un scraping primero.
          </div>
        )}
        {!loading && cats.length > 0 && (
          <PicksGallery cats={cats} busq={busq} onSelectCat={c => navigate(rutaDe(rubro, generoRuta, c.categoria))}
            subtitulo={rubro === GYMRAT ? 'Marcas de gym' : undefined} />
        )}
      </div>
    </div>
  );
}
