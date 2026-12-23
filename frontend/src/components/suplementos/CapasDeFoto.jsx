import { useRef } from 'react';
import { useAlTerminarAnimacion } from '../../hooks/useAlTerminarAnimacion';

function Capa({ sale, entra, espera, onEntro, onSalio, children }) {
  const nodo = useRef(null);
  useAlTerminarAnimacion(nodo, sale, onSalio);
  return (
    <div
      ref={nodo}
      className={sale ? 'sup-foto absolute inset-0' : 'sup-foto h-full w-full'}
      data-sale={sale ? '' : undefined}
      data-entra={entra}
      style={entra && espera ? { '--sup-espera': `${espera}ms` } : undefined}
      aria-hidden={sale || undefined}
      onAnimationEnd={entra ? evento => evento.target === evento.currentTarget && onEntro() : undefined}
    >
      {children}
    </div>
  );
}

export default function CapasDeFoto({ url, actual, dibujar, marca, onEntro, onSalio }) {
  const anterior = marca?.anterior;
  return (
    <div className="relative h-full w-full">
      <Capa key={url} entra={marca?.modo} espera={marca?.espera} onEntro={onEntro}>{actual}</Capa>
      {anterior && anterior.url !== url && (
        <Capa key={anterior.url} sale onSalio={onSalio}>{dibujar(anterior)}</Capa>
      )}
    </div>
  );
}
