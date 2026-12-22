import { ChevronLeft } from 'lucide-react';

export default function Volver({ destino, onVolver }) {
  return (
    <button type="button" className="mar-volver pic-volver" onClick={onVolver}>
      <ChevronLeft size={16} aria-hidden="true" /><span className="sr-only">Volver a</span> {destino}
    </button>
  );
}
