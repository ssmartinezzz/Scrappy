import { useRef, useState } from 'react';
import { cn } from '@/lib/utils';
import { fmt } from '../../api';
import { pastelDeParte } from '../../lib/pasteles';
import {
  accionDeVuelta, diferenciaDePrecio, etiquetaSlot, filasArmado, frase, nombreConArticulo, parteDeSlot, quitar,
  socketActual, specsDe, tituloFaltante,
} from '../../lib/pcArmada';
import { sitioLabel } from '../../lib/sitios';
import { BOTON_NEUTRO, BOTON_OSCURO } from './botones';
import FotoParte, { DibujoDeSlot } from './FotoParte';
import SelectorDeCambio from './SelectorDeCambio';

const CON_PLATAFORMA = ['mother', 'cpu'];

function BotonCambiar({ slot, ocupado, bloqueado, onCambiar }) {
  return (
    <button
      type="button"
      data-cambiar
      onClick={ocupado ? undefined : e => onCambiar(slot, e.currentTarget)}
      disabled={bloqueado}
      aria-disabled={ocupado || undefined}
      aria-label={ocupado ? undefined : `Cambiar ${nombreConArticulo(slot)}`}
      className={cn(BOTON_NEUTRO, 'min-h-[44px] w-[120px] shrink-0 px-[8px]', ocupado && 'cursor-progress')}
    >
      {ocupado ? 'Buscando...' : 'Cambiar'}
    </button>
  );
}

function FilaParte({ pick, escritorio, boton, ocupado }) {
  const precio = <p className="text-[1.05rem] font-extrabold tabular-nums text-t1">${fmt(pick.precio)}</p>;
  const detalle = frase([...specsDe(pick), `en ${sitioLabel(pick.sitio)}`].join(', '));

  return (
    <div aria-busy={ocupado} className={cn('flex items-center gap-[16px]', ocupado && '[&>:not(button)]:opacity-50')}>
      <FotoParte pick={pick} />
      <div className="min-w-0 flex-1">
        <p className="text-[.8rem] text-t3">{etiquetaSlot(pick.slot)}</p>
        <a
          href={pick.url}
          target="_blank"
          rel="noopener noreferrer"
          className="line-clamp-2 text-[.95rem] font-bold leading-[1.35] text-t1 no-underline [overflow-wrap:anywhere] hover:underline focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary"
        >
          {pick.nombre}
        </a>
        {escritorio ? (
          <p className="text-[.85rem] text-t3">{detalle}</p>
        ) : (
          <div className="flex items-center justify-between gap-[8px] pt-[4px]">
            {precio}
            {boton}
          </div>
        )}
      </div>
      {escritorio && <div className="shrink-0 text-right">{precio}</div>}
      {escritorio && boton}
    </div>
  );
}

function TiraDeVuelta({ armador }) {
  const { vuelta } = armador;

  function volver(evento) {
    evento.currentTarget.closest('li').querySelector('[data-cambiar]').focus();
    armador.deshacer();
  }

  return (
    <div
      role="status"
      className="pc-funde mt-[8px] flex flex-wrap items-center justify-between gap-[8px] rounded-[12px] px-[14px] py-[4px]"
      style={{ background: pastelDeParte(parteDeSlot(vuelta.slot)), color: 'var(--tinta-pastel)' }}
    >
      <span className="text-[.9rem]">{diferenciaDePrecio(vuelta.antes, vuelta.despues)}</span>
      <button
        type="button"
        onClick={volver}
        disabled={armador.loading}
        className="min-h-[44px] cursor-pointer text-[.9rem] font-bold focus-visible:outline focus-visible:outline-2 focus-visible:outline-[var(--tinta-pastel)]"
      >
        {accionDeVuelta(vuelta)}
      </button>
    </div>
  );
}

function ParteFaltante({ slot, mensaje, armador }) {
  const salida = quitar(slot, armador.pedido);
  return (
    <div className="flex items-center gap-[16px] rounded-[16px] border border-border bg-s1 p-[16px]">
      <DibujoDeSlot slot={slot} className="h-[72px] w-[72px] shrink-0 text-t3" />
      <div className="flex min-w-0 flex-1 flex-col items-start gap-[8px]">
        <p className="text-[1rem] font-bold text-t1">{tituloFaltante(slot)}</p>
        <p className="text-[.85rem] text-t3">{mensaje}</p>
        {salida && (
          <button
            type="button"
            onClick={() => armador.rearmar(salida.eleccion)}
            disabled={armador.loading}
            className={cn(BOTON_OSCURO, 'min-h-[44px] bg-[var(--contrast-bg)] text-[var(--contrast-ink)]')}
          >
            {salida.accion}
          </button>
        )}
      </div>
    </div>
  );
}

export default function ListaPartes({ armador, escritorio }) {
  const { data, loading, cambiando, aviso, vuelta, cambiar } = armador;
  const [selector, setSelector] = useState(null);
  const origenRef = useRef(null);
  const picks = data.picks ?? [];

  function alCambiar(slot, boton) {
    if (CON_PLATAFORMA.includes(slot) && socketActual(picks)) {
      origenRef.current = boton;
      setSelector({ slot, picks, abierto: true });
      return;
    }
    cambiar({ slot, plataforma: false });
  }

  function cerrarSelector() {
    setSelector(previo => ({ ...previo, abierto: false }));
  }

  function alElegir(plataforma) {
    if (!selector.abierto) return;
    cerrarSelector();
    cambiar({ slot: plataforma ? 'mother' : selector.slot, plataforma });
  }

  return (
    <>
      <ul aria-label="Partes" className="m-0 flex list-none flex-col p-0">
        {filasArmado(data).map(({ clave, slot, pick, mensaje }) => (
          <li
            key={clave}
            className={cn('py-[8px] first:pt-0', escritorio && 'border-t border-border first:border-t-0')}
          >
            {pick ? (
              <FilaParte
                pick={pick}
                escritorio={escritorio}
                ocupado={cambiando === slot}
                boton={(
                  <BotonCambiar slot={slot} ocupado={cambiando === slot} bloqueado={loading} onCambiar={alCambiar} />
                )}
              />
            ) : (
              <ParteFaltante slot={slot} mensaje={mensaje} armador={armador} />
            )}
            {aviso?.slot === slot && <p role="status" className="pc-funde mt-[8px] text-[.85rem] text-warning">{aviso.texto}</p>}
            {vuelta?.slot === slot && <TiraDeVuelta armador={armador} />}
          </li>
        ))}
      </ul>
      {selector && (
        <SelectorDeCambio
          abierto={selector.abierto}
          slot={selector.slot}
          picks={selector.picks}
          escritorio={escritorio}
          onElegir={alElegir}
          onCerrar={cerrarSelector}
          devolverFocoA={origenRef}
        />
      )}
    </>
  );
}
