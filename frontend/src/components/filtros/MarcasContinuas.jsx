import { useRef } from 'react';
import FilasMarcas from './FilasMarcas';

export default function MarcasContinuas({ indice, elegidas, onAlternar, scrollRef }) {
  const secciones = useRef(new Map());
  const ir = letra => {
    const caja = scrollRef.current;
    const seccion = secciones.current.get(letra);
    caja.scrollTop += seccion.getBoundingClientRect().top - caja.getBoundingClientRect().top;
  };
  return (
    <div className="fil-continuas">
      <div className="fil-continuas-lista">
        {[...indice].map(([letra, marcas]) => (
          <section key={letra} className="fil-grupo" ref={nodo => secciones.current.set(letra, nodo)}>
            <h4>{letra}</h4>
            <FilasMarcas marcas={marcas} elegidas={elegidas} onAlternar={onAlternar} />
          </section>
        ))}
      </div>
      <nav className="fil-indice" aria-label="Ir a la letra">
        {[...indice.keys()].map(letra => (
          <button key={letra} type="button" onClick={() => ir(letra)}>{letra}</button>
        ))}
      </nav>
    </div>
  );
}
