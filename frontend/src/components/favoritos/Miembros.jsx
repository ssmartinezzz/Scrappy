import { precioTexto } from '../../lib/guardados';
import { OutfitCollage } from '../ui/outfit-collage';

export default function Miembros({ id, entrada, onAbrir }) {
  return (
    <section id={id} className="fav-miembros" aria-label={`${entrada.partes} de ${entrada.nombre}`}>
      {entrada.miembros.map(m => (
        <button key={m.url ?? m.nombre} type="button" className="fav-miembro" onClick={() => onAbrir(m)}>
          <span className="fav-miembro-foto"><OutfitCollage members={[m]} /></span>
          <span className="fav-miembro-datos">
            <span className="fav-miembro-nombre">{m.nombre || m.sitio}</span>
            <span className="fav-meta">{[precioTexto(m.precio), m.sitio].filter(Boolean).join(', ')}</span>
          </span>
        </button>
      ))}
    </section>
  );
}
