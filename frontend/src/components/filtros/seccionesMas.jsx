import { Opciones, Segmentado } from './Controles';
import Deportes from './Deportes';
import Entrenamiento from './Entrenamiento';
import FiltroPrecio from './FiltroPrecio';
import FiltroTalle from './FiltroTalle';
import Senales from './Senales';
import { GAMAS, etiquetaEscote } from '../../lib/filtros/opciones';
import { capitalizar } from '../../lib/filtros/texto';

const hay = objeto => Object.keys(objeto ?? {}).length > 0;
const opcionesDe = (cuentas, etiqueta = v => v) =>
  Object.keys(cuentas ?? {}).map(valor => ({ valor, etiqueta: capitalizar(etiqueta(valor)) }));

export function seccionesMas({ S, facets, elegir, alternar, dispatch }) {
  const cambiar = campo => valor => elegir({ [campo]: S[campo] === valor ? '' : valor });
  return {
    precio: {
      titulo: 'Precio',
      contenido: (
        <FiltroPrecio franjas={facets.precios} desde={S.precioMin} hasta={S.precioMax}
          minimo={S.meta?.rangMin} maximo={S.meta?.rangMax} onCambiar={elegir} />
      ),
    },
    talle: hay(facets.talles) && {
      titulo: 'Talle',
      contenido: <FiltroTalle talles={facets.talles} elegidos={S.talles} onAlternar={v => alternar('TOGGLE_TALLE', v)} />,
    },
    estampado: hay(facets.estampados) && {
      titulo: 'Estampado',
      contenido: (
        <Segmentado etiqueta="Estampado" valor={S.estampado}
          opciones={[{ valor: '', etiqueta: 'Todos' }, ...opcionesDe(facets.estampados)]}
          onElegir={valor => elegir({ estampado: valor })} />
      ),
    },
    escote: hay(facets.escotes) && {
      titulo: 'Escote',
      contenido: <Opciones opciones={opcionesDe(facets.escotes, etiquetaEscote)} elegidas={[S.escote]} onElegir={cambiar('escote')} />,
    },
    calce: hay(facets.fits) && {
      titulo: 'Calce',
      contenido: <Opciones opciones={opcionesDe(facets.fits)} elegidas={[S.fit]} onElegir={cambiar('fit')} />,
    },
    senales: (hay(facets.badges) || S.badge) && {
      titulo: 'Cómo está el precio',
      contenido: <Senales cuentas={facets.badges ?? {}} elegida={S.badge} onElegir={cambiar('badge')} />,
    },
    gama: {
      titulo: 'Gama',
      contenido: <Segmentado etiqueta="Gama" opciones={GAMAS} valor={S.segment} onElegir={cambiar('segment')} />,
    },
    deporte: hay(facets.deportes) && {
      titulo: 'Deporte',
      contenido: <Deportes cuentas={facets.deportes} elegido={S.deporte} onElegir={cambiar('deporte')} />,
    },
    entrenamiento: {
      contenido: <Entrenamiento S={S} facets={facets} elegir={elegir} dispatch={dispatch} />,
    },
  };
}
