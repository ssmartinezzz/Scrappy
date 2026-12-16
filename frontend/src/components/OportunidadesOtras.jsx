import { Link } from 'react-router-dom';
import { ChevronRight } from 'lucide-react';
import { BADGE_META } from '../lib/colors';
import { SENALES_OTRAS, etiquetaDelTotal, porcentajeDelTotal, rutaOportunidades } from '../lib/oportunidades';
import { useVisibleUnaVez } from '../hooks/useVisibleUnaVez';

function Fila({ senal, cantidad, total, rubro, llena }) {
  const pct = porcentajeDelTotal(cantidad, total);
  const etiqueta = etiquetaDelTotal(cantidad, total);
  return (
    <li>
      <Link className="opo-otra" to={rutaOportunidades(rubro, senal.badge)}>
        <span className="opo-otra-texto">
          <span className="opo-otra-nombre">{senal.titulo}</span>
          <span className="opo-otra-frase">{senal.frase}</span>
        </span>
        {pct !== null && (
          <span className="opo-barra" aria-hidden="true">
            <span
              className={`opo-barra-lleno${llena ? ' llena' : ''}`}
              style={{ width: `${pct}%`, background: BADGE_META[senal.badge]?.color }}
            />
          </span>
        )}
        <span className="opo-otra-cifras">
          <strong>{cantidad.toLocaleString('es-AR')}</strong>
          {etiqueta && <span>{etiqueta}</span>}
        </span>
        <ChevronRight className="opo-otra-flecha" size={18} aria-hidden="true" />
      </Link>
    </li>
  );
}

export default function OportunidadesOtras({ extra, rubro }) {
  const { ref, visto, disponible } = useVisibleUnaVez();
  const filas = SENALES_OTRAS.filter(s => extra[s.badge] > 0);
  if (!filas.length) return null;
  return (
    <section className="opo-seccion" aria-labelledby="opo-otras">
      <div className="opo-seccion-texto">
        <h2 id="opo-otras" className="opo-h2">Otras señales del catálogo</h2>
        <p className="opo-frase">No son oportunidades, pero ayudan a leer un precio.</p>
      </div>
      <ul className="opo-otras" ref={ref}>
        {filas.map(s => (
          <Fila key={s.badge} senal={s} cantidad={extra[s.badge]} total={extra.total} rubro={rubro} llena={visto || !disponible} />
        ))}
      </ul>
    </section>
  );
}
