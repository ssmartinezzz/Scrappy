import { useEffect, useRef } from 'react';
import { RUBROS } from '../lib/rubros';

export default function RubroChips({ rubro, onElegir }) {
  const filaRef = useRef(null);
  useEffect(() => {
    const fila = filaRef.current;
    const activo = fila?.querySelector('[aria-pressed="true"]');
    if (!activo) return;
    const caja = fila.getBoundingClientRect();
    const chip = activo.getBoundingClientRect();
    fila.scrollLeft += chip.left + chip.width / 2 - (caja.left + caja.width / 2);
  }, [rubro]);

  return (
    <fieldset className="opo-chips" aria-label="Rubro" ref={filaRef}>
      {RUBROS.map(r => (
        <button
          key={r.key}
          type="button"
          className={`opo-chip${rubro === r.key ? ' activo' : ''}`}
          aria-pressed={rubro === r.key}
          onClick={() => onElegir(r.key)}
        >{r.label}</button>
      ))}
    </fieldset>
  );
}
