import { useLayoutEffect, useRef, useState } from 'react';
import { ChevronLeft, ChevronRight, Pencil, Trash2 } from 'lucide-react';
import { useDeslizar } from '../../hooks/useDeslizar';
import { usePrecioGuardado } from '../../hooks/usePrecioGuardado';
import { reduceMovimiento } from '../../lib/motion';
import Linea from './Linea';
import Miembros from './Miembros';
import Nombre from './Nombre';
import Pildoras from './Pildoras';
import Placa from './Placa';
import Precio from './Precio';

const ALCANCE = 2;
const UMBRAL_PX = 48;
const VELOCIDAD = 0.4;

function Tira({ entradas, actual, onIr }) {
  const raiz = useRef(null);
  useLayoutEffect(() => {
    const tira = raiz.current;
    const boton = tira.querySelector('[aria-current]');
    if (!boton || tira.scrollWidth <= tira.clientWidth) return;
    tira.scrollTo?.({
      left: boton.offsetLeft - (tira.clientWidth - boton.offsetWidth) / 2,
      behavior: reduceMovimiento() ? 'auto' : 'smooth',
    });
  }, [actual, entradas.length]);
  return (
    <ul ref={raiz} className="fav-tira" aria-label="Todos los guardados">
      {entradas.map((e, i) => (
        <li key={e.clave}>
          <button type="button" aria-label={`Ir a ${e.nombre}`} aria-current={i === actual || undefined} onClick={() => onIr(i)}>
            <Placa entrada={e} />
          </button>
        </li>
      ))}
    </ul>
  );
}

function Escena({ entradas, actual, escritorio, onIr, onActivar }) {
  const [escena, setEscena] = useState(null);
  const riel = useRef(null);
  const ultima = entradas.length - 1;
  const ir = i => { if (i >= 0 && i <= ultima) onIr(i); };

  useDeslizar(escena, {
    mover: dx => {
      const alBorde = (dx > 0 && actual === 0) || (dx < 0 && actual === ultima);
      riel.current.dataset.arrastra = 'si';
      riel.current.style.transform = `translateX(${alBorde ? dx / 4 : dx}px)`;
    },
    soltar: (dx, velocidad) => {
      delete riel.current.dataset.arrastra;
      riel.current.style.transform = '';
      if (Math.abs(dx) >= UMBRAL_PX || Math.abs(velocidad) >= VELOCIDAD) ir(actual - Math.sign(dx));
    },
  });

  function alTeclear(e) {
    if (e.key === 'ArrowLeft') ir(actual - 1);
    if (e.key === 'ArrowRight') ir(actual + 1);
  }

  const { pastel, tono } = entradas[actual];
  const visibles = entradas.map((e, i) => ({ e, lugar: i - actual })).filter(({ lugar }) => Math.abs(lugar) <= ALCANCE);
  return (
    <div ref={setEscena} className="fav-escena" style={{ '--fav-pastel': pastel, '--fav-tono': tono }}>
      <div ref={riel} className="fav-riel">
        {visibles.map(({ e, lugar }) => (
          <button key={e.clave} type="button" className={lugar === 0 ? 'fav-lamina fav-abrir' : 'fav-lamina'} data-clave={e.clave}
            data-lugar={lugar} style={{ '--fav-lugar': lugar }} aria-label={e.nombre} aria-hidden={Math.abs(lugar) === ALCANCE || undefined}
            tabIndex={lugar === 0 ? undefined : -1} aria-expanded={lugar === 0 && e.miembros ? e.abierta : undefined}
            onKeyDown={alTeclear} onClick={() => (lugar === 0 ? onActivar(e) : ir(actual + lugar))}>
            <Placa entrada={e} ancho={lugar === 0 || escritorio ? 480 : 240} />
          </button>
        ))}
      </div>
      {entradas.length > 1 && (
        <>
          <button type="button" className="fav-flecha" data-lado="antes" aria-label="Anterior" aria-disabled={actual === 0}
            onKeyDown={alTeclear} onClick={() => ir(actual - 1)}><ChevronLeft size={20} aria-hidden="true" /></button>
          <button type="button" className="fav-flecha" data-lado="despues" aria-label="Siguiente" aria-disabled={actual === ultima}
            onKeyDown={alTeclear} onClick={() => ir(actual + 1)}><ChevronRight size={20} aria-hidden="true" /></button>
        </>
      )}
    </div>
  );
}

export default function Carrusel({ entradas, actual, abierta, escritorio, cache, onIr, onAbrir, onAlternar, onQuitar, onRenombrar }) {
  const raiz = useRef(null);
  const lapiz = useRef(null);
  const [editando, setEditando] = useState(null);
  const entrada = entradas[actual];
  const { puntos, senal } = usePrecioGuardado(entrada, { activo: true, cache });
  const esProducto = entrada.tipo === 'producto';
  const estaAbierta = abierta === entrada.clave;
  const idMiembros = 'favoritos-carrusel-miembros';
  const activar = e => (e.tipo === 'producto' ? onAbrir(e.item) : onAlternar(e));
  const verPartes = estaAbierta ? 'Ocultar' : `Ver ${entrada.partes}`;

  function cerrarEdicion(teclado) {
    setEditando(null);
    if (teclado) lapiz.current.focus();
  }

  return (
    <div ref={raiz} className="fav-carrusel">
      <Escena entradas={entradas.map(e => ({ ...e, abierta: abierta === e.clave }))} actual={actual} escritorio={escritorio}
        onIr={onIr} onActivar={activar} />
      <output className="sr-only">{`${actual + 1} de ${entradas.length}: ${entrada.nombre}`}</output>
      <div key={entrada.clave} className="fav-ficha" data-disponible={entrada.disponible}>
        <div className="fav-ficha-titulo">
          {editando === entrada.clave
            ? <Nombre inicial={entrada.nombre} onGuardar={n => onRenombrar(entrada, n)} onCerrar={cerrarEdicion} />
            : <h2>{entrada.nombre}</h2>}
          {!esProducto && (
            <button ref={lapiz} type="button" className="fav-icono" aria-label={`Renombrar ${entrada.nombre}`} onClick={() => setEditando(entrada.clave)}>
              <Pencil size={22} strokeWidth={1.75} aria-hidden="true" />
            </button>
          )}
        </div>
        <span className="fav-meta">{entrada.meta}</span>
        <div className="fav-ficha-datos">
          <Precio entrada={entrada} />
          <Linea puntos={puntos} ancho={escritorio ? 220 : 140} alto={48} />
          <Pildoras estados={entrada.estados} senal={senal} />
        </div>
      </div>
      <div className="fav-ficha-acciones">
        <button type="button" className="fav-principal" aria-expanded={esProducto ? undefined : estaAbierta}
          aria-controls={estaAbierta ? idMiembros : undefined} onClick={() => activar(entrada)}>
          {esProducto ? 'Ver detalle' : verPartes}
        </button>
        <button type="button" className="fav-tacho" title="Quitar de favoritos" aria-label={`Quitar ${entrada.nombre}`}
          onClick={() => onQuitar(entrada, raiz.current.querySelector('[data-lugar="0"] [data-placa]'))}>
          <Trash2 size={24} strokeWidth={1.75} aria-hidden="true" />
        </button>
      </div>
      {estaAbierta && <Miembros id={idMiembros} entrada={entrada} onAbrir={onAbrir} />}
      {entradas.length > 1 && <Tira entradas={entradas} actual={actual} onIr={onIr} />}
    </div>
  );
}
