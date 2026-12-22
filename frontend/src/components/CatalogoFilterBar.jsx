import { forwardRef } from 'react';
import { ChevronDown, ChevronUp, SlidersHorizontal } from 'lucide-react';
import ChipsAplicados from './filtros/ChipsAplicados';
import PanelFiltro from './filtros/PanelFiltro';
import { Segmentado } from './filtros/Controles';
import { CATEGORIA, MARCA, MAS } from './filtros/paneles';
import { useEscritorio, useFiltros } from './filtros/useFiltros';
import { rubroDeCategoria } from '../lib/filtros/arbol';
import { chipsAplicados } from '../lib/filtros/chips';
import { ordenarGeneros } from '../lib/filtros/opciones';
import { capitalizar, plural } from '../lib/filtros/texto';
import { pastelDeRubro } from '../lib/pasteles';
import { cn } from '@/lib/utils';

const Pildora = forwardRef(function Pildora({ texto, cuenta, icono, ...props }, ref) {
  const abierto = props['data-state'] === 'open';
  const Flecha = abierto ? ChevronUp : ChevronDown;
  return (
    <button type="button" ref={ref} {...props}
      className={cn('fil-pildora', cuenta > 0 && 'fil-pildora-elegida', abierto && 'fil-pildora-abierta')}>
      {icono && <SlidersHorizontal size={18} aria-hidden="true" />}
      {texto}
      {cuenta > 0 && <span className="fil-pildora-n">{cuenta}</span>}
      {!icono && <Flecha className="fil-pildora-flecha" size={16} aria-hidden="true" />}
    </button>
  );
});

function Disparador({ panel, texto, cuenta, icono, variante, ancho, pastel }) {
  const { Panel, precargar } = panel;
  return (
    <PanelFiltro titulo={texto} variante={variante} ancho={ancho} precargar={precargar} pastel={pastel}
      disparador={<Pildora texto={texto} cuenta={cuenta} icono={icono} />}>
      {props => <Panel {...props} />}
    </PanelFiltro>
  );
}

export default function CatalogoFilterBar({ hidden }) {
  const { S, dispatch, facets, arbol, elegir, pastel } = useFiltros();
  const escritorio = useEscritorio();
  const chips = chipsAplicados(S).filter(c => c.grupo !== 'genero' || !escritorio);
  const cuentaMas = chips.filter(c => c.grupo === 'mas' || c.grupo === 'genero').length;
  const generos = ordenarGeneros(facets.generos).map(g => ({ valor: g, etiqueta: capitalizar(g) }));
  const pastelDe = c => (c.id.startsWith('cat-') ? pastelDeRubro(rubroDeCategoria(arbol, c.texto)) : pastel);
  const limpiarTodo = () => dispatch({ type: 'RESET_FILTERS' });
  const total = <output className="fil-total-barra">{plural(S.totalProds, 'producto', 'productos')}</output>;
  const limpiar = chips.length > 0 && (
    <button type="button" className="fil-limpiar" onClick={limpiarTodo}>Limpiar todo</button>
  );

  return (
    <div className={cn('catalogo-filter-bar', hidden && 'catalogo-filter-bar--hidden')} style={{ '--pastel': pastel }}>
      <div className="fil-barra-fila">
        <div className="fil-pildoras">
          {arbol.length > 0 && (
            <Disparador panel={CATEGORIA} texto="Categoría" cuenta={S.categorias.length} variante="popover" ancho={1012} pastel={pastel} />
          )}
          {Object.keys(facets.marcas ?? {}).length > 0 && (
            <Disparador panel={MARCA} texto="Marca" cuenta={S.marca.length} variante="popover" ancho={836} pastel={pastel} />
          )}
          <Disparador panel={MAS} texto="Más filtros" cuenta={cuentaMas} icono variante="cajon" ancho={840} pastel={pastel} />
        </div>
        {escritorio && generos.length > 0 && (
          <Segmentado etiqueta="Género" opciones={generos} valor={S.genero}
            onElegir={g => elegir({ genero: S.genero === g ? '' : g })} />
        )}
        {escritorio && total}
      </div>
      {chips.length > 0 && (
        <div className="fil-aplicados-fila">
          <ChipsAplicados chips={chips} pastelDe={pastelDe} onQuitar={dispatch} />
          {escritorio && limpiar}
        </div>
      )}
      {!escritorio && (
        <div className="fil-total-fila">
          {total}
          {limpiar}
        </div>
      )}
    </div>
  );
}
