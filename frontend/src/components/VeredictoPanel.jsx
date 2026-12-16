import { BADGE_LABELS, sinEmoji } from '../lib/colors';
import { deSenal } from '../lib/veredicto';
import ReglaPrecio from './ReglaPrecio';

const SIN_SENAL = 'Todavía no hay historial suficiente para recomendar';

export default function VeredictoPanel({ precio, stats, recomendacion, veredictoCard, otrosBadges }) {
  const { data, loading } = recomendacion;
  const senal = deSenal(data?.senal);
  const titulo = senal ?? veredictoCard;
  let frase = SIN_SENAL;
  if (senal) frase = data.mensaje;
  else if (loading) frase = 'Analizando el precio...';
  const adicionales = otrosBadges.filter(b => BADGE_LABELS[b]);
  return (
    <section className="detail-veredicto">
      {titulo && <h3 className="detail-veredicto-titulo" style={{ color: titulo.color }}>{titulo.etiqueta}</h3>}
      {frase && <p className="detail-veredicto-texto">{frase}</p>}
      <ReglaPrecio precio={precio} stats={stats} size="panel" />
      {adicionales.length > 0 && (
        <ul className="detail-chips">
          {adicionales.map(b => <li key={b} className={`badge-ml badge-${b}`}>{sinEmoji(BADGE_LABELS[b])}</li>)}
        </ul>
      )}
    </section>
  );
}
