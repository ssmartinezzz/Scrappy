import { precioTexto } from '../../lib/guardados';

export default function Precio({ entrada, className = '' }) {
  const precio = precioTexto(entrada.precio);
  if (!precio) return null;
  return (
    <span className={`fav-precio ${className}`}>
      <strong>{precio}</strong>
      {entrada.precioOrig && (
        <span className="fav-antes">
          <s>{precioTexto(entrada.precioOrig)}</s>
          {entrada.descuento && <b>-{entrada.descuento}%</b>}
        </span>
      )}
    </span>
  );
}
