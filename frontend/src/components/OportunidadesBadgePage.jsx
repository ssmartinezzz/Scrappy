import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { ChevronLeft } from 'lucide-react';
import { fetchData } from '../api';
import {
  EXCLUIR_CATEGORIAS, ORDENES, opcionesDeOrden, ordenDeQuery, rubroDeQuery, rutaOportunidades, senalDe,
} from '../lib/oportunidades';
import ProductGrid from './ProductGrid';
import RubroChips from './RubroChips';

const PAGE_SIZE = 48;
const SIN_FAVORITOS = [];
const SIN_COMPARAR = [];
const SIN_NADA = {};

function useListado(badge, rubro, orden) {
  const [estado, setEstado] = useState({ prods: [], total: 0, hayMas: true, segmentosStats: SIN_NADA });
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState(false);
  const generacion = useRef(0);
  const ocupado = useRef(false);
  const siguiente = useRef(0);
  const pedidos = useRef(null);

  const cargar = useCallback(async (pagina, reemplazar) => {
    if (ocupado.current) return;
    const mia = generacion.current;
    ocupado.current = true;
    let data = null;
    try {
      data = await fetchData({
        badge, rubro, excluirCategoria: EXCLUIR_CATEGORIAS, orden, page: pagina, size: PAGE_SIZE,
      }, { signal: pedidos.current?.signal });
    } catch {
      data = null;
    }
    if (mia !== generacion.current) return;
    ocupado.current = false;
    setCargando(false);
    if (!data) {
      setError(true);
      return;
    }
    setError(false);
    siguiente.current = pagina + 1;
    const nuevos = data.productos || [];
    const total = data.meta?.total || 0;
    setEstado(previo => {
      const base = reemplazar ? [] : previo.prods;
      const vistos = new Set(base.map(x => x.url));
      const prods = [...base, ...nuevos.filter(x => !vistos.has(x.url))];
      const segmentosStats = { ...(reemplazar ? SIN_NADA : previo.segmentosStats), ...data.meta?.segmentosStats };
      return { prods, total, hayMas: prods.length < total, segmentosStats };
    });
  }, [badge, rubro, orden]);

  const descartar = useCallback(() => {
    generacion.current += 1;
    pedidos.current?.abort();
  }, []);

  const reiniciar = useCallback(() => {
    descartar();
    pedidos.current = new AbortController();
    ocupado.current = false;
    siguiente.current = 0;
    setCargando(true);
    setError(false);
    setEstado({ prods: [], total: 0, hayMas: true, segmentosStats: SIN_NADA });
    cargar(0, true);
  }, [cargar, descartar]);

  useEffect(() => {
    reiniciar();
    return descartar;
  }, [reiniciar, descartar]);

  const cargarMas = useCallback(() => cargar(siguiente.current, false), [cargar]);
  return { ...estado, cargando, error, reiniciar, cargarMas };
}

function Fallo({ onReintentar }) {
  return (
    <div className="opo-aviso">
      <h2 className="opo-aviso-titulo">No pudimos cargar los productos</h2>
      <p className="opo-aviso-texto">El servidor no respondió. Los filtros que elegiste siguen puestos.</p>
      <button type="button" className="opo-boton" onClick={onReintentar}>Reintentar</button>
    </div>
  );
}

function BadgeDesconocido({ rubro }) {
  return (
    <div className="opo">
      <Link className="opo-volver" to={rutaOportunidades(rubro)}>
        <ChevronLeft size={18} aria-hidden="true" />Oportunidades
      </Link>
      <div className="opo-aviso">
        <h1 className="opo-aviso-titulo">No conocemos esa señal</h1>
        <p className="opo-aviso-texto">Volvé a las oportunidades para ver las que hay.</p>
      </div>
    </div>
  );
}

function Pagina({
  badge, senal, rubro, orden, onProductClick, favoritos, comparar, onToggleFavorito, onToggleComparar,
}) {
  const [, setSearchParams] = useSearchParams();
  const listado = useListado(badge, rubro, orden);
  const porDefecto = opcionesDeOrden(badge)[0];

  const cambiar = useCallback((clave, valor, omitir) => {
    setSearchParams(previo => {
      const siguienteQuery = new URLSearchParams(previo);
      if (valor === omitir) siguienteQuery.delete(clave);
      else siguienteQuery.set(clave, valor);
      return siguienteQuery;
    }, { replace: true });
  }, [setSearchParams]);

  const meta = { segmentosStats: listado.segmentosStats };
  return (
    <div className="opo">
      <Link className="opo-volver" to={rutaOportunidades(rubro)}>
        <ChevronLeft size={18} aria-hidden="true" />Oportunidades
      </Link>
      <header className="opo-cabecera">
        <h1 className="opo-h1">{senal.titulo}</h1>
        <p className="opo-sub">
          {listado.total > 0 ? `${listado.total.toLocaleString('es-AR')} productos ${senal.listado}` : senal.frase}
        </p>
      </header>
      <RubroChips rubro={rubro} onElegir={key => cambiar('rubro', key, '')} />
      <div className="opo-orden">
        <span className="opo-orden-detalle">{ORDENES[orden].detalle}</span>
        <label className="sr-only" htmlFor="opo-orden">Ordenar por</label>
        <select id="opo-orden" className="opo-select" value={orden} onChange={e => cambiar('orden', e.target.value, porDefecto)}>
          {opcionesDeOrden(badge).map(o => <option key={o} value={o}>{ORDENES[o].opcion}</option>)}
        </select>
      </div>
      {listado.error && listado.prods.length === 0 ? (
        <Fallo onReintentar={listado.reiniciar} />
      ) : (
        <div className="opo-grilla">
          <ProductGrid
            prods={listado.prods}
            view="grid"
            meta={meta}
            catStats={SIN_NADA}
            hasMore={listado.hayMas}
            total={listado.total}
            comparar={comparar}
            favoritos={favoritos}
            onOpenDetail={onProductClick}
            onToggleComparar={onToggleComparar}
            onToggleFavorito={onToggleFavorito}
            onLoadMore={listado.cargarMas}
            cargando={listado.cargando}
            senal={badge}
          />
          {listado.error && (
            <div className="opo-mas" role="alert">
              <p className="opo-aviso-texto">No pudimos cargar más productos.</p>
              <button type="button" className="opo-boton" onClick={listado.cargarMas}>Reintentar</button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}

export default function OportunidadesBadgePage({
  onProductClick, favoritos = SIN_FAVORITOS, comparar = SIN_COMPARAR, onToggleFavorito, onToggleComparar,
}) {
  const { badge } = useParams();
  const [searchParams] = useSearchParams();
  const rubro = rubroDeQuery(searchParams);
  const senal = senalDe(badge);
  return (
    <div className="picks-scroll">
      {senal ? (
        <Pagina
          badge={badge}
          senal={senal}
          rubro={rubro}
          orden={ordenDeQuery(searchParams, badge)}
          onProductClick={onProductClick}
          favoritos={favoritos}
          comparar={comparar}
          onToggleFavorito={onToggleFavorito}
          onToggleComparar={onToggleComparar}
        />
      ) : (
        <BadgeDesconocido rubro={rubro} />
      )}
    </div>
  );
}
