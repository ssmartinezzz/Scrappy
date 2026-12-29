import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { ArrowUpDown, GalleryHorizontal, List } from 'lucide-react';
import { useMediaQuery } from '../hooks/useMediaQuery';
import { useQuitados } from '../hooks/useQuitados';
import { ORDENES, TIPOS, armarEntradas, contarPorTipo, ordenarEntradas } from '../lib/guardados';
import { VIAJE_MS } from '../lib/motion';
import { medirPlaca, viajarPlaca } from '../lib/viajePlaca';
import { tomarPlaca } from '../lib/vueloAviso';
import Aviso from './favoritos/Aviso';
import Carrusel from './favoritos/Carrusel';
import Lista from './favoritos/Lista';
import Vacio from './favoritos/Vacio';

const VIEW_MODE_KEY = 'favoritos:viewMode';
const VUELO_MS = 200;
const VISTAS = [
  { modo: 'carousel', rotulo: 'Carrusel', etiqueta: 'Vista carrusel', Icono: GalleryHorizontal },
  { modo: 'list', rotulo: 'Lista', etiqueta: 'Vista lista', Icono: List },
];
const FILTROS = [{ tipo: 'todos', titulo: 'Todos' }, ...TIPOS];

function leerVista() {
  try {
    return localStorage.getItem(VIEW_MODE_KEY) === 'list' ? 'list' : 'carousel';
  } catch {
    return 'carousel';
  }
}

function guardarVista(modo) {
  try {
    localStorage.setItem(VIEW_MODE_KEY, modo);
  } catch {
  }
}

function buscarClave(raiz, clave) {
  return [...raiz.querySelectorAll('[data-clave]')].find(n => n.dataset.clave === clave);
}

function escribiendo(destino) {
  return destino instanceof HTMLElement && (destino.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(destino.tagName));
}

export default function FavoritosPanel({
  favoritos, savedOutfits, savedPcs, avisos = null, onOpenDetail, onSacar, onDevolver,
  onDeleteFavorito, onDeleteSavedOutfit, onDeleteSavedPc, onRenameSavedOutfit, onRenameSavedPc,
}) {
  const escritorio = useMediaQuery('(min-width: 1024px)');
  const raiz = useRef(null);
  const titulo = useRef(null);
  const vuelo = useRef(null);
  const enfocar = useRef(null);
  const viajeALista = useRef(null);
  const [cache] = useState(() => new Map());
  const [vista, setVista] = useState(leerVista);
  const [filtro, setFiltro] = useState('todos');
  const [orden, setOrden] = useState('recientes');
  const [abierta, setAbierta] = useState(null);
  const [vueltas, setVueltas] = useState([]);
  const [centro, setCentro] = useState({ clave: null, indice: 0 });

  const entradas = useMemo(() => armarEntradas({ favoritos, outfits: savedOutfits, pcs: savedPcs }), [favoritos, savedOutfits, savedPcs]);
  const cuenta = useMemo(() => contarPorTipo(entradas), [entradas]);
  const filtroVigente = cuenta[filtro] > 0 ? filtro : 'todos';
  const visibles = useMemo(() => ordenarEntradas(
    filtroVigente === 'todos' ? entradas : entradas.filter(e => e.tipo === filtroVigente), orden,
  ), [entradas, filtroVigente, orden]);

  const encontrado = visibles.findIndex(e => e.clave === centro.clave);
  const actual = encontrado >= 0 ? encontrado : Math.max(0, Math.min(centro.indice, visibles.length - 1));

  const borrados = { producto: onDeleteFavorito, outfit: onDeleteSavedOutfit, pc: onDeleteSavedPc };
  const quitados = useQuitados({
    entradas,
    borrar: (e, opciones) => borrados[e.tipo](e.id, opciones),
    sacar: onSacar,
    devolver: onDevolver,
  });
  const { deshacer, descartar, pendientes } = quitados;

  const centrar = indice => setCentro({ clave: visibles[indice].clave, indice });

  function quitar(entrada, placa) {
    const lugar = visibles.findIndex(e => e.clave === entrada.clave);
    const siguiente = visibles[lugar + 1] ?? visibles[lugar - 1];
    const tomada = tomarPlaca(placa);
    vuelo.current = tomada && { ...tomada, duracion: vista === 'list' ? VUELO_MS : VIAJE_MS };
    enfocar.current = { clave: vista === 'list' ? siguiente?.clave : null, vacio: !siguiente };
    if (vista === 'carousel') setCentro({ clave: siguiente?.clave ?? null, indice: lugar });
    setVueltas([]);
    quitados.quitar(entrada);
  }

  const volver = useCallback(() => {
    const devueltas = deshacer();
    if (devueltas.length === 0) return;
    const { clave } = devueltas.at(-1);
    setVueltas(devueltas.map(e => e.clave));
    setCentro({ clave, indice: 0 });
    enfocar.current = { clave };
  }, [deshacer]);

  function cerrarError() {
    descartar();
    titulo.current.focus({ preventScroll: true });
  }

  const hayPendientes = pendientes.length > 0;
  useEffect(() => {
    if (!hayPendientes) return undefined;
    const alTeclear = e => {
      if (e.key.toLowerCase() !== 'z' || e.shiftKey || !(e.ctrlKey || e.metaKey) || escribiendo(e.target)) return;
      e.preventDefault();
      volver();
    };
    document.addEventListener('keydown', alTeclear);
    return () => document.removeEventListener('keydown', alTeclear);
  }, [hayPendientes, volver]);

  useLayoutEffect(() => {
    const pedido = enfocar.current;
    enfocar.current = null;
    if (!pedido) return;
    const nodo = pedido.clave && buscarClave(raiz.current, pedido.clave);
    if (nodo) (nodo.matches('.fav-abrir') ? nodo : nodo.querySelector('.fav-abrir')).focus({ preventScroll: vista !== 'list' });
    else if (pedido.vacio) titulo.current.focus({ preventScroll: true });
  }, [visibles, vista]);

  function elegirVista(modo) {
    if (modo === vista) return;
    if (modo === 'list' && visibles.length > 0) {
      const { clave } = visibles[actual];
      viajeALista.current = { clave, origen: medirPlaca(raiz.current.querySelector('[data-lugar="0"] [data-placa]')) };
    }
    setAbierta(null);
    setVueltas([]);
    setVista(modo);
    guardarVista(modo);
  }

  useLayoutEffect(() => {
    const viaje = viajeALista.current;
    viajeALista.current = null;
    if (!viaje || vista !== 'list') return;
    const fila = buscarClave(raiz.current, viaje.clave);
    if (!fila) return;
    const marco = raiz.current.getBoundingClientRect();
    const caja = fila.getBoundingClientRect();
    if (caja.bottom > marco.bottom) raiz.current.scrollTop += caja.top - marco.top - (marco.height - caja.height) / 2;
    viajarPlaca(fila.querySelector('[data-placa]'), viaje.origen);
  }, [vista]);

  const acciones = {
    escritorio, cache, abierta,
    onAbrir: item => onOpenDetail?.(item),
    onAlternar: e => setAbierta(previa => (previa === e.clave ? null : e.clave)),
    onQuitar: quitar,
    onRenombrar: (e, nombre) => (e.tipo === 'outfit' ? onRenameSavedOutfit : onRenameSavedPc)(e.id, nombre),
  };
  const hayAlgo = entradas.length > 0;

  return (
    <div ref={raiz} className="fav-panel" data-vista={hayAlgo ? vista : 'vacio'}>
      <div className="fav-marco">
        <header className="fav-cabecera">
          <h1 ref={titulo} tabIndex={-1}>Favoritos</h1>
          {hayAlgo && (
            <fieldset className="fav-vistas" aria-label="Modo de vista de favoritos">
              {VISTAS.map(({ modo, rotulo, etiqueta, Icono }) => (
                <button key={modo} type="button" aria-pressed={vista === modo} aria-label={etiqueta} title={etiqueta} onClick={() => elegirVista(modo)}>
                  <Icono size={24} strokeWidth={1.75} aria-hidden="true" /><span>{rotulo}</span>
                </button>
              ))}
            </fieldset>
          )}
        </header>

        {hayAlgo && (
          <fieldset className="fav-filtros" aria-label="Filtrar">
            {FILTROS.filter(f => cuenta[f.tipo] > 0).map(f => (
              <button key={f.tipo} type="button" aria-pressed={filtroVigente === f.tipo} onClick={() => setFiltro(f.tipo)}>
                {f.titulo} <span>{cuenta[f.tipo]}</span>
              </button>
            ))}
          </fieldset>
        )}

        <div className="fav-ajustes">
          {avisos}
          {hayAlgo && (
            <label className="fav-orden">
              <ArrowUpDown size={24} strokeWidth={1.75} aria-hidden="true" />
              <select aria-label="Ordenar" value={orden} onChange={e => setOrden(e.target.value)}>
                {ORDENES.map(o => <option key={o.key} value={o.key}>{o.label}</option>)}
              </select>
            </label>
          )}
        </div>

        <div key={hayAlgo ? vista : 'vacio'} className="fav-vista">
          {!hayAlgo && <Vacio />}
          {hayAlgo && vista === 'carousel' && <Carrusel entradas={visibles} actual={actual} onIr={centrar} {...acciones} />}
          {hayAlgo && vista === 'list' && <Lista entradas={visibles} vueltas={vueltas} {...acciones} />}
        </div>
      </div>
      <Aviso quitados={quitados} vuelo={vuelo} onDeshacer={volver} onDescartar={cerrarError} />
    </div>
  );
}
