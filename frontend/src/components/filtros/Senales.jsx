import { SENALES } from '../../lib/filtros/opciones';
import { numero } from '../../lib/filtros/texto';

export default function Senales({ cuentas, elegida, onElegir }) {
  return (
    <div className="fil-senales">
      {SENALES.filter(s => cuentas[s.valor] || elegida === s.valor).map(s => (
        <button key={s.valor} type="button" className="fil-senal" aria-pressed={elegida === s.valor}
          onClick={() => onElegir(s.valor)}>
          <span className="fil-punto" style={{ background: s.punto }} aria-hidden="true" />
          <span className="fil-fila-nombre">{s.etiqueta}</span>
          <span className="fil-fila-n">{numero(cuentas[s.valor])}</span>
        </button>
      ))}
    </div>
  );
}
