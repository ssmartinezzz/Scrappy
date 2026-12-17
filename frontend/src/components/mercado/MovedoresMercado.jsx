import { useMemo, useState } from 'react';
import { UMBRALES, moversDeVista, tituloDeMovers } from '../../lib/mercado';
import Seccion from './Seccion';

const LADOS = [
  { lado: 'baja', texto: 'Bajaron' },
  { lado: 'suben', texto: 'Subieron' },
];

function Lista({ clase, filas }) {
  if (!filas.length) return null;
  return (
    <ul className={`mer-lista ${clase}`}>
      {filas.map(f => (
        <li key={f.clave} className="mer-mover">
          <span className="mer-mover-nombre">{f.clave}<small>{f.tiendas}</small></span>
          <span className="mer-mover-pista"><span className="mer-mover-barra" style={{ width: `${f.ancho.toFixed(2)}%` }} /></span>
          <span className="mer-mover-valor">{f.cambio}</span>
        </li>
      ))}
    </ul>
  );
}

function Selector({ lado, onLado }) {
  return (
    <fieldset className="mer-lado" aria-label="Qué mostrar" data-lado={lado}>
      <span className="mer-pastilla" aria-hidden="true" />
      {LADOS.map(l => (
        <button key={l.lado} type="button" aria-pressed={lado === l.lado} onClick={() => onLado(l.lado)}>{l.texto}</button>
      ))}
    </fieldset>
  );
}

export default function MovedoresMercado({ vista, dias }) {
  const movers = useMemo(() => moversDeVista(vista), [vista]);
  const [elegido, setElegido] = useState(null);
  if (movers.total < UMBRALES.moversMinimos) return null;
  const dosLados = movers.bajan.length > 0 && movers.suben.length > 0;
  let lado = elegido ?? 'suben';
  if (!dosLados) lado = movers.suben.length ? 'suben' : 'baja';
  const { titulo, texto } = tituloDeMovers(movers, dias);

  return (
    <Seccion id="mer-movers" titulo={titulo} texto={texto}>
      <div className="mer-movers" data-lado={lado} data-elegido={elegido ?? undefined}>
        {dosLados && <Selector lado={lado} onLado={setElegido} />}
        <div className={`mer-listas${dosLados ? '' : ' mer-listas-uno'}`}>
          <Lista clase="mer-lista-baja" filas={movers.bajan} />
          <Lista clase="mer-lista-sube" filas={movers.suben} />
        </div>
      </div>
    </Seccion>
  );
}
