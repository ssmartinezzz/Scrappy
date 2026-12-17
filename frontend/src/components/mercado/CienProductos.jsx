import { useMemo } from 'react';
import { useVisibleUnaVez } from '../../hooks/useVisibleUnaVez';
import { leyendaDeCien, puntosDeCien, repartoDeCien, tituloDeCien } from '../../lib/mercado';
import Seccion from './Seccion';

export default function CienProductos({ vista, dias }) {
  const { titulo, texto } = tituloDeCien({ vista, dias });
  const reparto = useMemo(() => repartoDeCien(vista), [vista]);
  const puntos = useMemo(() => puntosDeCien(reparto), [reparto]);
  const leyenda = leyendaDeCien(vista, reparto);
  const { ref, visto: visible, disponible } = useVisibleUnaVez();
  const visto = visible || !disponible;

  return (
    <Seccion id="mer-cien" titulo={titulo} texto={texto}>
      <div className="mer-puntos" aria-hidden="true" ref={ref} data-visto={visto}>
        {puntos.map(p => (
          <span key={p.id} className="mer-punto-cien" data-tipo={p.tipo} style={{ '--c': p.columna }} />
        ))}
      </div>
      <ul className="mer-leyenda">
        {leyenda.map(l => (
          <li key={l.tipo}>
            <span className="mer-punto-cuadro" data-tipo={l.tipo} aria-hidden="true" />
            <span><strong>{l.fuerte}</strong>{l.resto}</span>
          </li>
        ))}
      </ul>
    </Seccion>
  );
}
