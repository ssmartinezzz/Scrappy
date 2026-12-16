import { useState } from 'react';
import { ChevronDown } from 'lucide-react';
import { agruparPromos } from '../lib/promos';
import MedioPagoIcon from './MedioPagoIcon';

const GRUPOS_VISIBLES = 4;

function Detalle({ medio, conIcono }) {
  const redes = medio.redes.join(', ');
  if (!conIcono && !redes && !medio.condicion) return null;
  return (
    <li className="promo-medio">
      {conIcono && <MedioPagoIcon medio={medio.nombre} size={22} />}
      <div className="promo-medio-cuerpo">
        {conIcono && (
          <div className="promo-medio-nombre">{medio.nombre}{redes && <span className="promo-redes"> · {redes}</span>}</div>
        )}
        {!conIcono && redes && <div className="promo-redes">{redes}</div>}
        {medio.condicion && <div className="promo-condicion">{medio.condicion}</div>}
      </div>
    </li>
  );
}

function Grupo({ grupo }) {
  const porMedio = grupo.tipo === 'descuento';
  return (
    <li className="promo-grupo">
      <div className="promo-cifra">{grupo.cifra}</div>
      <div className="promo-cuerpo">
        <div className="promo-titulo">
          {porMedio && <MedioPagoIcon medio={grupo.medios[0].nombre} size={22} />}
          <span>{grupo.titulo}</span>
        </div>
        <ul className="promo-medios">
          {grupo.medios.map(m => <Detalle key={m.nombre} medio={m} conIcono={!porMedio} />)}
        </ul>
      </div>
    </li>
  );
}

export default function PromosDetalle({ promos, cargando = false }) {
  const [expandido, setExpandido] = useState(false);
  const grupos = agruparPromos(promos);
  if (cargando) return <div className="detail-reserva detail-reserva-promos" aria-hidden="true" />;
  if (grupos.length === 0) return null;
  const total = grupos.reduce((suma, g) => suma + g.n, 0);
  const visibles = expandido ? grupos : grupos.slice(0, GRUPOS_VISIBLES);
  return (
    <section className="detail-seccion detail-tarde">
      <h3 className="detail-h">Cómo pagar</h3>
      <ul className="promo-grupos">
        {visibles.map(g => <Grupo key={g.clave} grupo={g} />)}
      </ul>
      {grupos.length > GRUPOS_VISIBLES && (
        <button type="button" className="promo-mas" aria-expanded={expandido}
                onClick={() => setExpandido(v => !v)}>
          {expandido ? 'Ver menos' : `Ver las ${total} promos`}
          <ChevronDown size={18} aria-hidden="true" className="promo-mas-ico" />
        </button>
      )}
    </section>
  );
}
