import FilaCheck from './FilaCheck';
import SinCoincidencias from './SinCoincidencias';
import { buscarEnArbol, nombresDeCategorias } from '../../lib/filtros/arbol';
import { plural, sugerencias } from '../../lib/filtros/texto';

export default function ResultadosCategorias({ arbol, rubro, consulta, elegidas, subElegidas, onAlternar, onSub, onConsulta }) {
  const { categorias, subs } = buscarEnArbol(arbol, consulta, rubro);
  if (!categorias.length && !subs.length) {
    return (
      <SinCoincidencias que="categorías" consulta={consulta} onSugerencia={onConsulta}
        sugeridas={sugerencias(nombresDeCategorias(arbol), consulta)} />
    );
  }
  return (
    <>
      <output className="fil-cuenta">{plural(categorias.length, 'categoría', 'categorías')}</output>
      <div className="fil-resultados">
        {categorias.map(c => (
          <FilaCheck key={c.categoria} nombre={c.categoria} n={c.n} marcada={elegidas.includes(c.categoria)}
            onAlternar={() => onAlternar(c.categoria)} />
        ))}
      </div>
      {subs.length > 0 && (
        <section className="fil-grupo">
          <h4>Subcategorías</h4>
          <div className="fil-resultados">
            {subs.map(s => (
              <FilaCheck key={`${s.categoria}/${s.valor}`} nombre={s.valor} detalle={s.categoria} n={s.n}
                marcada={elegidas.length === 1 && elegidas[0] === s.categoria && subElegidas.includes(s.valor)}
                onAlternar={() => onSub(s)} />
            ))}
          </div>
        </section>
      )}
    </>
  );
}
