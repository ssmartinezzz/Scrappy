import { pesos } from '../../lib/indices';
import { marcasDePrecios } from '../../lib/mercado';
import CajaDePrecios from './CajaDePrecios';

export default function RangosDePrecio({ filas, dominio, seleccionada, hayMas, todas, onTodas }) {
  const marcas = marcasDePrecios(dominio);
  return (
    <div className="mer-rangos">
      <div className="mer-eje" aria-hidden="true">
        {marcas.map(m => <span key={m.valor} className="mer-eje-marca" style={{ '--x': m.pos.toFixed(3) }}>{m.texto}</span>)}
      </div>
      <div className="mer-rangos-filas">
        <div className="mer-rangos-lineas" aria-hidden="true">
          {marcas.map(m => <span key={m.valor} className="mer-rangos-linea" style={{ '--x': m.pos.toFixed(3) }} />)}
        </div>
        {filas.map(f => (
          <div key={f.categoria} className="mer-rango" data-activa={f.categoria === seleccionada}>
            <span className="mer-rango-nombre">{f.categoria}</span>
            <CajaDePrecios precios={f.precios} dominio={dominio} />
            <span className="mer-rango-valor">{pesos(f.precios.p50)}</span>
          </div>
        ))}
      </div>
      <div className="sr-only">
        <table>
          <caption>Precio de los productos por categoría</caption>
          <thead>
            <tr><th scope="col">Categoría</th><th scope="col">Lo normal</th><th scope="col">El del medio</th></tr>
          </thead>
          <tbody>
            {filas.map(f => (
              <tr key={f.categoria}>
                <th scope="row">{f.categoria}</th>
                <td>{pesos(f.precios.p25)} a {pesos(f.precios.p75)}</td>
                <td>{pesos(f.precios.p50)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {hayMas && (
        <button type="button" className="mer-enlace mer-rangos-mas" aria-expanded={todas} onClick={onTodas}>
          {todas ? 'Ver menos categorías' : 'Ver todas las categorías'}
        </button>
      )}
    </div>
  );
}
