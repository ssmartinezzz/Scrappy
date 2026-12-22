import { useState } from 'react';
import { ChevronDown } from 'lucide-react';
import { numero } from '../../lib/filtros/texto';

export function Seccion({ titulo, children }) {
  return (
    <section className="fil-seccion">
      <h3>{titulo}</h3>
      {children}
    </section>
  );
}

export function Plegable({ titulo, resumen, children }) {
  const [abierto, setAbierto] = useState(false);
  return (
    <div className="fil-plegable">
      <button type="button" aria-expanded={abierto} onClick={() => setAbierto(!abierto)}>
        <span className="fil-plegable-titulo">{titulo}</span>
        <span className="fil-plegable-resumen">{resumen}</span>
        <ChevronDown size={18} aria-hidden="true" />
      </button>
      {abierto && <div className="fil-plegable-cuerpo">{children}</div>}
    </div>
  );
}

export function Segmentado({ etiqueta, opciones, valor, onElegir }) {
  return (
    <fieldset className="fil-segmentado" aria-label={etiqueta}>
      {opciones.map(o => (
        <button key={o.valor} type="button" aria-pressed={valor === o.valor} onClick={() => onElegir(o.valor)}>
          {o.etiqueta}
        </button>
      ))}
    </fieldset>
  );
}

export function Opciones({ opciones, elegidas, onElegir }) {
  return (
    <div className="fil-chips">
      {opciones.map(o => (
        <button key={o.valor} type="button" className="fil-chip" aria-pressed={elegidas.includes(o.valor)}
          onClick={() => onElegir(o.valor)}>{o.etiqueta}</button>
      ))}
    </div>
  );
}

export function Interruptor({ etiqueta, n, activo, onCambiar }) {
  return (
    <button type="button" role="switch" aria-checked={activo} className="fil-interruptor" onClick={onCambiar}>
      <span className="fil-fila-nombre">{etiqueta}</span>
      <span className="fil-fila-n">{numero(n)}</span>
      <span className="fil-palanca" aria-hidden="true"><span /></span>
    </button>
  );
}
