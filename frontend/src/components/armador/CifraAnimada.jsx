import { fmt } from '../../api';
import { useContador } from '../../hooks/useContador';
import { TOTAL_MS, curvaBezier } from '../../lib/motion';

const CONTEO = { formato: fmt, duracion: TOTAL_MS, curva: curvaBezier(0.2, 0.8, 0.2, 1), retomar: true };

export default function CifraAnimada({ valor }) {
  const nodo = useContador(valor, CONTEO);
  return (
    <>
      <span aria-hidden="true" data-cifra>$<span ref={nodo}>{fmt(valor)}</span></span>
      <span className="sr-only" aria-live="polite" aria-atomic="true">${fmt(valor)}</span>
    </>
  );
}
