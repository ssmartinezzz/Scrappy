import { ChevronLeft, ChevronRight } from 'lucide-react';
import { useCarrusel } from '../hooks/useCarrusel';
import { escalon } from '../lib/motion';

const numero = n => n.toLocaleString('es-AR');

function lugarDe(indice, visibles, total) {
  if (visibles <= 1) return `${numero(indice + 1)} de ${numero(total)}`;
  return `${numero(indice + 1)} a ${numero(indice + visibles)} de ${numero(total)}`;
}

export default function CategoryPicksCarousel({ title, items, renderItem, className, trailing, total, posicion }) {
  const { viewportRef, eventos, irA, indice, visibles } = useCarrusel(items.length, posicion);
  const totalReal = Math.max(total ?? 0, items.length);
  const hayAntes = indice > 0;
  const hayDespues = indice + visibles < items.length;
  const anterior = () => irA(indice - visibles);
  const siguiente = () => irA(indice + visibles);
  const centinelaEn = Math.max(0, items.length - 1 - visibles);

  const conTeclado = e => {
    if (e.key === 'ArrowLeft' && hayAntes) { e.preventDefault(); anterior(); }
    if (e.key === 'ArrowRight' && hayDespues) { e.preventDefault(); siguiente(); }
  };

  return (
    <div className={['picks-carousel', className].filter(Boolean).join(' ')}>
      <section className="picks-carousel-viewport" aria-roledescription="carrusel" aria-label={title}
        tabIndex={0} ref={viewportRef} onKeyDown={conTeclado} {...eventos}>
        <div className="picks-carousel-track">
          {items.map((item, i) => (
            <div key={item.key ?? item.url} className="picks-carousel-item celda-entra" style={{ '--i': escalon(i) }}>
              {renderItem(item, i)}
              {i === centinelaEn && trailing}
            </div>
          ))}
        </div>
      </section>
      <div className="picks-carousel-pie">
        <div className="picks-carousel-barra" aria-hidden="true">
          <span style={{ '--avance': (indice + visibles) / totalReal }} />
        </div>
        <p className="picks-carousel-lugar" role="status">{lugarDe(indice, visibles, totalReal)}</p>
        <div className="picks-carousel-flechas">
          <button type="button" className="picks-carousel-flecha" aria-label="Anterior" disabled={!hayAntes} onClick={anterior}>
            <ChevronLeft size={20} aria-hidden="true" />
          </button>
          <button type="button" className="picks-carousel-flecha picks-carousel-flecha-p" aria-label="Siguiente" disabled={!hayDespues} onClick={siguiente}>
            <ChevronRight size={20} aria-hidden="true" />
          </button>
        </div>
      </div>
    </div>
  );
}
