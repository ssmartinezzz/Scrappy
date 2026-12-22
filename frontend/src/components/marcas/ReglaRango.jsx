import { rangoPrecios } from '../../lib/reglaRango';
import { dinero } from '../../lib/precioProducto';

function descripcion(minimo, maximo, mediana) {
  const medio = mediana > 0 ? `, en el medio ${dinero(mediana)}` : '';
  return `Precios de ${dinero(minimo)} a ${dinero(maximo)}${medio}`;
}

function Valor({ titulo, valor, className = '' }) {
  return (
    <span className={`mar-valor ${className}`}>
      <span className="mar-valor-titulo">{titulo}</span>
      <strong>{dinero(valor)}</strong>
    </span>
  );
}

export default function ReglaRango({ minimo, maximo, mediana, grande = false }) {
  const rango = rangoPrecios(minimo, maximo, mediana);
  if (!rango) return null;
  const { desde, hasta, medio } = rango;
  const centro = medio ?? (desde + hasta) / 2;

  return (
    <span className={`mar-rango${grande ? ' mar-rango-grande' : ''}`}>
      <span className="mar-regla" role="img" aria-label={descripcion(minimo, maximo, mediana)}>
        <span className="mar-regla-tramo" style={{ left: `${desde}%`, width: `${hasta - desde}%` }} />
        {medio !== null && <span className="mar-regla-marca" style={{ left: `${medio}%` }} />}
      </span>
      {grande && (
        <span className="mar-valores" aria-hidden="true"
          style={{ '--desde': `${desde}%`, '--medio': `${centro}%`, '--hasta': `${hasta}%` }}>
          <Valor titulo="Desde" valor={minimo} className="mar-valor-inicio" />
          {medio !== null && <Valor titulo="En el medio" valor={mediana} className="mar-valor-medio" />}
          <Valor titulo="Hasta" valor={maximo} className="mar-valor-fin" />
        </span>
      )}
    </span>
  );
}
