import { useRef } from 'react';
import { Search, X } from 'lucide-react';
import { useMediaQuery } from '../../hooks/useMediaQuery';

export default function Buscador({ etiqueta, ejemplo, tipos, texto, onTexto, onBorrar }) {
  const campo = useRef(null);
  const ancho = useMediaQuery('(min-width: 900px)');
  return (
    <div className="pic-buscar">
      <Search size={18} aria-hidden="true" />
      <input ref={campo} type="search" className="pic-buscar-input" aria-label={etiqueta} placeholder={ancho && tipos ? `${ejemplo}: ${tipos}` : ejemplo}
        value={texto} onChange={e => onTexto(e.target.value)} />
      {texto && (
        <button type="button" className="pic-buscar-borrar" aria-label="Vaciar el buscador"
          onClick={() => { onBorrar(); campo.current.focus(); }}>
          <X size={18} aria-hidden="true" />
        </button>
      )}
    </div>
  );
}
