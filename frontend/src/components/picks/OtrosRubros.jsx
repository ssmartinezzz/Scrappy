import { pastelDeRubro } from '../../lib/pasteles';
import { fotoDeCategoria } from '../../lib/picks';
import AtajosTipo from './AtajosTipo';
import FotoPick from './FotoPick';

const ANCHO_ATAJOS = 172;

export default function OtrosRubros({ resultados, onAbrir }) {
  return (
    <ul className="pic-otros">
      {resultados.map(({ cat, tipos, rubro }) => (
        <li key={`${rubro.key}/${cat.categoria}`} className="pic-otro pic-funde" style={{ '--pastel': pastelDeRubro(rubro.key) }}>
          <div className="pic-otro-placa"><FotoPick url={fotoDeCategoria(cat)} sizes="72px" /></div>
          <div className="pic-otro-datos">
            <button type="button" className="pic-abrir pic-otro-nombre" onClick={() => onAbrir(rubro.key, cat.categoria)}>
              {cat.categoria} en {rubro.label}
            </button>
            {tipos.length > 0 && (
              <AtajosTipo categoria={cat.categoria} destacados={tipos} ancho={ANCHO_ATAJOS}
                subs={cat.subCategorias.filter(s => tipos.includes(s.valor))}
                onElegir={sub => onAbrir(rubro.key, cat.categoria, sub)} />
            )}
          </div>
        </li>
      ))}
    </ul>
  );
}
