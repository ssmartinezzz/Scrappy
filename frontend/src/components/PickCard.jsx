import { TIPO_META } from '../lib/colors';
import { pastelDeTipo } from '../lib/pasteles';
import { dinero } from '../lib/precioProducto';
import FotoPick from './picks/FotoPick';

const DIFERENCIA_MINIMA = 5;

function bajoElMedio(precio, mediana) {
  const comparable = mediana > 0 && precio > 0;
  const pct = comparable ? Math.round((mediana - precio) / mediana * 100) : 0;
  return pct > DIFERENCIA_MINIMA ? pct : 0;
}

export default function PickCard({ pick, mediana, onClick }) {
  const tipo = TIPO_META[pick.tipo] ? pick.tipo : 'valor';
  const pct = bajoElMedio(pick.precioUnitario ?? pick.precio, mediana);

  return (
    <button type="button" className="pic-producto" onClick={() => onClick(pick)}>
      <span className="pic-placa">
        <FotoPick url={pick.img} sizes="300px" />
        <span className="pic-etiqueta" style={{ '--pastel': pastelDeTipo(tipo) }}>{TIPO_META[tipo].label}</span>
      </span>
      <span className="pic-producto-nombre">{pick.nombre}</span>
      <span className="pic-producto-precio">{dinero(pick.precio)}</span>
      {pick.esPack && (
        <span className="pic-producto-dato">Pack x{pick.cantidadUnidades}, {dinero(pick.precioUnitario)} c/u</span>
      )}
      {pct > 0 && <span className="pic-producto-baja">{pct} % bajo el medio</span>}
      <span className="pic-producto-dato">{pick.sitio}</span>
    </button>
  );
}
