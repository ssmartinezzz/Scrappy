import { losQueEntran } from '../../lib/picks';
import FotoPick from '../picks/FotoPick';

const ANCHO_ATAJOS = 250;

export function RubroCard({ titulo, foto, detalle, pastel, atajos, onAbrir, onAtajo }) {
  const entran = atajos.slice(0, losQueEntran(atajos, ANCHO_ATAJOS, 0));
  return (
    <div className="pic-rubro" style={{ '--pastel': pastel }}>
      <div className="pic-rubro-placa"><FotoPick url={foto} sizes="300px" /></div>
      <h2 className="pic-rubro-titulo">
        <button type="button" className="pic-abrir" onClick={onAbrir}>{titulo}</button>
      </h2>
      <p className="pic-rubro-detalle">{detalle}</p>
      <div className="pic-atajos">
        {entran.map(categoria => (
          <button key={categoria} type="button" className="pic-atajo" onClick={() => onAtajo(categoria)}>
            <span className="pic-atajo-nombre">{categoria}</span>
          </button>
        ))}
      </div>
    </div>
  );
}
