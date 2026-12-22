import { useMemo, useRef, useState } from 'react';
import { fmt } from '../../api';
import { useMediaQuery } from '../../hooks/useMediaQuery';
import { useReordenar } from '../../hooks/useReordenar';
import { useRetraso } from '../../hooks/useRetraso';
import { ESPERA_ESQUELETO_MS, escalon } from '../../lib/motion';
import { pastelDeRubro } from '../../lib/pasteles';
import { ORDENES_DE_PICKS, buscarCategorias, buscarEnRubros, ordenarCategorias, palabrasDe, tiposFrecuentes } from '../../lib/picks';
import Aviso from '../marcas/Aviso';
import RubroChips from '../RubroChips';
import Buscador from './Buscador';
import OtrosRubros from './OtrosRubros';
import Segmento from './Segmento';
import TarjetaCategoria from './TarjetaCategoria';
import Volver from './Volver';

const ESQUELETOS = Array.from({ length: 8 }, (_, i) => i);

function Esqueleto() {
  return (
    <ul className="pic-grilla grid-skeleton" aria-busy="true" aria-label="Cargando categorías">
      {ESQUELETOS.map(i => (
        <li key={i} className="pic-tile" aria-hidden="true">
          <span className="pic-placa pic-hueso" />
          <span className="pic-tile-datos">
            <span className="pic-hueso pic-hueso-nombre" />
            <span className="pic-hueso pic-hueso-precio" />
            <span className="pic-hueso pic-hueso-atajo" />
          </span>
        </li>
      ))}
    </ul>
  );
}

function Grilla({ resultados, conSubs, entra, onAbrir }) {
  const raiz = useRef(null);
  const anchoAtajos = useMediaQuery('(min-width: 1200px)') ? 270 : 230;
  const [primeras] = useState(() => new Set(resultados.map(r => r.cat.categoria)));
  useReordenar(raiz, { ejeX: true });
  const claseDe = nombre => (entra && primeras.has(nombre) ? 'celda-entra' : 'pic-funde');
  return (
    <ul ref={raiz} className="pic-grilla">
      {resultados.map(({ cat, tipos }, i) => (
        <li key={cat.categoria} data-clave={cat.categoria} className={claseDe(cat.categoria)} style={{ '--i': escalon(i) }}>
          <TarjetaCategoria cat={cat} tipos={tipos} conSubs={conSubs} anchoAtajos={anchoAtajos} onAbrir={onAbrir} />
        </li>
      ))}
    </ul>
  );
}

function resumen({ cargando, buscando, cats, encontradas, texto, esGymrat }) {
  if (cargando) return 'Cargando categorías';
  if (buscando) {
    if (encontradas === 0) return 'Sin coincidencias';
    return `${fmt(encontradas)} ${encontradas === 1 ? 'categoría' : 'categorías'} con “${texto.trim()}”`;
  }
  const productos = cats.reduce((acc, c) => acc + (c.count || 0), 0);
  const cuenta = `${fmt(cats.length)} ${cats.length === 1 ? 'categoría' : 'categorías'}, ${fmt(productos)} productos`;
  return esGymrat ? `${cuenta} de marcas de gym` : cuenta;
}

export default function VistaRubro({ clave, rubro, titulo, cats, byRubro, entradas, chips, generos, genero, orden, busqueda,
  onVolver, onRubro, onGenero, onOrden, onAbrir }) {
  const [claveInicial] = useState(clave);
  const { texto, setTexto, borrar } = busqueda;
  const cargando = !cats;
  const esqueleto = useRetraso(cargando, ESPERA_ESQUELETO_MS);
  const esGymrat = Boolean(generos);
  const buscando = palabrasDe(texto).length > 0;
  const ordenadas = useMemo(() => ordenarCategorias(cats || [], orden), [cats, orden]);
  const resultados = useMemo(() => buscarCategorias(ordenadas, texto, { conSubs: !esGymrat }), [ordenadas, texto, esGymrat]);
  const otros = useMemo(() => (
    rubro === '' ? [] : buscarEnRubros(entradas.filter(r => r.key !== rubro), byRubro, texto)
  ), [entradas, rubro, byRubro, texto]);
  const tiposDeEjemplo = useMemo(() => (esGymrat ? '' : tiposFrecuentes(cats || [])), [cats, esGymrat]);
  const sinCategorias = !cargando && cats.length === 0;
  const sinResultados = !cargando && buscando && resultados.length === 0;

  return (
    <div className="pic" style={{ '--pastel': pastelDeRubro(rubro) }}>
      <Volver destino="Rubros" onVolver={onVolver} />
      <header className="pic-titulo">
        <div className="pic-titulo-fila">
          <h1 className="mar-h1" tabIndex={-1}>{titulo}</h1>
          {generos && <Segmento etiqueta="Género" opciones={generos} valor={genero} onElegir={onGenero} />}
        </div>
        <p className="mar-sub" role="status">
          {resumen({ cargando, buscando, cats, encontradas: resultados.length, texto, esGymrat })}
        </p>
      </header>
      <Buscador etiqueta={`Buscar en ${titulo}`} ejemplo={esGymrat ? 'Buscá una categoría' : 'Buscá una categoría o un tipo'} tipos={tiposDeEjemplo}
        texto={texto} onTexto={setTexto} onBorrar={borrar} />
      <div className="pic-chips">
        <RubroChips rubro={rubro} onElegir={onRubro} opciones={chips} desliza />
      </div>
      <select aria-label="Ordenar por" className="mar-select pic-orden" value={orden} onChange={e => onOrden(e.target.value)}>
        {ORDENES_DE_PICKS.map(o => <option key={o.v} value={o.v}>{o.l}</option>)}
      </select>
      <div className="pic-cuerpo">
        {esqueleto && <Esqueleto />}
        {sinCategorias && !buscando && (
          <Aviso titulo="Todavía no hay categorías en este rubro" texto="Ejecutá un scraping primero." />
        )}
        {sinResultados && (
          <Aviso titulo={`No hay “${texto.trim()}” en ${titulo}`}
            texto={otros.length > 0 ? 'Lo encontramos en otros rubros.' : 'Probá con otro nombre o mirá otro rubro.'}
            accion="Borrar búsqueda" onAccion={borrar} />
        )}
        {resultados.length > 0 && (
          <Grilla key={clave} resultados={resultados} conSubs={!esGymrat} entra={clave === claveInicial} onAbrir={onAbrir} />
        )}
        {otros.length > 0 && (
          <section className="pic-seccion" aria-labelledby="pic-otros-titulo">
            <h2 id="pic-otros-titulo" className="mar-h2">También en otros rubros</h2>
            <OtrosRubros resultados={otros} onAbrir={(r, categoria, sub) => onAbrir(categoria, sub, r)} />
          </section>
        )}
      </div>
    </div>
  );
}
