import { Link } from 'react-router-dom';
import { rutaOportunidades } from '../../lib/oportunidades';
import {
  entero, leyendaDeDescuentos, minimoDeTiendas, partesDeDescuentos, tiendasDeDescuentos, tituloDeDescuentos,
} from '../../lib/mercado';
import Seccion from './Seccion';

function Tiendas({ descuentos, rubro }) {
  const tiendas = tiendasDeDescuentos(descuentos);
  if (!tiendas.length) return null;
  return (
    <div className="mer-tiendas">
      <div className="mer-seccion-texto">
        <h3 className="mer-h3">Dónde hay más descuentos confirmados</h3>
        <p className="mer-frase">Sobre el total de precios tachados de cada tienda. Sólo tiendas con {entero(minimoDeTiendas(rubro))} o más.</p>
      </div>
      <ul className="mer-tiendas-lista">
        {tiendas.map(t => (
          <li key={t.clave} className="mer-tienda">
            <span className="mer-tienda-fila"><span>{t.nombre}</span><span>{t.texto}</span></span>
            <span className="mer-tienda-barra" style={{ width: `${t.ancho.toFixed(2)}%` }} />
          </li>
        ))}
      </ul>
    </div>
  );
}

export default function DescuentosMercado({ vista, rubro }) {
  const d = vista?.descuentos;
  if (!d || !d.tachados) return null;
  const { titulo, texto } = tituloDeDescuentos(d);

  return (
    <Seccion id="mer-descuentos" titulo={titulo} texto={texto}>
      <div className="mer-descuentos-barra" aria-hidden="true">
        {partesDeDescuentos(d).map(p => <span key={p.tipo} data-tipo={p.tipo} style={{ width: `${p.ancho.toFixed(3)}%` }} />)}
      </div>
      <ul className="mer-leyenda-desc">
        {leyendaDeDescuentos(d).map(l => (
          <li key={l.tipo}>
            <span className="mer-punto-cuadro" data-tipo={l.tipo} aria-hidden="true" />
            <span><strong>{entero(l.n)}</strong> {l.texto}</span>
          </li>
        ))}
      </ul>
      <Tiendas descuentos={d} rubro={rubro} />
      <div className="mer-acciones">
        {d.confirmados > 0 && (
          <Link className="mer-boton" to={rutaOportunidades(rubro, 'verified_deal')}>Ver los {entero(d.confirmados)} confirmados</Link>
        )}
        {d.enMinimo > 0 && (
          <Link className="mer-enlace" to={rutaOportunidades(rubro, 'all_time_low')}>Ver {entero(d.enMinimo)} productos en su precio más bajo</Link>
        )}
      </div>
    </Seccion>
  );
}
