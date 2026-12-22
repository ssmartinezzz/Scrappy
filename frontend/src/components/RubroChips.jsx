import { useEffect, useRef } from 'react';
import { RUBROS } from '../lib/rubros';
import { DESLIZA_MS, VIAJE_CURVA, reduceMovimiento } from '../lib/motion';

function lugarDe(chip) {
  return { x: chip.offsetLeft, y: chip.offsetTop, ancho: chip.offsetWidth };
}

function deslizar(chip, antes) {
  const ahora = lugarDe(chip);
  if (typeof chip.animate !== 'function' || reduceMovimiento()) return;
  chip.animate([
    { transform: `translate(${antes.x - ahora.x}px, ${antes.y - ahora.y}px)`, width: `${antes.ancho}px` },
    { transform: 'none', width: `${ahora.ancho}px` },
  ], { duration: DESLIZA_MS, easing: VIAJE_CURVA, pseudoElement: '::before' });
}

export default function RubroChips({ rubro, onElegir, opciones = RUBROS, desliza = false }) {
  const filaRef = useRef(null);
  const previo = useRef(null);
  useEffect(() => {
    const fila = filaRef.current;
    const activo = fila?.querySelector('[aria-pressed="true"]');
    if (!activo) return;
    if (desliza && previo.current) deslizar(activo, previo.current);
    previo.current = lugarDe(activo);
    const caja = fila.getBoundingClientRect();
    const chip = activo.getBoundingClientRect();
    fila.scrollLeft += chip.left + chip.width / 2 - (caja.left + caja.width / 2);
  }, [rubro, desliza]);

  return (
    <fieldset className={`opo-chips${desliza ? ' opo-chips-desliza' : ''}`} aria-label="Rubro" ref={filaRef}>
      {opciones.map(r => (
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
