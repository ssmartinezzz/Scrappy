import { iconoDeRubro } from './iconosRubro';
import { pastelDeRubro } from '../../lib/pasteles';
import { rubroLabel } from '../../lib/rubros';
import { capitalizar, numero } from '../../lib/filtros/texto';

export default function AzulejosRubro({ arbol, elegidas, onRubro }) {
  return (
    <div className="fil-azulejos">
      {arbol.map(({ rubro, n, categorias }) => {
        const Icono = iconoDeRubro(rubro);
        const marcadas = categorias.filter(c => elegidas.includes(c.categoria)).length;
        return (
          <button key={rubro} type="button" className="fil-azulejo" style={{ '--pastel': pastelDeRubro(rubro) }}
            onClick={() => onRubro(rubro)}>
            <Icono size={22} aria-hidden="true" />
            <span className="fil-azulejo-nombre">{capitalizar(rubroLabel(rubro))}</span>
            <span className="fil-azulejo-n">{numero(n)}</span>
            {marcadas > 0 && <span className="fil-insignia">{marcadas}</span>}
          </button>
        );
      })}
    </div>
  );
}
