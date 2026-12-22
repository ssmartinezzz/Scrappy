import { Check } from 'lucide-react';
import { numero } from '../../lib/filtros/texto';

export default function FilaCheck({ nombre, detalle, n, marcada, onAlternar }) {
  return (
    <label className={marcada ? 'fil-fila fil-fila-marcada' : 'fil-fila'}>
      <span className="fil-casilla">
        <input type="checkbox" checked={marcada} onChange={onAlternar} />
        {marcada && <Check className="fil-tilde" size={14} strokeWidth={3} aria-hidden="true" />}
      </span>
      <span className="fil-fila-nombre">{nombre}{detalle && <small> en {detalle}</small>}</span>
      <span className="fil-fila-n">{numero(n)}</span>
    </label>
  );
}
