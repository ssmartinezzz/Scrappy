import { useVisibleUnaVez } from '../../hooks/useVisibleUnaVez';
import { destacadasDeSemanas, escalaDeSemanas, tituloDeSemanas } from '../../lib/mercado';
import Seccion from './Seccion';

function Semana({ semana, escala, destacada, resalta }) {
  return (
    <div className="mer-semana" data-destacada={destacada} data-resalta={resalta} style={{ '--c': semana.columna }}>
      <span className="mer-sem-lado mer-sem-arriba" style={{ '--v': semana.suben / escala.arriba }}>
        <span className="mer-sem-cifra">{semana.suben}</span>
        <span className="mer-sem-barra" />
      </span>
      <span className="mer-sem-lado mer-sem-abajo" style={{ '--v': semana.bajan / escala.abajo }}>
        <span className="mer-sem-cifra">{semana.bajan}</span>
        <span className="mer-sem-barra" />
      </span>
      <span className="mer-sem-fecha">{semana.etiqueta}</span>
    </div>
  );
}

export default function SemanasMercado({ semanas }) {
  const { titulo, texto } = tituloDeSemanas(semanas);
  const escala = escalaDeSemanas(semanas);
  const destacadas = destacadasDeSemanas(semanas);
  const resalta = destacadas.size < semanas.length;
  const { ref, visto: visible, disponible } = useVisibleUnaVez();
  const visto = visible || !disponible;

  return (
    <Seccion id="mer-semanas" titulo={titulo} texto={texto}>
      <div className="mer-semanas" aria-hidden="true" ref={ref} data-visto={visto} style={{ '--arriba': escala.arriba, '--abajo': escala.abajo }}>
        {semanas.map(s => (
          <Semana key={s.fin} semana={s} escala={escala} destacada={destacadas.has(s.fin)} resalta={resalta} />
        ))}
      </div>
      <ul className="sr-only">
        {semanas.map(s => (
          <li key={s.fin}>Semana del {s.etiqueta}: subieron {s.suben} de cada 100 productos y bajaron {s.bajan}.</li>
        ))}
      </ul>
    </Seccion>
  );
}
