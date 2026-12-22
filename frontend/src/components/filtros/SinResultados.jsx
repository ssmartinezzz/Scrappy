import ChipsAplicados from './ChipsAplicados';
import { useFiltros } from './useFiltros';
import { chipsAplicados, chipsDeBusqueda } from '../../lib/filtros/chips';

export default function SinResultados() {
  const { S, dispatch, pastel } = useFiltros();
  const elegidos = chipsAplicados(S);
  if (!elegidos.length) {
    return (
      <div className="empty-state">
        <div className="empty-icon">🔍</div>
        <div className="empty-msg">No hay productos con estos filtros</div>
      </div>
    );
  }
  return (
    <div className="fil-sin fil-sin-grilla">
      <p className="fil-sin-titulo">Ningún producto cumple con todo</p>
      <p>Sacá un filtro para volver a ver resultados.</p>
      <ChipsAplicados chips={[...chipsDeBusqueda(S), ...elegidos]} pastelDe={() => pastel} onQuitar={dispatch} />
      <button type="button" className="fil-ver" onClick={() => dispatch({ type: 'RESET_FILTERS' })}>
        Limpiar todo
      </button>
    </div>
  );
}
