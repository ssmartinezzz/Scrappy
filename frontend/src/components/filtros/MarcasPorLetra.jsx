import { useState } from 'react';
import FilasMarcas from './FilasMarcas';
import { LETRAS } from '../../lib/filtros/marcas';

export default function MarcasPorLetra({ indice, elegidas, onAlternar }) {
  const [elegida, setElegida] = useState(null);
  const letra = indice.has(elegida) ? elegida : indice.keys().next().value;
  return (
    <section className="fil-grupo">
      <h4>Todas, de la A a la Z</h4>
      <div className="fil-letras">
        {LETRAS.filter(l => l !== '#' || indice.has(l)).map(l => (
          <button key={l} type="button" className="fil-letra" aria-pressed={l === letra}
            disabled={!indice.has(l)} onClick={() => setElegida(l)}>{l}</button>
        ))}
      </div>
      <div className="fil-resultados">
        <FilasMarcas marcas={indice.get(letra) ?? []} elegidas={elegidas} onAlternar={onAlternar} />
      </div>
    </section>
  );
}
