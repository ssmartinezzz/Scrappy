import { useRef, useState } from 'react';
import { Pencil, Trash2 } from 'lucide-react';
import { useDeslizar } from '../../hooks/useDeslizar';
import { usePrecioGuardado } from '../../hooks/usePrecioGuardado';
import { useVisibleUnaVez } from '../../hooks/useVisibleUnaVez';
import Linea from './Linea';
import Miembros from './Miembros';
import Nombre from './Nombre';
import Pildoras from './Pildoras';
import Placa from './Placa';
import Precio from './Precio';

const UMBRAL_QUITAR = 0.4;

function Acciones({ entrada, abierta, idMiembros, lapiz, onAlternar, onEditar }) {
  return (
    <span className="fav-acciones">
      <button type="button" className="fav-ver" aria-expanded={abierta} aria-controls={abierta ? idMiembros : undefined} onClick={onAlternar}>
        <span>{abierta ? 'Ocultar' : `Ver ${entrada.partes}`}</span>
      </button>
      <button ref={lapiz} type="button" className="fav-icono" aria-label={`Renombrar ${entrada.nombre}`} onClick={onEditar}>
        <Pencil size={22} strokeWidth={1.75} aria-hidden="true" />
      </button>
    </span>
  );
}

export default function Fila({ entrada, abierta, vuelve, escritorio, cache, onAbrir, onAlternar, onQuitar, onRenombrar }) {
  const [fila, setFila] = useState(null);
  const cuerpo = useRef(null);
  const lapiz = useRef(null);
  const [editando, setEditando] = useState(false);
  const { ref: refVisible, visto, disponible: observa } = useVisibleUnaVez(0, '200px');
  const { puntos, senal } = usePrecioGuardado(entrada, { activo: visto || !observa, cache });
  const esProducto = entrada.tipo === 'producto';
  const idMiembros = `favoritos-miembros-${entrada.tipo}-${entrada.id}`;
  const quitar = () => onQuitar(entrada, fila.querySelector('[data-placa]'));

  function cerrarEdicion(teclado) {
    setEditando(false);
    if (teclado) lapiz.current.focus();
  }

  useDeslizar(fila, {
    activo: !escritorio,
    mover: dx => {
      const corrido = Math.min(0, dx);
      fila.dataset.desliza = Math.abs(corrido) >= fila.offsetWidth * UMBRAL_QUITAR ? 'listo' : 'si';
      cuerpo.current.style.transform = `translateX(${corrido}px)`;
    },
    soltar: dx => {
      if (-dx >= fila.offsetWidth * UMBRAL_QUITAR) {
        quitar();
        return;
      }
      fila.dataset.desliza = 'vuelve';
      cuerpo.current.style.transform = '';
      setTimeout(() => { delete fila.dataset.desliza; }, 200);
    },
  });

  return (
    <li ref={setFila} className="fav-fila" data-clave={entrada.clave} data-disponible={entrada.disponible} data-vuelve={vuelve || undefined}>
      <span className="fav-fila-fondo" aria-hidden="true"><Trash2 size={24} strokeWidth={1.75} />Quitar</span>
      <div ref={cuerpo} className="fav-fila-cuerpo">
        <span ref={refVisible} className="fav-fila-placa"><Placa entrada={entrada} /></span>
        <span className="fav-datos">
          {editando
            ? <Nombre inicial={entrada.nombre} onGuardar={n => onRenombrar(entrada, n)} onCerrar={cerrarEdicion} />
            : (
              <button type="button" className="fav-abrir" aria-expanded={esProducto ? undefined : abierta}
                onClick={() => (esProducto ? onAbrir(entrada.item) : onAlternar(entrada))}>{entrada.nombre}</button>
            )}
          <span className="fav-meta">{entrada.meta}</span>
        </span>
        {esProducto && escritorio && <Linea puntos={puntos} ancho={150} alto={44} />}
        {esProducto
          ? <Pildoras estados={entrada.estados} senal={senal} />
          : <Acciones entrada={entrada} abierta={abierta} idMiembros={idMiembros} lapiz={lapiz} onAlternar={() => onAlternar(entrada)} onEditar={() => setEditando(true)} />}
        <Precio entrada={entrada} />
        <button type="button" className="fav-icono fav-quitar" title="Quitar de favoritos" aria-label={`Quitar ${entrada.nombre}`} onClick={quitar}>
          <Trash2 size={24} strokeWidth={1.75} aria-hidden="true" />
        </button>
      </div>
      {abierta && <Miembros id={idMiembros} entrada={entrada} onAbrir={onAbrir} />}
    </li>
  );
}
