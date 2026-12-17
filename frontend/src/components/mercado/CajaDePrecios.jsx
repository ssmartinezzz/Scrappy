import { cajaDePrecios } from '../../lib/mercado';

export default function CajaDePrecios({ precios, dominio, children }) {
  const { linea, caja, mediana } = cajaDePrecios(precios, dominio);
  const estilo = {
    '--a1': linea.a.toFixed(3), '--w1': linea.w.toFixed(3),
    '--a2': caja.a.toFixed(3), '--w2': caja.w.toFixed(3),
    '--m': mediana.toFixed(3),
  };
  return (
    <span className="mer-caja" style={estilo} aria-hidden="true">
      <span className="mer-caja-linea" />
      <span className="mer-caja-cuerpo" />
      <span className="mer-caja-mediana" />
      {children}
    </span>
  );
}
