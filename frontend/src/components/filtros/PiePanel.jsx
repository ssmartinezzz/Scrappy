import { plural } from '../../lib/filtros/texto';

export default function PiePanel({ resumen, total, puedeLimpiar, onLimpiar, onVer }) {
  return (
    <footer className="fil-pie">
      <span className="fil-resumen">{resumen}</span>
      <button type="button" className="fil-limpiar" onClick={onLimpiar} disabled={!puedeLimpiar}>Limpiar</button>
      <button type="button" className="fil-ver" onClick={onVer}>
        <span key={total} className="fil-total">Ver {plural(total, 'producto', 'productos')}</span>
      </button>
    </footer>
  );
}
