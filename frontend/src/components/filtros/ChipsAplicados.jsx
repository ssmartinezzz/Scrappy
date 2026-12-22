import { X } from 'lucide-react';

export default function ChipsAplicados({ chips, pastelDe, onQuitar }) {
  return (
    <ul className="fil-aplicados">
      {chips.map(c => (
        <li key={c.id}>
          <button type="button" className="fil-aplicado" style={{ '--pastel': pastelDe(c) }}
            aria-label={`Quitar ${c.texto}`} onClick={() => onQuitar(c.accion)}>
            {c.texto}
            <X size={14} aria-hidden="true" />
          </button>
        </li>
      ))}
    </ul>
  );
}
