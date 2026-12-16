import { memo, useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { rutaOportunidades } from '../lib/oportunidades';
import { reduceMovimiento } from '../lib/motion';
import ProductCard from './ProductCard';

function useLimites(pistaRef, cantidad) {
  const [limites, setLimites] = useState({ antes: false, despues: false });
  const medir = useCallback(() => {
    const pista = pistaRef.current;
    if (!pista) return;
    setLimites({
      antes: pista.scrollLeft > 1,
      despues: pista.scrollLeft + pista.clientWidth < pista.scrollWidth - 1,
    });
  }, [pistaRef]);
  useEffect(() => {
    medir();
    window.addEventListener('resize', medir);
    return () => window.removeEventListener('resize', medir);
  }, [medir, cantidad]);
  return { limites, medir };
}

const OportunidadesSeccion = memo(function OportunidadesSeccion({
  senal, productos, total, rubro, segmentosStats, favoritoUrls, comparaUrls, onOpenDetail, onToggleComparar, onToggleFavorito,
}) {
  const pistaRef = useRef(null);
  const { limites, medir } = useLimites(pistaRef, productos.length);
  const idTitulo = `opo-${senal.badge}`;

  function mover(sentido) {
    const pista = pistaRef.current;
    pista?.scrollBy?.({ left: sentido * pista.clientWidth, behavior: reduceMovimiento() ? 'auto' : 'smooth' });
  }

  return (
    <section className="opo-seccion opo-senal" aria-labelledby={idTitulo}>
      <div className="opo-seccion-texto">
        <h2 id={idTitulo} className="opo-h2">{senal.titulo}</h2>
        <p className="opo-frase">{senal.frase}</p>
      </div>
      <Link
        className="opo-ver"
        to={rutaOportunidades(rubro, senal.badge)}
        aria-label={`Ver los ${total.toLocaleString('es-AR')} de ${senal.titulo}`}
      >Ver los {total.toLocaleString('es-AR')}</Link>
      <div className="opo-flechas">
        <button type="button" className="opo-flecha" aria-label={`Anteriores de ${senal.titulo}`}
                disabled={!limites.antes} onClick={() => mover(-1)}><ChevronLeft size={20} aria-hidden="true" /></button>
        <button type="button" className="opo-flecha" aria-label={`Siguientes de ${senal.titulo}`}
                disabled={!limites.despues} onClick={() => mover(1)}><ChevronRight size={20} aria-hidden="true" /></button>
      </div>
      <ul className="opo-fila" ref={pistaRef} onScroll={medir}>
        {productos.map(p => (
          <li key={p.url} className="opo-fila-item">
            <ProductCard
              product={p}
              segmentoStats={segmentosStats?.[p.ml?.segmento]}
              isInComparar={comparaUrls.has(p.url)}
              isFavorito={favoritoUrls.has(p.url)}
              onOpenDetail={onOpenDetail}
              onToggleComparar={onToggleComparar}
              onToggleFavorito={onToggleFavorito}
              senal={senal.badge}
            />
          </li>
        ))}
      </ul>
    </section>
  );
});

export default OportunidadesSeccion;
