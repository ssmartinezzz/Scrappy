import { useState } from 'react';
import FilaCheck from './FilaCheck';

export default function GruposMoviles({ grupos, elegidas, onAlternar }) {
  const [elegido, setElegido] = useState(grupos[0]?.grupo);
  const grupo = grupos.find(g => g.grupo === elegido) ?? grupos[0];
  if (!grupo) return null;
  return (
    <>
      {grupos.length > 1 && (
        <div className="fil-pestanas">
          {grupos.map(g => (
            <button key={g.grupo} type="button" className="fil-pestana" aria-pressed={g.grupo === grupo.grupo}
              onClick={() => setElegido(g.grupo)}>{g.corto}</button>
          ))}
        </div>
      )}
      <section className="fil-grupo">
        <h4>{grupo.grupo}</h4>
        {grupo.categorias.map(c => (
          <FilaCheck key={c.categoria} nombre={c.categoria} n={c.n} marcada={elegidas.includes(c.categoria)}
            onAlternar={() => onAlternar(c.categoria)} />
        ))}
      </section>
    </>
  );
}
