import { useEffect, useRef, useState } from 'react';
import { Search } from 'lucide-react';
import { fmt } from '../../api';
import { useRetraso } from '../../hooks/useRetraso';
import { ESPERA_ESQUELETO_MS, escalon } from '../../lib/motion';
import { dinero } from '../../lib/precioProducto';
import RubroChips from '../RubroChips';
import Aviso, { FalloAlSeguir } from './Aviso';
import PlacaMarca from './PlacaMarca';
import ReglaRango from './ReglaRango';

export const ORDENES_DE_MARCAS = [
  { v: 'nombre', l: 'A–Z' },
  { v: 'count', l: 'Más productos' },
  { v: 'precio_asc', l: 'Menor precio' },
  { v: 'precio_desc', l: 'Mayor precio' },
];

const ESQUELETOS = Array.from({ length: 10 }, (_, i) => i);

function Tarjeta({ marca, onAbrir }) {
  return (
    <button type="button" className="mar-tile" data-marca={marca.marca} onClick={e => onAbrir(marca, e.currentTarget)}>
      <PlacaMarca nombre={marca.marca} />
      <span className="mar-tile-datos">
        <span className="mar-tile-fila">
          <span className="mar-tile-nombre">{marca.marca}</span>
          <span className="mar-tile-cuenta">{fmt(marca.count)}<span className="sr-only"> productos</span></span>
        </span>
        <ReglaRango minimo={marca.precioMin} maximo={marca.precioMax} mediana={marca.mediana} />
        <span className="mar-tile-fila mar-tile-precios" aria-hidden="true">
          <span>desde {dinero(marca.precioMin)}</span>
          {marca.mediana > 0 && <strong className="mar-tile-mediana">{dinero(marca.mediana)}</strong>}
        </span>
      </span>
    </button>
  );
}

function Esqueleto() {
  return (
    <ul className="mar-grilla" aria-busy="true" aria-label="Cargando marcas">
      {ESQUELETOS.map(i => (
        <li key={i} className="mar-esqueleto" aria-hidden="true">
          <span className="mar-placa mar-hueso" />
          <span className="mar-tile-datos">
            <span className="mar-hueso mar-hueso-nombre" />
            <span className="mar-hueso mar-hueso-regla" />
            <span className="mar-hueso mar-hueso-precio" />
          </span>
        </li>
      ))}
    </ul>
  );
}

function SinMarcas({ q, rubro, onBorrar }) {
  if (q) {
    return (
      <Aviso titulo={`No hay marcas con “${q}”`} texto="Probá con otro nombre o mirá todos los rubros."
        accion="Borrar búsqueda" onAccion={onBorrar} />
    );
  }
  if (rubro) return <Aviso titulo="No hay marcas en este rubro" texto="Probá con otro rubro." />;
  return <Aviso titulo="Todavía no hay marcas" texto="Ejecutá un scraping primero." />;
}

export default function MarcasGrilla({ grilla, rubro, orden, q, texto, onTexto, onBorrar, onFiltro, onAbrir, entra, vuelve }) {
  const { marcas, total, cursor, cargando, error, errorMas, gen, cargarMas, reintentar } = grilla;
  const [genAlMontar] = useState(gen);
  const sentinelRef = useRef(null);
  const sinMarcas = marcas.length === 0;
  const esqueleto = useRetraso(cargando && sinMarcas, ESPERA_ESQUELETO_MS);

  useEffect(() => {
    const el = sentinelRef.current;
    if (!cursor || errorMas || !el) return undefined;
    const observer = new IntersectionObserver(
      entries => { if (entries[0].isIntersecting) cargarMas(); },
      { rootMargin: '600px', threshold: 0 }
    );
    observer.observe(el);
    return () => observer.disconnect();
  }, [cursor, errorMas, cargarMas]);

  let contenido = null;
  if (error) {
    contenido = <Aviso titulo="No pudimos cargar las marcas" accion="Reintentar" onAccion={reintentar} />;
  } else if (!sinMarcas) {
    contenido = (
      <ul
        key={gen}
        className={`mar-grilla${cargando ? ' mar-recargando' : ''}${gen === genAlMontar ? '' : ' mar-cambia'}`}
        aria-busy={cargando || undefined}
      >
        {marcas.map((m, i) => {
          const anima = entra && gen === 1 && i < 48;
          return (
            <li key={m.marca} className={anima ? 'mar-celda celda-entra' : 'mar-celda'}
              style={anima ? { '--i': escalon(i) } : undefined}>
              <Tarjeta marca={m} onAbrir={onAbrir} />
            </li>
          );
        })}
      </ul>
    );
  } else if (esqueleto) {
    contenido = <Esqueleto />;
  } else if (!cargando) {
    contenido = <SinMarcas q={q} rubro={rubro} onBorrar={onBorrar} />;
  }

  return (
    <div className={`mar${vuelve ? ' mar-vuelve' : ''}`}>
      <header className="mar-cabecera">
        <div>
          <h1 className="mar-h1">Marcas</h1>
          <p className="mar-sub">
            {!cargando && !error && total > 0 && (
              <>{fmt(total)} marcas<span className="mar-solo-ancho"> en todas las tiendas que seguimos.</span></>
            )}
          </p>
        </div>
        <div className="mar-buscar">
          <Search size={18} aria-hidden="true" />
          <label className="sr-only" htmlFor="mar-buscar">Buscar una marca</label>
          <input id="mar-buscar" type="search" className="mar-buscar-input" placeholder="Buscar una marca"
            value={texto} onChange={e => onTexto(e.target.value)} />
        </div>
      </header>
      <div className="mar-filtros">
        <RubroChips rubro={rubro} onElegir={key => onFiltro('rubro', key, '')} />
        <label className="sr-only" htmlFor="mar-orden">Ordenar por</label>
        <select id="mar-orden" className="mar-select" value={orden} onChange={e => onFiltro('orden', e.target.value, 'nombre')}>
          {ORDENES_DE_MARCAS.map(o => <option key={o.v} value={o.v}>{o.l}</option>)}
        </select>
      </div>
      <p className="mar-leyenda">La línea va del producto más barato al más caro. El trazo vertical es el precio del medio.</p>
      {contenido}
      {errorMas && <FalloAlSeguir texto="No pudimos cargar más marcas." onReintentar={cargarMas} />}
      {cursor && !errorMas && <div ref={sentinelRef} className="mar-centinela" />}
    </div>
  );
}
