import { cn } from '@/lib/utils';
import { fmt } from '../../api';
import { etiquetaSlot, filasArmado, quitar, specsDe, tituloFaltante } from '../../lib/pcArmada';
import { sitioLabel } from '../../lib/sitios';
import { BOTON_OSCURO } from './botones';
import FotoParte, { DibujoDeSlot } from './FotoParte';

function FilaParte({ pick, escritorio }) {
  const precio = <p className="text-[1.05rem] font-extrabold tabular-nums text-t1">${fmt(pick.precio)}</p>;
  const detalle = [...specsDe(pick), `en ${sitioLabel(pick.sitio)}`].join(', ');

  return (
    <div className="flex items-center gap-[16px]">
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
        {escritorio ? <p className="text-[.85rem] text-t3">{detalle}</p> : precio}
      </div>
      {escritorio && <div className="shrink-0 text-right">{precio}</div>}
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
  return (
    <ul aria-label="Partes" className="m-0 flex list-none flex-col p-0">
      {filasArmado(armador.data).map(({ clave, slot, pick, mensaje }) => (
        <li
          key={clave}
          className={cn('py-[8px] first:pt-0', escritorio && 'border-t border-border first:border-t-0')}
        >
          {pick
            ? <FilaParte pick={pick} escritorio={escritorio} />
            : <ParteFaltante slot={slot} mensaje={mensaje} armador={armador} />}
        </li>
      ))}
    </ul>
  );
}
