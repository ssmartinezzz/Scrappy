import { Interruptor, Opciones } from './Controles';
import { sortByCountDesc } from '../../lib/utils';

export default function Entrenamiento({ S, facets, elegir, dispatch }) {
  const gym = sortByCountDesc(S.gymSubcats ?? {}).map(([valor, n]) => ({ valor, etiqueta: `${valor} (${n})` }));
  const elegirGym = valor => dispatch({
    type: 'SET', payload: { gymSubcatFiltro: S.gymSubcatFiltro === valor ? null : valor },
  });
  return (
    <div className="fil-interruptores">
      {(facets.gymratCount > 0 || S.gymrat) && (
        <Interruptor etiqueta="Ropa para entrenar" n={facets.gymratCount} activo={S.gymrat}
          onCambiar={() => elegir(S.gymrat ? { gymrat: false, gymSubcatFiltro: null } : { gymrat: true })} />
      )}
      {S.gymrat && gym.length > 0 && <Opciones opciones={gym} elegidas={[S.gymSubcatFiltro]} onElegir={elegirGym} />}
      {(facets.packCount > 0 || S.pack) && (
        <Interruptor etiqueta="Packs y combos" n={facets.packCount} activo={S.pack}
          onCambiar={() => elegir({ pack: !S.pack })} />
      )}
    </div>
  );
}
