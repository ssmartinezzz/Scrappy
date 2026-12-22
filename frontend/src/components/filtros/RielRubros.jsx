import { iconoDeRubro } from './iconosRubro';
import { pastelDeRubro } from '../../lib/pasteles';
import { rubroLabel } from '../../lib/rubros';
import { capitalizar, numero } from '../../lib/filtros/texto';

export default function RielRubros({ arbol, activo, onRubro }) {
  const lugar = Math.max(0, arbol.findIndex(r => r.rubro === activo));
  return (
    <nav className="fil-riel" aria-label="Rubros">
      <div className="fil-riel-lista">
        <span className="fil-riel-fondo" style={{ transform: `translateY(${lugar * 100}%)` }} aria-hidden="true" />
        {arbol.map(({ rubro, n }) => {
          const Icono = iconoDeRubro(rubro);
          return (
            <button key={rubro} type="button" className="fil-riel-item" aria-pressed={rubro === activo}
              onClick={() => onRubro(rubro)}>
              <span className="fil-riel-icono" style={{ background: pastelDeRubro(rubro) }}>
                <Icono size={18} aria-hidden="true" />
              </span>
              <span className="fil-riel-nombre">{capitalizar(rubroLabel(rubro))}</span>
              <span className="fil-fila-n">{numero(n)}</span>
            </button>
          );
        })}
      </div>
    </nav>
  );
}
