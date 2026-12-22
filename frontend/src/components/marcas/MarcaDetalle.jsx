import { useLayoutEffect, useRef, useState } from 'react';
import { ChevronLeft } from 'lucide-react';
import { fmt } from '../../api';
import { useMinimosDeMarca, useProductosDeMarca } from '../../hooks/useProductosDeMarca';
import { reduceMovimiento } from '../../lib/motion';
import { medirPlaca } from '../../lib/viajePlaca';
import ProductCard from '../ProductCard';
import ProductGrid from '../ProductGrid';
import Aviso, { FalloAlSeguir } from './Aviso';
import PlacaMarca from './PlacaMarca';
import ReglaRango from './ReglaRango';

const ORDENES_DE_PRODUCTOS = [
  { v: 'precio_asc', l: 'Menor precio' },
  { v: 'precio_desc', l: 'Mayor precio' },
];
const SIN_NADA = {};
const AIRE_ARRIBA = 24;

export function VolverAMarcas({ onVolver }) {
  return (
    <button type="button" className="mar-volver" onClick={onVolver}>
      <ChevronLeft size={18} aria-hidden="true" />Marcas
    </button>
  );
}

function Encabezado({ nombre, info, onSalir }) {
  const zonaRef = useRef(null);
  const salirRef = useRef(onSalir);
  salirRef.current = onSalir;

  useLayoutEffect(() => {
    const zona = zonaRef.current;
    return () => salirRef.current(medirPlaca(zona?.querySelector('[data-placa]')));
  }, []);

  const categorias = info?.topCats;
  return (
    <header className="mar-marca" ref={zonaRef}>
      <PlacaMarca nombre={nombre} className="mar-placa-marca" />
      <div className="mar-marca-titulo">
        <h1 className="mar-marca-h1" tabIndex={-1}>{nombre}</h1>
        <p className="mar-sub mar-funde">
          {info && (
            <>
              {fmt(info.count)} productos
              {categorias && <span className="mar-solo-ancho">. Lo más común: {categorias}.</span>}
            </>
          )}
        </p>
      </div>
      <div className="mar-marca-regla mar-funde">
        {info && <ReglaRango minimo={info.precioMin} maximo={info.precioMax} mediana={info.mediana} grande />}
      </div>
    </header>
  );
}

export default function MarcaDetalle({
  nombre, info, onVolver, onSalir, onProductClick, favoritos, comparar, onToggleFavorito, onToggleComparar,
}) {
  const [categoria, setCategoria] = useState('');
  const [soloMinimos, setSoloMinimos] = useState(false);
  const [orden, setOrden] = useState('precio_asc');
  const todosRef = useRef(null);
  const minimos = useMinimosDeMarca(nombre);
  const listado = useProductosDeMarca({ marca: nombre, categoria, badge: soloMinimos ? 'all_time_low' : '', orden });
  const categorias = info?.topCats ? info.topCats.split(', ') : [];
  const comparaUrls = new Set(comparar.map(p => p.url));
  const favoritoUrls = new Set(favoritos.map(f => f.url));

  function verTodos() {
    setCategoria('');
    setSoloMinimos(true);
    const seccion = todosRef.current;
    const raiz = seccion?.closest('.picks-scroll');
    raiz?.scrollTo?.({
      top: raiz.scrollTop + seccion.getBoundingClientRect().top - raiz.getBoundingClientRect().top - AIRE_ARRIBA,
      behavior: reduceMovimiento() ? 'auto' : 'smooth',
    });
  }

  return (
    <div className="mar">
      <VolverAMarcas onVolver={onVolver} />
      <Encabezado nombre={nombre} info={info} onSalir={onSalir} />
      {minimos.length > 0 && (
        <section className="mar-seccion mar-funde" aria-labelledby="mar-minimos">
          <div className="mar-seccion-cabecera">
            <h2 className="mar-h2" id="mar-minimos">En su precio más bajo</h2>
            <button type="button" className="mar-enlace" onClick={verTodos}>Ver todos</button>
          </div>
          <ul className="mar-minimos">
            {minimos.map(p => (
              <li key={p.url} className="celda">
                <ProductCard
                  product={p}
                  isInComparar={comparaUrls.has(p.url)}
                  isFavorito={favoritoUrls.has(p.url)}
                  onOpenDetail={onProductClick}
                  onToggleComparar={onToggleComparar}
                  onToggleFavorito={onToggleFavorito}
                />
              </li>
            ))}
          </ul>
        </section>
      )}
      <section className="mar-seccion mar-funde" aria-labelledby="mar-todos" ref={todosRef}>
        <div className="mar-todos">
          <h2 className="mar-h2" id="mar-todos">Todos los productos</h2>
          <fieldset className="mar-chips" aria-label="Categoría">
            {['', ...categorias].map(c => (
              <button key={c || 'todo'} type="button" className={`opo-chip${categoria === c && !soloMinimos ? ' activo' : ''}`}
                aria-pressed={categoria === c && !soloMinimos}
                onClick={() => { setCategoria(c); setSoloMinimos(false); }}>{c || 'Todo'}</button>
            ))}
            {soloMinimos && (
              <button type="button" className="opo-chip activo" aria-pressed="true"
                onClick={() => setSoloMinimos(false)}>En su precio más bajo</button>
            )}
          </fieldset>
          <label className="sr-only" htmlFor="mar-orden-productos">Ordenar productos por</label>
          <select id="mar-orden-productos" className="mar-select" value={orden} onChange={e => setOrden(e.target.value)}>
            {ORDENES_DE_PRODUCTOS.map(o => <option key={o.v} value={o.v}>{o.l}</option>)}
          </select>
        </div>
        {listado.error ? (
          <Aviso titulo="No pudimos cargar los productos" accion="Reintentar" onAccion={listado.reintentar} />
        ) : (
          <div className="mar-productos">
            <ProductGrid
              prods={listado.prods}
              view="grid"
              meta={{ segmentosStats: listado.segmentosStats }}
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
            />
            {listado.errorMas && <FalloAlSeguir texto="No pudimos cargar más productos." onReintentar={listado.cargarMas} />}
          </div>
        )}
      </section>
    </div>
  );
}
