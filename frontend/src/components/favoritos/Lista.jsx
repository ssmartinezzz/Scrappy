import { useRef } from 'react';
import { useReordenar } from '../../hooks/useReordenar';
import { TIPOS } from '../../lib/guardados';
import { CIERRE_MS } from '../../lib/motion';
import Fila from './Fila';

export default function Lista({ entradas, abierta, vueltas, escritorio, ...acciones }) {
  const raiz = useRef(null);
  useReordenar(raiz, { duracion: CIERRE_MS });
  const filas = lista => (
    <ul className="fav-filas">
      {lista.map(e => (
        <Fila key={e.clave} entrada={e} abierta={abierta === e.clave} vuelve={vueltas.includes(e.clave)} escritorio={escritorio} {...acciones} />
      ))}
    </ul>
  );
  const grupos = TIPOS.map(t => ({ ...t, lista: entradas.filter(e => e.tipo === t.tipo) })).filter(g => g.lista.length > 0);
  return (
    <div ref={raiz} className="fav-lista">
      {escritorio
        ? grupos.map(g => (
          <section key={g.tipo} aria-label={g.titulo}>
            <h2 className="fav-grupo">{g.titulo}</h2>
            {filas(g.lista)}
          </section>
        ))
        : filas(entradas)}
    </div>
  );
}
