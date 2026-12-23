import { Check } from 'lucide-react';
import { compatibilidad } from '../../lib/pcArmada';

export default function Compatibilidad({ picks }) {
  const filas = compatibilidad(picks);
  if (filas.length === 0) return null;
  return (
    <section aria-labelledby="compatibilidad">
      <h2 id="compatibilidad" className="mb-[8px] text-[1.15rem] font-extrabold text-t1">Compatibilidad</h2>
      <ul className="m-0 flex list-none flex-col p-0">
        {filas.map(({ titulo, valor }) => (
          <li key={titulo} className="flex items-center gap-[12px] border-t border-border py-[12px] text-[.9rem] text-t1">
            <Check size={16} aria-hidden="true" className="shrink-0 text-success" />
            <span className="flex-1">{titulo}</span>
            <span className="font-bold">{valor}</span>
          </li>
        ))}
      </ul>
    </section>
  );
}
