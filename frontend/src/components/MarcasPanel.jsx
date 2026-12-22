import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { useGrillaMarcas } from '../hooks/useGrillaMarcas';
import { useInfoMarca } from '../hooks/useInfoMarca';
import { RUBRO_KEYS } from '../lib/rubros';
import { medirPlaca, viajarPlaca } from '../lib/viajePlaca';
import Aviso from './marcas/Aviso';
import MarcaDetalle, { VolverAMarcas } from './marcas/MarcaDetalle';
import MarcasGrilla, { ORDENES_DE_MARCAS } from './marcas/MarcasGrilla';

const ESPERA_BUSQUEDA_MS = 350;
const SIN_FAVORITOS = [];
const SIN_COMPARAR = [];
const nada = () => {};

const igual = (a, b) => a.toLowerCase() === b.toLowerCase();

function useBusqueda(q, activa, cambiar) {
  const [texto, setTexto] = useState(q);
  const escrito = useRef(q);

  useEffect(() => {
    if (q === escrito.current) return;
    escrito.current = q;
    setTexto(q);
  }, [q]);

  useEffect(() => {
    if (!activa || texto === escrito.current) return undefined;
    const t = setTimeout(() => {
      escrito.current = texto;
      cambiar('q', texto, '');
    }, ESPERA_BUSQUEDA_MS);
    return () => clearTimeout(t);
  }, [texto, activa, cambiar]);

  const borrar = useCallback(() => {
    escrito.current = '';
    setTexto('');
    cambiar('q', '', '');
  }, [cambiar]);

  return { texto, setTexto, borrar };
}

export default function MarcasPanel({
  onProductClick = nada,
  favoritos = SIN_FAVORITOS,
  comparar = SIN_COMPARAR,
  onToggleFavorito = nada,
  onToggleComparar = nada,
}) {
  const [params, setParams] = useSearchParams();
  const location = useLocation();
  const navigate = useNavigate();
  const rubro = RUBRO_KEYS.includes(params.get('rubro')) ? params.get('rubro') : '';
  const pedido = params.get('orden');
  const orden = ORDENES_DE_MARCAS.some(o => o.v === pedido) ? pedido : 'nombre';
  const q = params.get('q') ?? '';
  const buscada = (params.get('marca') ?? '').trim();
  const enMarca = buscada !== '';

  const cambiar = useCallback((clave, valor, omitir) => {
    setParams(previo => {
      const siguiente = new URLSearchParams(previo);
      if (valor === omitir) siguiente.delete(clave);
      else siguiente.set(clave, valor);
      return siguiente;
    }, { replace: true, state: location.state });
  }, [setParams, location.state]);

  const busqueda = useBusqueda(q, !enMarca, cambiar);
  const grilla = useGrillaMarcas({ rubro, orden, q }, !enMarca);
  const enLista = enMarca ? grilla.marcas.find(m => igual(m.marca, buscada)) : undefined;
  const marca = useInfoMarca(buscada, grilla.rubro === '' ? enLista : undefined);
  const nombre = marca.info?.marca ?? enLista?.marca;

  const [visitada, setVisitada] = useState(false);
  if (enMarca && !visitada) setVisitada(true);

  const raizRef = useRef(null);
  const scrollGrilla = useRef(0);
  const origen = useRef(null);
  const ultima = useRef(null);
  const vista = useRef(buscada.toLowerCase());

  useLayoutEffect(() => {
    const raiz = raizRef.current;
    const anterior = vista.current;
    const actual = buscada.toLowerCase();
    vista.current = actual;
    if (anterior === actual) return;
    const desde = origen.current;
    origen.current = null;
    if (actual) {
      ultima.current = actual;
      raiz.scrollTop = 0;
      if (desde?.tipo === 'tarjeta') viajarPlaca(raiz.querySelector('.mar-marca [data-placa]'), desde.caja);
      raiz.querySelector('h1')?.focus({ preventScroll: true });
      return;
    }
    raiz.scrollTop = scrollGrilla.current;
    const tarjeta = [...raiz.querySelectorAll('[data-marca]')].find(n => n.dataset.marca.toLowerCase() === anterior);
    if (!tarjeta) return;
    if (desde?.tipo === 'encabezado') viajarPlaca(tarjeta.querySelector('[data-placa]'), desde.caja);
    tarjeta.focus({ preventScroll: true });
  }, [buscada]);

  function abrir(elegida, tarjeta) {
    const caja = medirPlaca(tarjeta.querySelector('[data-placa]'));
    origen.current = caja && { tipo: 'tarjeta', caja };
    scrollGrilla.current = raizRef.current.scrollTop;
    const siguiente = new URLSearchParams(params);
    siguiente.set('marca', elegida.marca);
    setParams(siguiente, { state: { desdeGrilla: true } });
  }

  const salirDeMarca = useCallback(caja => {
    origen.current = caja && { tipo: 'encabezado', caja };
  }, []);

  function volver() {
    if (location.state?.desdeGrilla) {
      navigate(-1);
      return;
    }
    const siguiente = new URLSearchParams(params);
    siguiente.delete('marca');
    setParams(siguiente, { replace: true });
  }

  let contenido;
  if (!enMarca) {
    contenido = (
      <MarcasGrilla
        grilla={grilla}
        rubro={rubro}
        orden={orden}
        q={q}
        texto={busqueda.texto}
        onTexto={busqueda.setTexto}
        onBorrar={busqueda.borrar}
        onFiltro={cambiar}
        onAbrir={abrir}
        entra={!visitada}
        vuelve={visitada}
      />
    );
  } else if (nombre) {
    contenido = (
      <MarcaDetalle
        key={nombre}
        nombre={nombre}
        info={marca.info}
        onVolver={volver}
        onSalir={salirDeMarca}
        onProductClick={onProductClick}
        favoritos={favoritos}
        comparar={comparar}
        onToggleFavorito={onToggleFavorito}
        onToggleComparar={onToggleComparar}
      />
    );
  } else {
    contenido = (
      <div className="mar">
        <VolverAMarcas onVolver={volver} />
        {marca.desconocida && (
          <Aviso nivel="h1" titulo="No encontramos esa marca" texto="Volvé a Marcas para ver las que hay." />
        )}
        {marca.error && (
          <Aviso nivel="h1" titulo="No pudimos cargar la marca" accion="Reintentar" onAccion={marca.reintentar} />
        )}
      </div>
    );
  }

  return (
    <div
      className="picks-scroll"
      ref={raizRef}
      onScroll={e => { if (!vista.current) scrollGrilla.current = e.currentTarget.scrollTop; }}
    >
      {contenido}
    </div>
  );
}
