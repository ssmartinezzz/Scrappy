import { fmt } from '../../api';
import { atajosDe, losQueEntran } from '../../lib/picks';

export default function AtajosTipo({ categoria, subs, destacados, ancho, onElegir }) {
  const orden = atajosDe(subs, destacados);
  const entran = losQueEntran(orden.map(s => `${s.etiqueta} ${fmt(s.count)}`), ancho);
  const resto = orden.length - entran;
  if (orden.length === 0) return null;
  return (
    <div className="pic-atajos">
      {orden.slice(0, entran).map(s => (
        <button key={s.valor} type="button" onClick={() => onElegir(s.valor)}
          className={`pic-atajo${destacados.includes(s.valor) ? ' pic-atajo-coincide' : ''}`}>
          <span className="pic-atajo-nombre">{s.etiqueta}</span>{' '}
          <span className="pic-atajo-cuenta">{fmt(s.count)}<span className="sr-only"> productos en {categoria}</span></span>
        </button>
      ))}
      {resto > 0 && <span className="pic-atajos-mas">+{resto}<span className="sr-only"> tipos más</span></span>}
    </div>
  );
}
