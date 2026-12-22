import { numero } from '../../lib/filtros/texto';

export default function Subcategorias({ categoria, subs, elegidas, onAlternar }) {
  if (!subs.length) return null;
  return (
    <section className="fil-grupo">
      <h4>Subcategorías de {categoria}</h4>
      <div className="fil-chips">
        {subs.map(s => (
          <button key={s.valor} type="button" className="fil-chip fil-chip-blanco"
            aria-pressed={elegidas.includes(s.valor)} onClick={() => onAlternar(s.valor)}>
            {s.valor} <span className="fil-fila-n">{numero(s.n)}</span>
          </button>
        ))}
      </div>
    </section>
  );
}
