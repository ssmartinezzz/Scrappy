import { useEffect, useRef } from 'react';
import { cn } from '@/lib/utils';
import { fmt } from '../../api';
import { pastelDeGrupo } from '../../lib/pasteles';
import { diferenciaDePrecio } from '../../lib/pcArmada';
import { sitioLabel } from '../../lib/sitios';
import { precioPorUnidad, presentacion } from '../../lib/suplementos';
import BotonCambiar from '../armador/BotonCambiar';
import FotoEnmarcada from '../armador/FotoEnmarcada';
import TiraDeVuelta from '../armador/TiraDeVuelta';
import CapasDeFoto from './CapasDeFoto';
import Envase from './Envase';

const ENLACE = 'focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary';

const MEDIDAS = {
  escritorio: {
    escala: 1.5,
    boton: 'w-[106px]',
    ancho: 480,
    repisa: 'flex flex-col',
    marco: 'h-[250px] w-full rounded-[12px] border-[6px] p-[8px]',
    tabla: 'mt-[2px] h-[8px] -mr-[15px] group-last:mr-0',
  },
  mobile: {
    escala: 0.7,
    boton: 'w-[92px] px-[4px]',
    ancho: 240,
    repisa: 'w-[116px] shrink-0 self-start',
    marco: 'h-[118px] w-full rounded-[10px] border-[4px] p-[4px]',
    tabla: 'mt-[1px] h-[5px]',
  },
};

function Repisa({ tipo, pick, pastel, medidas, className, capas }) {
  const vacio = !pick;
  return (
    <div className={cn(medidas.repisa, className)}>
      <FotoEnmarcada
        img={pick?.img}
        url={pick?.url}
        ancho={medidas.ancho}
        capas={capas}
        pastel={pastel}
        className={medidas.marco}
        claseFallback="[--t1:var(--plate-ink)] [--t3:var(--plate-ink)]"
        fallback={<Envase tipo={presentacion(tipo).envase} pastel={pastel} escala={medidas.escala} vacio={vacio} />}
      />
      <div aria-hidden="true" className={cn('bg-t1', medidas.tabla)} />
    </div>
  );
}

function Rotulo({ tipo }) {
  return <p className="text-[.85rem] text-t3">{presentacion(tipo).nombre}</p>;
}

function Precio({ pick, className }) {
  return (
    <div className={className}>
      <p className="text-[1.2rem] font-extrabold tabular-nums text-t1">${fmt(pick.precio)}</p>
      <p className="min-h-[1.4em] text-[.82rem] leading-[1.4] tabular-nums text-t3">{precioPorUnidad(pick.precioUnitario)}</p>
    </div>
  );
}

function origen({ marca, sitio }) {
  const tienda = sitioLabel(sitio);
  return marca ? `${marca}, en ${tienda}` : `En ${tienda}`;
}

function CuerpoEscritorio({ pick, boton, apagado }) {
  return (
    <div className="flex flex-1 flex-col pt-[24px]">
      <div className={cn('flex flex-col gap-[4px]', apagado)}>
        <Rotulo tipo={pick.tipo} />
        <p className="line-clamp-2 min-h-[2.7em] text-[1rem] font-bold leading-[1.35] text-t1 [overflow-wrap:anywhere]">
          {pick.nombre}
        </p>
        <p className="text-[.85rem] text-t3">{origen(pick)}</p>
        <Precio pick={pick} className="pt-[8px]" />
      </div>
      <div className="flex flex-wrap items-center gap-[12px] pt-[12px]">
        {boton}
        <a
          href={pick.url}
          target="_blank"
          rel="noopener noreferrer"
          aria-label={`Ver tienda de ${pick.nombre}`}
          className={cn('inline-flex min-h-[44px] items-center text-[.9rem] font-bold text-primary no-underline', ENLACE)}
        >
          Ver tienda
        </a>
      </div>
    </div>
  );
}

function CuerpoMobile({ pick, boton, apagado }) {
  return (
    <div className="flex min-w-0 flex-1 flex-col">
      <div className={apagado}>
        <Rotulo tipo={pick.tipo} />
        <a
          href={pick.url}
          target="_blank"
          rel="noopener noreferrer"
          className={cn('line-clamp-2 min-h-[2.7em] text-[.95rem] font-bold leading-[1.35] text-t1 no-underline [overflow-wrap:anywhere]', ENLACE)}
        >
          {pick.nombre}
        </a>
      </div>
      <div className="mt-auto flex flex-wrap items-end justify-between gap-[8px] pt-[8px]">
        <Precio pick={pick} className={cn('flex-1 basis-[90px]', apagado)} />
        {boton}
      </div>
    </div>
  );
}

export function ItemDeStack({ pick, armador, escritorio }) {
  const { enCurso, aviso, vuelta, sumado, porTipo } = armador;
  const { tipo } = pick;
  const itemRef = useRef(null);
  const ocupado = enCurso?.accion === 'cambiar' && enCurso.tipo === tipo;
  const recien = sumado === tipo;
  const pastel = porTipo.get(tipo)?.pastel ?? pastelDeGrupo();
  const medidas = escritorio ? MEDIDAS.escritorio : MEDIDAS.mobile;
  const Cuerpo = escritorio ? CuerpoEscritorio : CuerpoMobile;
  const apagado = ocupado ? 'opacity-50' : undefined;
  const capas = (actual, dibujar) => (
    <CapasDeFoto
      url={pick.url}
      actual={actual}
      dibujar={dibujar}
      marca={armador.fotos[tipo]}
      onEntro={() => armador.asentar(tipo)}
      onSalio={() => armador.soltarAnterior(tipo)}
    />
  );

  useEffect(() => {
    if (recien) itemRef.current.querySelector('[data-cambiar]').focus({ preventScroll: true });
  }, [recien]);

  return (
    <li ref={itemRef} aria-busy={ocupado} className="group flex min-w-0 flex-col">
      <div className={cn('flex flex-1', escritorio ? 'flex-col' : 'gap-[14px]')}>
        <Repisa tipo={tipo} pick={pick} pastel={pastel} medidas={medidas} className={apagado} capas={capas} />
        <Cuerpo
          pick={pick}
          apagado={apagado}
          boton={(
            <BotonCambiar
              nombre={presentacion(tipo).nombre}
              ocupado={ocupado}
              onCambiar={() => armador.cambiar(tipo)}
              className={medidas.boton}
            />
          )}
        />
      </div>
      {aviso?.accion === 'cambiar' && aviso.tipo === tipo && (
        <output className="block pc-funde mt-[8px] text-[.85rem] text-warning">No hay otra opción</output>
      )}
      {vuelta?.tipo === tipo && (
        <TiraDeVuelta
          className="pc-funde"
          pastel={pastel}
          diferencia={diferenciaDePrecio({ totalEstimado: vuelta.anterior.precio }, { totalEstimado: pick.precio })}
          accion="Volver a la anterior"
          onVolver={armador.deshacer}
        />
      )}
    </li>
  );
}

export function ItemSinStock({ tipo, armador, escritorio }) {
  const pastel = armador.porTipo.get(tipo)?.pastel ?? pastelDeGrupo();
  const medidas = escritorio ? MEDIDAS.escritorio : MEDIDAS.mobile;
  return (
    <li className={cn('group flex min-w-0', escritorio ? 'flex-col' : 'gap-[14px]')}>
      <Repisa tipo={tipo} pastel={pastel} medidas={medidas} />
      <div className={cn('min-w-0', escritorio && 'pt-[24px]')}>
        <Rotulo tipo={tipo} />
        <p className="text-[1rem] font-bold text-t1">Sin stock</p>
      </div>
    </li>
  );
}
