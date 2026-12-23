import { cn } from '@/lib/utils';
import { fmt } from '../../api';
import { partesElegidas } from '../../lib/pcArmada';
import BenchmarkChart from '../BenchmarkChart';
import IlustracionPc from '../IlustracionPc';
import AvisoDeError from './AvisoDeError';
import AvisoExcedente from './AvisoExcedente';
import BarraPresupuesto from './BarraPresupuesto';
import BotonGuardar, { errorDeGuardado } from './BotonGuardar';
import { BOTON_NEUTRO } from './botones';
import Compatibilidad from './Compatibilidad';
import ListaPartes from './ListaPartes';
import { enDolares, resto } from './totales';

function Titulo({ tituloRef, className }) {
  return (
    <h1 ref={tituloRef} tabIndex={-1} className={cn('text-t1 outline-none', className)}>Tu PC</h1>
  );
}

function Total({ data, cotizacionUsd }) {
  const dolares = enDolares(data.totalEstimado, cotizacionUsd);
  const saldo = data.excedente > 0 ? '' : resto(data);
  return (
    <div className="text-right">
      <p className="text-[2.1rem] font-extrabold leading-[1.1] tabular-nums text-t1" aria-live="polite">
        ${fmt(data.totalEstimado)}
      </p>
      {dolares && <p className="text-[.9rem] tabular-nums text-t3">{dolares}</p>}
      {saldo && <p className="text-[.9rem] tabular-nums text-t3">{saldo}</p>}
    </div>
  );
}

function Regenerar({ armador, className }) {
  return (
    <button type="button" onClick={armador.regenerar} disabled={armador.loading} className={cn(BOTON_NEUTRO, className)}>
      {armador.loading ? 'Buscando...' : 'Regenerar'}
    </button>
  );
}

function Acciones({ armador, puedeGuardar }) {
  return (
    <div className="flex flex-col gap-[12px]">
      <AvisoDeError mensaje={errorDeGuardado(armador)} />
      <div className="flex flex-wrap gap-[12px]">
        {puedeGuardar && <BotonGuardar armador={armador} texto="Guardar esta PC" />}
        <button type="button" onClick={armador.volver} disabled={armador.loading} className={BOTON_NEUTRO}>
          Armar otra
        </button>
        <Regenerar armador={armador} />
      </div>
    </div>
  );
}

function Escritorio({ armador, tituloRef, puedeGuardar }) {
  const { data, cotizacionUsd, error, pedido } = armador;
  const picks = data.picks ?? [];
  const conPicks = picks.length > 0;
  const esMiniPc = pedido.uso === 'minipc';
  const acciones = <Acciones armador={armador} puedeGuardar={puedeGuardar && conPicks} />;

  return (
    <div className={cn('mx-auto flex flex-col gap-[16px] px-[24px] py-[24px]', esMiniPc ? 'max-w-[808px]' : 'max-w-[1248px]')}>
      <div className="flex items-end justify-between gap-[16px]">
        <Titulo tituloRef={tituloRef} className="text-display-2" />
        {conPicks && <Total data={data} cotizacionUsd={cotizacionUsd} />}
      </div>
      {error && (
        <div className="sticky top-[8px] z-10">
          <AvisoDeError mensaje={error} />
        </div>
      )}
      {conPicks && (
        <BarraPresupuesto total={data.totalEstimado} presupuesto={data.presupuesto} className="h-[8px] rounded-full" />
      )}
      {conPicks && <AvisoExcedente armador={armador} escritorio />}
      {esMiniPc ? (
        <div className="mt-[8px] flex flex-col gap-[24px]">
          <ListaPartes armador={armador} escritorio />
          <BenchmarkChart referencias={data.referencias} />
          <Compatibilidad picks={picks} />
          {acciones}
        </div>
      ) : (
        <div className="mt-[8px] flex items-start gap-[48px]">
          <div className="flex w-[clamp(340px,38vw,460px)] shrink-0 flex-col gap-[24px]">
            <div className="rounded-[16px] bg-s2 p-[28px]">
              <IlustracionPc partes={partesElegidas(picks)} className="h-auto max-h-[444px] w-full" />
            </div>
            <Compatibilidad picks={picks} />
            {acciones}
          </div>
          <div className="flex min-w-0 flex-1 flex-col gap-[16px]">
            <ListaPartes armador={armador} escritorio />
            <BenchmarkChart referencias={data.referencias} />
          </div>
        </div>
      )}
    </div>
  );
}

function Mobile({ armador, tituloRef }) {
  const { data, error, loading, volver } = armador;
  const picks = data.picks ?? [];
  const conPicks = picks.length > 0;

  return (
    <div className="flex flex-col gap-[16px] px-[16px] py-[12px]">
      <div className="flex items-center justify-between gap-[12px]">
        <Titulo tituloRef={tituloRef} className="text-[1.5rem] font-extrabold" />
        <button
          type="button"
          onClick={volver}
          disabled={loading}
          className="min-h-[44px] cursor-pointer text-[.95rem] font-bold text-primary focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary disabled:opacity-60"
        >
          Editar pedido
        </button>
      </div>
      {!conPicks && <AvisoDeError mensaje={error} />}
      {conPicks && <AvisoExcedente armador={armador} escritorio={false} />}
      <ListaPartes armador={armador} escritorio={false} />
      <Compatibilidad picks={picks} />
      <BenchmarkChart referencias={data.referencias} />
      <Regenerar armador={armador} />
    </div>
  );
}

export default function PcArmada({ escritorio, ...props }) {
  return escritorio ? <Escritorio {...props} /> : <Mobile {...props} />;
}
