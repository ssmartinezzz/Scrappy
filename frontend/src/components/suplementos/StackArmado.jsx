import { cn } from '@/lib/utils';
import { fmt } from '../../api';
import { saldoDelStack, totalDe } from '../../lib/suplementos';
import AvisoDeError from '../armador/AvisoDeError';
import BarraInferior from '../armador/BarraInferior';
import CabeceraMobile from '../armador/CabeceraMobile';
import CifraAnimada from '../armador/CifraAnimada';
import BarraPresupuesto from '../pcs/BarraPresupuesto';
import { BOTON_NEUTRO, BOTON_PRIMARIO } from '../pcs/botones';
import { ItemDeStack, ItemSinStock } from './ItemDeStack';
import Sumar from './Sumar';

function BotonCambiarTodo({ armador, texto, className }) {
  const ocupado = armador.enCurso?.accion === 'todo';
  return (
    <button
      type="button"
      onClick={ocupado ? undefined : armador.cambiarTodo}
      aria-busy={ocupado || undefined}
      aria-disabled={ocupado || undefined}
      className={cn(BOTON_PRIMARIO, ocupado && 'cursor-progress', className)}
    >
      {ocupado ? 'Buscando...' : texto}
    </button>
  );
}

function Items({ armador, escritorio, className }) {
  const { picks, sinStock } = armador.resultado;
  return (
    <ul aria-label="Stack" className={cn('m-0 list-none p-0', className)}>
      {picks.map(pick => (
        <ItemDeStack key={pick.tipo} pick={pick} armador={armador} escritorio={escritorio} />
      ))}
      {sinStock.map(tipo => (
        <ItemSinStock key={tipo} tipo={tipo} armador={armador} escritorio={escritorio} />
      ))}
    </ul>
  );
}

function Total({ total, presupuesto }) {
  const saldo = saldoDelStack(total, presupuesto);
  return (
    <div className="text-right">
      <p className="text-[2.1rem] font-extrabold leading-[1.1] tabular-nums text-t1">
        <CifraAnimada valor={total} />
      </p>
      {saldo && (
        <p className={cn('text-[.95rem] tabular-nums', saldo.excedido ? 'text-danger' : 'text-t3')}>
          {saldo.texto} de ${fmt(presupuesto)}
        </p>
      )}
    </div>
  );
}

function Escritorio({ armador, tituloRef }) {
  const { resultado, error, volver } = armador;
  const { picks, presupuesto } = resultado;
  const conPicks = picks.length > 0;

  return (
    <div className="mx-auto flex max-w-[1248px] flex-col gap-[24px] px-[24px] py-[32px]">
      <div className="flex items-start justify-between gap-[16px]">
        <h1 ref={tituloRef} tabIndex={-1} className="text-display-2 text-t1 outline-none">Stack de suplementos</h1>
        {conPicks && <Total total={totalDe(picks)} presupuesto={presupuesto} />}
      </div>
      {error && (
        <div className="sticky top-[8px] z-10">
          <AvisoDeError mensaje={error} />
        </div>
      )}
      {conPicks && (
        <BarraPresupuesto total={totalDe(picks)} presupuesto={presupuesto} className="h-[8px] rounded-full" animada />
      )}
      <Items
        armador={armador}
        escritorio
        className="[display:grid] grid-cols-[repeat(auto-fill,minmax(220px,1fr))] gap-x-[15px] gap-y-[32px] [clip-path:inset(-8px_0_-8px_-8px)]"
      />
      <div className="flex flex-wrap gap-[12px]">
        {conPicks && <BotonCambiarTodo armador={armador} texto="Cambiar todo el stack" />}
        <button type="button" onClick={volver} className={BOTON_NEUTRO}>Editar la lista</button>
      </div>
      <Sumar armador={armador} />
    </div>
  );
}

function Mobile({ armador, tituloRef }) {
  const { resultado, error, volver } = armador;

  return (
    <div className="flex flex-col gap-[16px] px-[16px] py-[12px]">
      <CabeceraMobile tituloRef={tituloRef} titulo="Tu stack" accion="Editar lista" onAccion={volver} />
      {resultado.picks.length === 0 && <AvisoDeError mensaje={error} />}
      <Items armador={armador} escritorio={false} className="flex flex-col gap-[16px]" />
      <Sumar armador={armador} />
    </div>
  );
}

export function BarraDelStack({ armador }) {
  const { resultado, error } = armador;
  const total = totalDe(resultado.picks);
  const saldo = saldoDelStack(total, resultado.presupuesto);

  return (
    <BarraInferior
      total={total}
      presupuesto={resultado.presupuesto}
      excedida={saldo?.excedido}
      detalle={saldo?.texto}
      avisos={<AvisoDeError mensaje={error} />}
      claseFila="flex-wrap"
      animada
    >
      <BotonCambiarTodo armador={armador} texto="Cambiar todo" className="ml-auto min-h-[52px]" />
    </BarraInferior>
  );
}

export default function StackArmado({ escritorio, ...props }) {
  return escritorio ? <Escritorio {...props} /> : <Mobile {...props} />;
}
