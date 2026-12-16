import { reglaPrecio } from '../lib/reglaPrecio';
import { dinero } from '../lib/precioProducto';

function Leyenda({ stats }) {
  const etiqueta = stats.etiqueta;
  const base = Number.isFinite(stats.n) && stats.n > 0 ? `Lo habitual entre ${stats.n.toLocaleString('es-AR')} productos` : 'Lo habitual';
  return <p className="regla-leyenda">{etiqueta ? `${base} de ${etiqueta}` : base}</p>;
}

export default function ReglaPrecio({ precio, stats, size = 'card' }) {
  const regla = reglaPrecio(precio, stats);
  if (!regla) return null;
  const panel = size === 'panel';
  return (
    <div className={`regla regla-${size} regla-${regla.zona}`} style={{ '--pos': regla.pos }}>
      <div className="regla-pista" role="img" aria-label={regla.texto}>
        <span className="regla-banda" />
        <span className="regla-cursor"><span className="regla-punto" /></span>
      </div>
      {panel && (
        <div className="regla-escala" aria-hidden="true">
          <span>{dinero(stats.q1)}</span>
          <span>{dinero(stats.q3)}</span>
        </div>
      )}
      {panel && <Leyenda stats={stats} />}
    </div>
  );
}
