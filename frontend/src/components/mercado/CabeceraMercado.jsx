import { X } from 'lucide-react';
import { useContador } from '../../hooks/useContador';
import { rubroLabel } from '../../lib/rubros';

const PERIODOS = [
  { dias: 7, texto: '7 días' },
  { dias: 30, texto: '30 días' },
];

const LINEAS_TITULO = ['a', 'b'];
const LINEAS_TEXTO = ['a', 'b', 'c'];

function Cifra({ texto, valor }) {
  const nodo = useContador(valor);
  return <span className="mer-cifra" ref={nodo}>{texto}</span>;
}

function Titular({ titulo, texto, esqueleto, atenuado }) {
  if (!titulo) {
    return esqueleto ? (
      <>
        <div className="mer-titulo" aria-hidden="true">
          {LINEAS_TITULO.map(l => <div key={l} className="mer-esq-bloque mer-esq-titulo" />)}
        </div>
        <div className="mer-texto" aria-hidden="true">
          {LINEAS_TEXTO.map(l => <div key={l} className="mer-esq-bloque mer-esq-texto" />)}
        </div>
      </>
    ) : null;
  }
  return (
    <>
      <h1 className={`mer-titulo${atenuado ? ' mer-atenuado' : ''}`} tabIndex={-1}>
        {titulo.antes}
        {titulo.cifra && <Cifra texto={titulo.cifra} valor={titulo.valor} />}
        {titulo.despues}
      </h1>
      {texto && <p className={`mer-texto${atenuado ? ' mer-atenuado' : ''}`}>{texto}</p>}
    </>
  );
}

export default function CabeceraMercado({ rubro, dias, onDias, onQuitarRubro, titulo, texto, esqueleto, atenuado }) {
  return (
    <header className="mer-cab">
      {rubro ? (
        <button type="button" className="mer-chip" onClick={onQuitarRubro} aria-label={`Quitar el filtro ${rubroLabel(rubro)}`}>
          {rubroLabel(rubro)}
          <X size={18} aria-hidden="true" />
        </button>
      ) : (
        <p className="mer-etiqueta">Análisis de mercado</p>
      )}
      <fieldset className="mer-periodo" aria-label="Período">
        {PERIODOS.map(p => (
          <button key={p.dias} type="button" aria-pressed={dias === p.dias} onClick={() => onDias(p.dias)}>{p.texto}</button>
        ))}
      </fieldset>
      <Titular titulo={titulo} texto={texto} esqueleto={esqueleto} atenuado={atenuado} />
    </header>
  );
}
