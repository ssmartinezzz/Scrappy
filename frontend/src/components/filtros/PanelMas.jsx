import CabeceraPanel from './CabeceraPanel';
import { Plegable, Seccion, Segmentado } from './Controles';
import PiePanel from './PiePanel';
import { seccionesMas } from './seccionesMas';
import { useFiltros } from './useFiltros';
import { VACIO, chipsAplicados } from '../../lib/filtros/chips';
import { GAMAS, ordenarGeneros } from '../../lib/filtros/opciones';
import { capitalizar, plural } from '../../lib/filtros/texto';

const IZQUIERDA = ['precio', 'talle', 'estampado', 'escote', 'calce'];
const DERECHA = ['senales', 'gama', 'deporte', 'entrenamiento'];
const DETALLES = ['estampado', 'escote', 'calce', 'deporte', 'entrenamiento'];

function bloques(secciones, claves) {
  return claves.filter(clave => secciones[clave]).map(clave => {
    const { titulo, contenido } = secciones[clave];
    return titulo
      ? <Seccion key={clave} titulo={titulo}>{contenido}</Seccion>
      : <div key={clave}>{contenido}</div>;
  });
}

export default function PanelMas({ modo, cerrar }) {
  const filtros = useFiltros();
  const { S, facets, elegir } = filtros;
  const movil = modo === 'hoja';
  const secciones = seccionesMas(filtros);
  const grupos = movil ? ['mas', 'genero'] : ['mas'];
  const elegidos = chipsAplicados(S).filter(c => grupos.includes(c.grupo)).length;
  const generos = [{ valor: '', etiqueta: 'Todos' },
    ...ordenarGeneros(facets.generos).map(g => ({ valor: g, etiqueta: capitalizar(g) }))];
  const limpiar = () => elegir(movil ? { ...VACIO.mas, genero: '' } : VACIO.mas);
  const gama = GAMAS.find(g => g.valor === S.segment)?.etiqueta ?? 'Todas';

  return (
    <>
      <CabeceraPanel titulo="Más filtros" modo={modo} />
      {movil && (
        <div className="fil-cuerpo">
          {generos.length > 1 && (
            <Segmentado etiqueta="Género" opciones={generos} valor={S.genero} onElegir={genero => elegir({ genero })} />
          )}
          {bloques(secciones, ['precio', 'talle', 'senales'])}
          <Plegable titulo="Gama" resumen={gama}>{secciones.gama.contenido}</Plegable>
          <Plegable titulo="Más detalles" resumen="Deporte, escote, packs">{bloques(secciones, DETALLES)}</Plegable>
        </div>
      )}
      {!movil && (
        <div className="fil-cuerpo fil-columnas">
          <div>{bloques(secciones, IZQUIERDA)}</div>
          <div>{bloques(secciones, DERECHA)}</div>
        </div>
      )}
      <PiePanel resumen={movil ? '' : plural(elegidos, 'filtro elegido', 'filtros elegidos')}
        total={S.totalProds} puedeLimpiar={elegidos > 0} onLimpiar={limpiar} onVer={cerrar} />
    </>
  );
}
