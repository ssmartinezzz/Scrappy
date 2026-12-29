import { useCallback, useLayoutEffect, useRef, useState } from 'react';
import { X } from 'lucide-react';
import { useAlTerminarAnimacion } from '../../hooks/useAlTerminarAnimacion';
import { useCuentaRegresiva } from '../../hooks/useCuentaRegresiva';
import { useSalidaDiferida } from '../../hooks/useSalidaDiferida';
import { volarPlaca } from '../../lib/vueloAviso';
import Placa from './Placa';

export const ESPERA_MS = 6000;

function tituloDe({ error, lista }) {
  if (error) return lista.length === 1 ? 'No se pudo quitar' : `No se pudieron quitar ${lista.length}`;
  return lista.length === 1 ? 'Quitado' : `${lista.length} quitados`;
}

function avisoDe({ pendientes, fallidos }) {
  if (pendientes.length > 0) return { lista: pendientes, error: false };
  return fallidos.length > 0 ? { lista: fallidos, error: true } : null;
}

export default function Aviso({ quitados, vuelo, onDeshacer, onDescartar }) {
  const { pendientes, fallidos, tanda, confirmar, reintentar } = quitados;
  const [visto, setVisto] = useState({ pendientes, fallidos, aviso: avisoDe(quitados) });
  if (visto.pendientes !== pendientes || visto.fallidos !== fallidos) setVisto({ pendientes, fallidos, aviso: avisoDe(quitados) });
  const { aviso } = visto;
  const { valor, saliendo, terminar } = useSalidaDiferida(aviso);
  const caja = useRef(null);
  const placa = useRef(null);
  const [volando, setVolando] = useState(false);
  const [pausa, setPausa] = useState({ mouse: false, foco: false });
  const quieto = volando || pausa.mouse || pausa.foco;
  const corre = Boolean(aviso) && !aviso.error && !quieto;

  useCuentaRegresiva(ESPERA_MS, { clave: tanda, corre, alTerminar: confirmar });
  useAlTerminarAnimacion(caja, saliendo, terminar);

  useLayoutEffect(() => {
    const actual = vuelo.current;
    vuelo.current = null;
    if (!actual || !placa.current) return undefined;
    const viaje = volarPlaca(actual, placa.current, caja.current, actual.duracion);
    let vigente = true;
    setVolando(true);
    void viaje.fin.then(() => {
      if (!vigente) return;
      viaje.limpiar();
      setVolando(false);
    });
    return () => {
      vigente = false;
      viaje.limpiar();
      setVolando(false);
    };
  }, [tanda, vuelo]);

  useLayoutEffect(() => {
    if (!aviso) setPausa({ mouse: false, foco: false });
  }, [aviso]);

  const alEntrar = useCallback(e => { if (e.pointerType === 'mouse') setPausa(p => ({ ...p, mouse: true })); }, []);
  const alSalir = useCallback(() => setPausa(p => ({ ...p, mouse: false })), []);

  const anuncio = aviso ? `${tituloDe(aviso)}: ${aviso.lista.map(e => e.nombre).join(', ')}` : '';
  return (
    <>
      <output className="sr-only">{anuncio}</output>
      {valor && (
        <section ref={caja} className="fav-aviso" aria-label="Aviso" data-state={saliendo ? 'closed' : 'open'}
          onPointerEnter={alEntrar} onPointerLeave={alSalir}
          onFocus={() => setPausa(p => ({ ...p, foco: true }))} onBlur={() => setPausa(p => ({ ...p, foco: false }))}>
          <Placa nodoRef={placa} entrada={valor.lista.at(-1)} />
          <span className="fav-aviso-texto">
            <strong>{tituloDe(valor)}</strong>
            <span>{valor.lista.toReversed().map(e => e.nombre).join(', ')}</span>
          </span>
          <button type="button" className="fav-aviso-accion" onClick={valor.error ? reintentar : onDeshacer}>
            {valor.error ? 'Reintentar' : 'Deshacer'}
          </button>
          {valor.error && (
            <button type="button" className="fav-icono" aria-label="Cerrar aviso" onClick={onDescartar}><X size={20} aria-hidden="true" /></button>
          )}
          {!valor.error && <span key={tanda} className="fav-aviso-cuenta" data-quieta={!corre || undefined} style={{ '--fav-espera': `${ESPERA_MS}ms` }} />}
        </section>
      )}
    </>
  );
}
