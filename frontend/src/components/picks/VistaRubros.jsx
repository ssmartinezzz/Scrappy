import { useMemo } from 'react';
import { fmt } from '../../api';
import { pastelDeRubro } from '../../lib/pasteles';
import { buscarEnRubros, palabrasDe, resumenDeRubro } from '../../lib/picks';
import CategoryPicksCarousel from '../CategoryPicksCarousel';
import Aviso from '../marcas/Aviso';
import { RubroCard } from '../ui/rubro-card';
import Buscador from './Buscador';
import OtrosRubros from './OtrosRubros';

function detalleDe({ categorias, productos }, cargando) {
  if (categorias > 0) return `${fmt(categorias)} ${categorias === 1 ? 'categoría' : 'categorías'}, ${fmt(productos)} productos`;
  return cargando ? 'Cargando…' : 'Sin picks todavía';
}

function Resultados({ resultados, texto, cargando, onAbrir, onBorrar }) {
  if (resultados.length > 0) return <OtrosRubros resultados={resultados} onAbrir={onAbrir} />;
  if (cargando) return null;
  return (
    <Aviso titulo={`No hay “${texto.trim()}” en ningún rubro`} texto="Probá con otro nombre."
      accion="Borrar búsqueda" onAccion={onBorrar} />
  );
}

export default function VistaRubros({ entradas, rubros, byRubro, cargando, busqueda, posicion, onRubro, onAbrir }) {
  const { texto, setTexto, borrar } = busqueda;
  const buscando = palabrasDe(texto).length > 0;
  const resultados = useMemo(() => buscarEnRubros(rubros, byRubro, texto), [rubros, byRubro, texto]);
  const tarjetas = useMemo(() => entradas.map(r => ({ ...r, resumen: resumenDeRubro(r.key, byRubro[r.key]) })), [entradas, byRubro]);

  return (
    <div className="pic">
      <header className="pic-titulo">
        <h1 className="mar-h1" tabIndex={-1}>Picks</h1>
        <p className="mar-sub">Elegí un rubro o andá directo a una categoría</p>
      </header>
      <Buscador etiqueta="Buscar en todos los rubros" ejemplo="Buscá en todos los rubros" tipos="DDR5, creatina, silla" texto={texto} onTexto={setTexto} onBorrar={borrar} />
      <div className="pic-cuerpo">
        {buscando && (
          <Resultados resultados={resultados} texto={texto} cargando={cargando} onAbrir={onAbrir} onBorrar={borrar} />
        )}
        {!buscando && (
          <CategoryPicksCarousel
            title="Rubros"
            className="pic-carrusel-rubros"
            items={tarjetas}
            posicion={posicion}
            renderItem={r => (
              <RubroCard
                titulo={r.label}
                foto={r.resumen.img}
                detalle={detalleDe(r.resumen, cargando)}
                pastel={pastelDeRubro(r.key)}
                atajos={r.resumen.principales.slice(0, 4).map(c => c.categoria)}
                onAbrir={() => onRubro(r.key)}
                onAtajo={categoria => onAbrir(r.key, categoria)}
              />
            )}
          />
        )}
      </div>
    </div>
  );
}
