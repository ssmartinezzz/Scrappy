import { fmt } from '../../api';
import { fotoDeCategoria } from '../../lib/picks';
import { dinero } from '../../lib/precioProducto';
import AtajosTipo from './AtajosTipo';
import FotoPick from './FotoPick';

export default function TarjetaCategoria({ cat, tipos, conSubs, anchoAtajos, onAbrir }) {
  return (
    <div className="pic-tile">
      <div className="pic-placa"><FotoPick url={fotoDeCategoria(cat)} sizes="(min-width: 768px) 300px, 96px" /></div>
      <div className="pic-tile-datos">
        <div className="pic-tile-fila">
          <h2 className="pic-tile-nombre">
            <button type="button" className="pic-abrir" onClick={() => onAbrir(cat.categoria)}>{cat.categoria}</button>
          </h2>
          <span className="pic-tile-cuenta">{fmt(cat.count || 0)}<span className="sr-only"> productos</span></span>
        </div>
        {cat.mediana > 0 && (
          <p className="pic-tile-precio">Precio del medio <strong>{dinero(cat.mediana)}</strong></p>
        )}
        {conSubs && (
          <AtajosTipo categoria={cat.categoria} subs={cat.subCategorias} destacados={tipos} ancho={anchoAtajos}
            onElegir={sub => onAbrir(cat.categoria, sub)} />
        )}
      </div>
    </div>
  );
}
